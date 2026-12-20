package com.example.data.remote

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class UserProfileInfo(
    val uid: String,
    val displayName: String,
    val email: String,
    val photoUrl: String?
)

sealed interface SyncStatus {
    data object GuestLocal : SyncStatus
    data object Syncing : SyncStatus
    data class Synced(val timestampMs: Long) : SyncStatus
    data object Offline : SyncStatus
    data class Error(val message: String) : SyncStatus
}

data class AccountUiState(
    val user: UserProfileInfo? = null,
    val isAuthBusy: Boolean = false,
    val authError: String? = null,
    val syncStatus: SyncStatus = SyncStatus.GuestLocal
)

private const val AUTH_TAG = "Auth"

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

class AuthManager(
    private val auth: FirebaseAuth? = runCatching { Firebase.auth }.getOrNull()
) {
    private val _state = MutableStateFlow(
        AccountUiState(
            user = auth?.currentUser?.toProfileInfo(),
            syncStatus = if (auth?.currentUser != null) SyncStatus.Syncing else SyncStatus.GuestLocal
        )
    )
    val state: StateFlow<AccountUiState> = _state.asStateFlow()

    val currentUser: FirebaseUser?
        get() = auth?.currentUser

    private var onSignedIn: ((FirebaseUser) -> Unit)? = null
    private var onSignedOut: (() -> Unit)? = null
    private var activeUid: String? = auth?.currentUser?.uid

    private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        val nextUid = user?.uid
        val prevUid = activeUid
        activeUid = nextUid
        _state.update { current ->
            current.copy(
                user = user?.toProfileInfo(),
                syncStatus = when {
                    user == null -> SyncStatus.GuestLocal
                    prevUid != nextUid -> SyncStatus.Syncing
                    else -> current.syncStatus
                }
            )
        }
        if (user != null && prevUid != nextUid) {
            onSignedIn?.invoke(user)
        } else if (user == null && prevUid != null) {
            onSignedOut?.invoke()
        }
    }

    fun startObserving(
        onUserSignedIn: (FirebaseUser) -> Unit,
        onUserSignedOut: () -> Unit
    ) {
        val firebaseAuth = auth ?: return
        onSignedIn = onUserSignedIn
        onSignedOut = onUserSignedOut
        firebaseAuth.removeAuthStateListener(authListener)
        firebaseAuth.addAuthStateListener(authListener)
        firebaseAuth.currentUser?.let { existingUser ->
            activeUid = existingUser.uid
            onUserSignedIn(existingUser)
        }
    }

    fun stopObserving() {
        auth?.removeAuthStateListener(authListener)
    }

    fun updateSyncStatus(status: SyncStatus) {
        _state.update { current ->
            if (current.user == null) current.copy(syncStatus = SyncStatus.GuestLocal)
            else current.copy(syncStatus = status)
        }
    }

    fun clearError() {
        _state.update { it.copy(authError = null) }
    }

    /**
     * Interactive Google Sign-In via Jetpack Credential Manager using GetSignInWithGoogleOption.
     * Each GetCredentialRequest holds strictly one option for API 36 responsiveness.
     */
    suspend fun signInWithGoogle(context: Context) {
        val activity = context.findActivity() ?: run {
            _state.update {
                it.copy(
                    isAuthBusy = false,
                    authError = "Unable to open Google Sign-In from this screen."
                )
            }
            return
        }
        val firebaseAuth = auth
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Missing default_web_client_id", e)
            ""
        }
        if (firebaseAuth == null || clientId.isBlank()) {
            _state.update {
                it.copy(
                    isAuthBusy = false,
                    authError = "Google Sign-In is not configured for this build."
                )
            }
            return
        }

        _state.update { it.copy(isAuthBusy = true, authError = null) }
        val credentialManager = CredentialManager.create(context)
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        try {
            val result = credentialManager.getCredential(activity, request)
            val cred = result.credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val firebaseCred = GoogleAuthProvider.getCredential(idToken, null)
                firebaseAuth.signInWithCredential(firebaseCred).await()
                _state.update { it.copy(isAuthBusy = false, authError = null) }
            } else {
                _state.update {
                    it.copy(
                        isAuthBusy = false,
                        authError = "Unexpected credential type returned by Google."
                    )
                }
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
            _state.update { it.copy(isAuthBusy = false, authError = null) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoCredentialException) {
            Log.w(AUTH_TAG, "No Google account available: ${e.message}", e)
            _state.update {
                it.copy(
                    isAuthBusy = false,
                    authError = "No Google account found on this device. Add one in Settings and try again."
                )
            }
        } catch (e: FirebaseNetworkException) {
            Log.w(AUTH_TAG, "Network error during Google Sign-In", e)
            _state.update {
                it.copy(
                    isAuthBusy = false,
                    authError = "No internet connection. You can keep using YouChart offline as a guest."
                )
            }
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            Log.e(AUTH_TAG, "Invalid credentials during Google Sign-In: ${e.errorCode}", e)
            _state.update {
                it.copy(
                    isAuthBusy = false,
                    authError = "Invalid Google credentials. Please try signing in again."
                )
            }
        } catch (e: FirebaseAuthException) {
            Log.e(AUTH_TAG, "Firebase Auth error during Google Sign-In: ${e.errorCode}", e)
            _state.update {
                it.copy(
                    isAuthBusy = false,
                    authError = "Authentication error (${e.errorCode}). Check Firebase Auth and signing configuration."
                )
            }
        } catch (e: GetCredentialException) {
            Log.e(AUTH_TAG, "Credential Manager error during Google Sign-In", e)
            _state.update {
                it.copy(
                    isAuthBusy = false,
                    authError = "Google Sign-In couldn't complete. Please try again."
                )
            }
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google Sign-In failed", e)
            _state.update {
                it.copy(
                    isAuthBusy = false,
                    authError = e.localizedMessage ?: "Sign-in failed. Please try again."
                )
            }
        }
    }

    /**
     * Silent startup auto sign-in using GetGoogleIdOption in its own single-option request.
     * Only invoked when desired; Firebase Auth already persists sessions natively.
     */
    suspend fun attemptAutoSignIn(context: Context): Boolean {
        val firebaseAuth = auth ?: return false
        if (firebaseAuth.currentUser != null) return true
        val activity = context.findActivity() ?: return false
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            return false
        }
        if (clientId.isBlank()) return false
        val credentialManager = CredentialManager.create(context)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        return try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
                firebaseAuth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
                true
            } else {
                false
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Safely tears down active cloud listeners and clears Credential Manager state BEFORE signing out,
     * wrapped in NonCancellable so UI unmount cannot interrupt cleanup.
     */
    suspend fun signOut(
        context: Context,
        onBeforeSignOut: suspend () -> Unit
    ) {
        _state.update { it.copy(isAuthBusy = true, authError = null) }
        val credentialManager = CredentialManager.create(context)
        withContext(NonCancellable) {
            try {
                onBeforeSignOut()
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Error stopping cloud sync before sign-out: ${e.message}")
            }
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                auth?.signOut()
                _state.update {
                    AccountUiState(
                        user = null,
                        isAuthBusy = false,
                        authError = null,
                        syncStatus = SyncStatus.GuestLocal
                    )
                }
            }
        }
    }

    private fun FirebaseUser.toProfileInfo(): UserProfileInfo = UserProfileInfo(
        uid = uid,
        displayName = displayName?.takeIf { it.isNotBlank() } ?: email?.substringBefore('@') ?: "Google User",
        email = email.orEmpty(),
        photoUrl = photoUrl?.toString()?.takeIf { it.isNotBlank() }
    )
}
