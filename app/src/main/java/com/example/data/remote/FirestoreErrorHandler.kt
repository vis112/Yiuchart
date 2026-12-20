package com.example.data.remote

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        FirebaseAuth.getInstance().currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

/**
 * Generates a deterministic Firestore-safe document ID matching ^[a-zA-Z0-9_\-]+$ (<= 128 chars).
 */
fun safeDocId(raw: String, prefix: String = "doc"): String {
    if (raw.isNotEmpty() && raw.length <= 100 && raw.all { it.isLetterOrDigit() || it == '_' || it == '-' }) {
        return raw
    }
    val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
    val hex = digest.take(20).joinToString("") { "%02x".format(it) }
    return "${prefix}_$hex"
}

fun jsonObjectToMap(obj: JSONObject): Map<String, Any> {
    val out = linkedMapOf<String, Any>()
    val keys = obj.keys()
    while (keys.hasNext()) {
        val k = keys.next()
        if (obj.isNull(k)) continue
        val v = obj.opt(k) ?: continue
        when (v) {
            is JSONObject -> out[k] = jsonObjectToMap(v)
            is JSONArray -> out[k] = jsonArrayToList(v)
            is Boolean, is Int, is Long, is Double, is String -> out[k] = v
            is Float -> out[k] = v.toDouble()
            is Number -> out[k] = v.toDouble()
            else -> out[k] = v.toString()
        }
    }
    return out
}

fun jsonArrayToList(arr: JSONArray): List<Any> {
    val out = ArrayList<Any>(arr.length())
    for (i in 0 until arr.length()) {
        if (arr.isNull(i)) continue
        val v = arr.opt(i) ?: continue
        when (v) {
            is JSONObject -> out.add(jsonObjectToMap(v))
            is JSONArray -> out.add(jsonArrayToList(v))
            is Boolean, is Int, is Long, is Double, is String -> out.add(v)
            is Float -> out.add(v.toDouble())
            is Number -> out.add(v.toDouble())
            else -> out.add(v.toString())
        }
    }
    return out
}

fun anyToJsonValue(value: Any?): Any? = when (value) {
    null -> null
    is Map<*, *> -> JSONObject().apply {
        value.forEach { (k, v) ->
            if (k is String && v != null) {
                anyToJsonValue(v)?.let { put(k, it) }
            }
        }
    }
    is List<*> -> JSONArray().apply {
        value.forEach { v ->
            anyToJsonValue(v)?.let { put(it) }
        }
    }
    is Boolean, is Int, is Long, is Double, is String -> value
    is Float -> value.toDouble()
    is Number -> value.toDouble()
    else -> value.toString()
}

fun mapToJsonObject(map: Map<*, *>): JSONObject {
    return JSONObject().apply {
        map.forEach { (k, v) ->
            if (k is String && v != null) {
                anyToJsonValue(v)?.let { put(k, it) }
            }
        }
    }
}

fun isNetworkUnavailableError(error: Throwable): Boolean {
    val fsErr = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (fsErr?.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
        fsErr?.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
    ) {
        return true
    }
    val msg = error.message?.lowercase().orEmpty()
    return msg.contains("network") || msg.contains("offline") || msg.contains("unavailable")
}

fun friendlyFirestoreMessage(error: Throwable): String {
    val fsErr = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    return when (fsErr?.code) {
        FirebaseFirestoreException.Code.UNAVAILABLE,
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
            "Offline — changes will sync when reconnected."
        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Cloud sync permission denied. Please sign in again."
        FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
            "Sync quota reached. Try again later."
        else -> "Could not sync right now. Local data is safe."
    }
}
