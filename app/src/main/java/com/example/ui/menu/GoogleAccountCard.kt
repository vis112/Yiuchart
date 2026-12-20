package com.example.ui.menu

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.remote.AccountUiState
import com.example.data.remote.SyncStatus
import com.example.ui.theme.YcAccent
import com.example.ui.theme.YcAmber
import com.example.ui.theme.YcCard
import com.example.ui.theme.YcInk
import com.example.ui.theme.YcLine
import com.example.ui.theme.YcMuted
import com.example.ui.theme.YcNeg
import com.example.ui.theme.YcPos
import com.example.ui.theme.YcSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

private val avatarHttpClient by lazy { OkHttpClient() }
private val avatarCache = ConcurrentHashMap<String, Bitmap>()

@Composable
fun GoogleAccountCard(
    accountState: AccountUiState,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onSyncNowClick: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val user = accountState.user
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(YcCard)
            .border(1.dp, YcLine, RoundedCornerShape(16.dp))
            .padding(14.dp)
            .testTag("menu_account_card")
    ) {
        if (user == null) {
            // Guest State
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(YcAccent.copy(alpha = 0.14f))
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountCircle,
                        contentDescription = null,
                        tint = YcAccent,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "YouChart Account",
                        color = YcInk,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudQueue,
                            contentDescription = null,
                            tint = YcMuted,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Guest mode · Saved on this device",
                            color = YcMuted,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            Text(
                text = "Sign in with Google to back up and sync your watchlists, chart layouts, drawings, indicators, and alerts across devices. Your current guest activity transfers automatically.",
                color = YcMuted,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )

            accountState.authError?.let { errorMsg ->
                AccountErrorBanner(message = errorMsg, onDismiss = onDismissError)
            }

            Button(
                onClick = onSignInClick,
                enabled = !accountState.isAuthBusy,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = YcAccent,
                    contentColor = Color.White,
                    disabledContainerColor = YcAccent.copy(alpha = 0.55f),
                    disabledContentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("menu_google_sign_in_button")
            ) {
                if (accountState.isAuthBusy) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Signing in…", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                    ) {
                        Text(
                            text = "G",
                            color = Color(0xFF4285F4),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("Sign in with Google", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        } else {
            // Signed-In State
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                ProfileAvatar(
                    photoUrl = user.photoUrl,
                    displayName = user.displayName,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user.displayName,
                        color = YcInk,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("menu_account_name")
                    )
                    if (user.email.isNotBlank()) {
                        Text(
                            text = user.email,
                            color = YcMuted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("menu_account_email")
                        )
                    }
                }
            }

            // Sync Status Bar
            val (statusIcon, statusText, statusColor) = when (val st = accountState.syncStatus) {
                SyncStatus.Syncing -> Triple(Icons.Default.CloudSync, "Syncing your activity…", YcAccent)
                is SyncStatus.Synced -> {
                    val timeLabel = remember(st.timestampMs) {
                        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(st.timestampMs))
                    }
                    Triple(Icons.Default.CloudDone, "Synced to cloud · $timeLabel", YcPos)
                }
                SyncStatus.Offline -> Triple(Icons.Default.CloudOff, "Offline · Changes queued locally", YcAmber)
                is SyncStatus.Error -> Triple(Icons.Default.ErrorOutline, st.message, YcNeg)
                SyncStatus.GuestLocal -> Triple(Icons.Default.CloudQueue, "Saved locally", YcMuted)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(YcSurface)
                    .border(0.5.dp, YcLine, RoundedCornerShape(10.dp))
                    .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
            ) {
                Icon(
                    imageVector = statusIcon,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = statusText,
                    color = statusColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("menu_sync_status_text")
                )
                IconButton(
                    onClick = onSyncNowClick,
                    enabled = accountState.syncStatus != SyncStatus.Syncing && !accountState.isAuthBusy,
                    modifier = Modifier.testTag("menu_sync_now_button")
                ) {
                    if (accountState.syncStatus == SyncStatus.Syncing) {
                        CircularProgressIndicator(
                            color = YcAccent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Sync now",
                            tint = YcAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            accountState.authError?.let { errorMsg ->
                AccountErrorBanner(message = errorMsg, onDismiss = onDismissError)
            }

            OutlinedButton(
                onClick = onSignOutClick,
                enabled = !accountState.isAuthBusy,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("menu_google_sign_out_button")
            ) {
                if (accountState.isAuthBusy) {
                    CircularProgressIndicator(
                        color = YcAccent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        tint = YcInk,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Sign out",
                        color = YcInk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountErrorBanner(message: String, onDismiss: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(YcNeg.copy(alpha = 0.12f))
            .border(0.5.dp, YcNeg.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
            .clickable { onDismiss() }
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("menu_account_error")
    ) {
        Icon(
            imageVector = Icons.Default.ErrorOutline,
            contentDescription = null,
            tint = YcNeg,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = message,
            color = YcNeg,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ProfileAvatar(
    photoUrl: String?,
    displayName: String,
    modifier: Modifier = Modifier
) {
    var bitmap by remember(photoUrl) {
        mutableStateOf<ImageBitmap?>(photoUrl?.let { avatarCache[it]?.asImageBitmap() })
    }

    LaunchedEffect(photoUrl) {
        if (photoUrl.isNullOrBlank() || bitmap != null) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            try {
                val req = Request.Builder().url(photoUrl).build()
                avatarHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val bytes = resp.body?.bytes() ?: return@use null
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.also {
                        avatarCache[photoUrl] = it
                    }
                }
            } catch (_: Exception) {
                null
            }
        }
        if (loaded != null) {
            bitmap = loaded.asImageBitmap()
        }
    }

    val currentBitmap = bitmap
    if (currentBitmap != null) {
        Image(
            bitmap = currentBitmap,
            contentDescription = "$displayName profile photo",
            contentScale = ContentScale.Crop,
            modifier = modifier
                .clip(CircleShape)
                .border(1.dp, YcAccent.copy(alpha = 0.5f), CircleShape)
        )
    } else {
        val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "U"
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .clip(CircleShape)
                .background(YcAccent.copy(alpha = 0.2f))
                .border(1.dp, YcAccent.copy(alpha = 0.5f), CircleShape)
        ) {
            Text(
                text = initial,
                color = YcAccent,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
