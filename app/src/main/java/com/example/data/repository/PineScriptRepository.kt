package com.example.data.repository

import android.content.Context
import com.example.model.PineDraft
import com.example.model.PineScriptRecord
import com.example.model.PineStarterTemplates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Local atomic JSON persistence for saved Pine Scripts and the auto-saved editor draft.
 * Guests retain everything offline on device; Google-signed-in users receive cloud sync
 * via the optional hooks wired in [com.example.YouChartApp].
 */
class PineScriptRepository(context: Context) {
    private val storageFile = File(context.filesDir, "pine_scripts_v1.json")
    private val mutex = Mutex()

    private val _scripts = MutableStateFlow<List<PineScriptRecord>>(emptyList())
    val scripts: StateFlow<List<PineScriptRecord>> = _scripts.asStateFlow()

    private val _draft = MutableStateFlow(PineDraft())
    val draft: StateFlow<PineDraft> = _draft.asStateFlow()

    private var loaded = false

    @Volatile
    var onScriptUpserted: ((PineScriptRecord) -> Unit)? = null

    @Volatile
    var onScriptDeleted: ((String) -> Unit)? = null

    suspend fun ensureLoaded() {
        if (loaded) return
        mutex.withLock {
            if (loaded) return
            loadLocked()
            loaded = true
        }
    }

    suspend fun getAllScriptsOnce(): List<PineScriptRecord> {
        ensureLoaded()
        return _scripts.value
    }

    fun getScriptById(id: String?): PineScriptRecord? {
        if (id == null) return null
        return _scripts.value.firstOrNull { it.id == id }
    }

    suspend fun saveScript(
        id: String? = null,
        name: String,
        code: String,
        overlay: Boolean,
        isStrategy: Boolean,
        description: String = "",
        notifySync: Boolean = true
    ): PineScriptRecord {
        ensureLoaded()
        val cleanName = name.trim().ifBlank { "Untitled Script" }.take(60)
        val cleanCode = code.take(MAX_SCRIPT_CODE_CHARS)
        val record = PineScriptRecord(
            id = id?.takeIf { it.isNotBlank() } ?: "ps_${UUID.randomUUID().toString().replace("-", "").take(16)}",
            name = cleanName,
            code = cleanCode,
            overlay = overlay,
            isStrategy = isStrategy,
            description = description.trim().take(200),
            updatedAtMs = System.currentTimeMillis()
        )
        mutex.withLock {
            val next = _scripts.value.toMutableList()
            val idx = next.indexOfFirst { it.id == record.id }
            if (idx >= 0) next[idx] = record else next.add(0, record)
            next.sortByDescending { it.updatedAtMs }
            _scripts.value = next
            persistLocked()
        }
        if (notifySync) {
            onScriptUpserted?.invoke(record)
        }
        return record
    }

    suspend fun duplicateScript(source: PineScriptRecord): PineScriptRecord {
        val copyName = "${source.name} Copy".take(60)
        return saveScript(
            id = null,
            name = copyName,
            code = source.code,
            overlay = source.overlay,
            isStrategy = source.isStrategy,
            description = source.description
        )
    }

    suspend fun renameScript(id: String, newName: String): PineScriptRecord? {
        ensureLoaded()
        val existing = _scripts.value.firstOrNull { it.id == id } ?: return null
        return saveScript(
            id = existing.id,
            name = newName,
            code = existing.code,
            overlay = existing.overlay,
            isStrategy = existing.isStrategy,
            description = existing.description
        )
    }

    suspend fun deleteScript(id: String, notifySync: Boolean = true) {
        ensureLoaded()
        var removed = false
        mutex.withLock {
            val next = _scripts.value.filterNot { it.id == id }
            if (next.size != _scripts.value.size) {
                _scripts.value = next
                if (_draft.value.scriptId == id) {
                    _draft.value = _draft.value.copy(scriptId = null)
                }
                persistLocked()
                removed = true
            }
        }
        if (removed && notifySync) {
            onScriptDeleted?.invoke(id)
        }
    }

    suspend fun saveDraft(scriptId: String?, name: String, code: String) {
        ensureLoaded()
        val updated = PineDraft(
            scriptId = scriptId,
            name = name.take(60).ifBlank { "Untitled Script" },
            code = code.take(MAX_SCRIPT_CODE_CHARS),
            updatedAtMs = System.currentTimeMillis()
        )
        mutex.withLock {
            _draft.value = updated
            persistLocked()
        }
    }

    suspend fun clearDraft() {
        ensureLoaded()
        mutex.withLock {
            _draft.value = PineDraft(
                scriptId = null,
                name = "Untitled Script",
                code = PineStarterTemplates.defaultCode,
                updatedAtMs = 0L
            )
            persistLocked()
        }
    }

    /**
     * Applies a remote Firestore snapshot update without re-emitting a local sync write.
     */
    suspend fun upsertFromRemote(record: PineScriptRecord) {
        ensureLoaded()
        mutex.withLock {
            val next = _scripts.value.toMutableList()
            val idx = next.indexOfFirst { it.id == record.id }
            if (idx >= 0) {
                if (record.updatedAtMs >= next[idx].updatedAtMs) {
                    next[idx] = record
                } else {
                    return
                }
            } else {
                next.add(record)
            }
            next.sortByDescending { it.updatedAtMs }
            _scripts.value = next
            persistLocked()
        }
    }

    suspend fun deleteFromRemote(id: String) {
        deleteScript(id = id, notifySync = false)
    }

    private suspend fun loadLocked() = withContext(Dispatchers.IO) {
        if (!storageFile.exists()) return@withContext
        runCatching {
            val raw = storageFile.readText()
            if (raw.isBlank()) return@runCatching
            val root = JSONObject(raw)
            val arr = root.optJSONArray("scripts") ?: JSONArray()
            val parsed = ArrayList<PineScriptRecord>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                parsed.add(
                    PineScriptRecord(
                        id = id,
                        name = obj.optString("name", "Untitled Script").take(60),
                        code = obj.optString("code", ""),
                        overlay = obj.optBoolean("overlay", true),
                        isStrategy = obj.optBoolean("isStrategy", false),
                        description = obj.optString("description", "").take(200),
                        updatedAtMs = obj.optLong("updatedAtMs", 0L)
                    )
                )
            }
            parsed.sortByDescending { it.updatedAtMs }
            _scripts.value = parsed

            val draftObj = root.optJSONObject("draft")
            if (draftObj != null) {
                _draft.value = PineDraft(
                    scriptId = draftObj.optString("scriptId").takeIf { it.isNotBlank() },
                    name = draftObj.optString("name", "Untitled Script").take(60),
                    code = draftObj.optString("code", PineStarterTemplates.defaultCode),
                    updatedAtMs = draftObj.optLong("updatedAtMs", 0L)
                )
            }
        }
    }

    private suspend fun persistLocked() = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject()
            val arr = JSONArray()
            _scripts.value.forEach { s ->
                arr.put(
                    JSONObject().apply {
                        put("id", s.id)
                        put("name", s.name)
                        put("code", s.code)
                        put("overlay", s.overlay)
                        put("isStrategy", s.isStrategy)
                        put("description", s.description)
                        put("updatedAtMs", s.updatedAtMs)
                    }
                )
            }
            root.put("scripts", arr)
            val d = _draft.value
            root.put(
                "draft",
                JSONObject().apply {
                    put("scriptId", d.scriptId ?: "")
                    put("name", d.name)
                    put("code", d.code)
                    put("updatedAtMs", d.updatedAtMs)
                }
            )
            val tmp = File(storageFile.parentFile, "${storageFile.name}.tmp")
            tmp.writeText(root.toString())
            if (!tmp.renameTo(storageFile)) {
                storageFile.writeText(root.toString())
                tmp.delete()
            }
        }
    }

    companion object {
        const val MAX_SCRIPT_CODE_CHARS = 25_000
    }
}
