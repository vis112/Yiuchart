package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppThemeMode
import com.example.model.ChartDrawing
import com.example.model.ChartSettings
import com.example.model.ChartType
import com.example.model.CrosshairMode
import com.example.model.DrawingTool
import com.example.model.IndicatorConfig
import com.example.model.IndicatorType
import com.example.model.LayoutPreset
import com.example.model.TimeframeSpec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "youchart_prefs")

data class SavedChartViewport(
    val barSpacingDp: Float,
    val rightOffsetBars: Float,
    val manualPriceLo: Double? = null,
    val manualPriceHi: Double? = null,
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class WorkspacePreferences(
    val activeInstrumentKey: String = "binance:spot:BTCUSDT",
    val secondaryInstrumentKey: String = "binance:spot:ETHUSDT",
    val paneInstrumentKeys: List<String> = listOf(
        "binance:spot:BTCUSDT",
        "binance:spot:ETHUSDT",
        "binance:spot:SOLUSDT",
        "frankfurter:forex:EURUSD"
    ),
    val paneTimeframeIds: List<String> = listOf("4h", "4h", "4h", "4h"),
    val timeframe: TimeframeSpec = TimeframeSpec.fromId("4h"),
    val customTimeframes: List<TimeframeSpec> = listOf(
        TimeframeSpec.fromId("45m"),
        TimeframeSpec.fromId("3h"),
        TimeframeSpec.fromId("1M")
    ),
    val pinnedTimeframes: List<String> = TimeframeSpec.DEFAULT_PINNED,
    val favoriteTools: List<String> = listOf("trendline", "hline", "fibret", "longpos", "rect", "measure"),
    val chartType: ChartType = ChartType.CANDLES,
    val settings: ChartSettings = ChartSettings(),
    val indicators: List<IndicatorConfig> = emptyList(),
    val indicatorDefaults: Map<IndicatorType, IndicatorConfig> = emptyMap(),
    val drawingToolDefaults: Map<DrawingTool, ChartDrawing> = emptyMap()
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val ACTIVE_SYMBOL = stringPreferencesKey("active_symbol")
        val SECONDARY_SYMBOL = stringPreferencesKey("secondary_symbol")
        val PANE_SYMBOLS_JSON = stringPreferencesKey("pane_symbols_json")
        val PANE_TFS_JSON = stringPreferencesKey("pane_tfs_json")
        val TIMEFRAME = stringPreferencesKey("timeframe")
        val CUSTOM_TFS_JSON = stringPreferencesKey("custom_tfs_json")
        val PINNED_TFS_JSON = stringPreferencesKey("pinned_tfs_json")
        val CHART_TYPE = stringPreferencesKey("chart_type")
        val CROSSHAIR_MODE = stringPreferencesKey("crosshair_mode")
        val SHOW_GRID = booleanPreferencesKey("show_grid")
        val GRID_HORIZONTAL = booleanPreferencesKey("grid_horizontal")
        val GRID_VERTICAL = booleanPreferencesKey("grid_vertical")
        val GRID_DASHED = booleanPreferencesKey("grid_dashed")
        val GRID_ALPHA = floatPreferencesKey("grid_alpha")
        val GRID_COLOR_HEX = stringPreferencesKey("grid_color_hex")
        val SHOW_VOLUME = booleanPreferencesKey("show_volume_bg")
        val LOG_SCALE = booleanPreferencesKey("log_scale")
        val AUTO_SCALE = booleanPreferencesKey("auto_scale")
        val LAYOUT_PRESET = stringPreferencesKey("layout_preset")
        val SYNC_SYMBOL = booleanPreferencesKey("sync_symbol")
        val SYNC_TIMEFRAME = booleanPreferencesKey("sync_timeframe")
        val MAGNET_MODE = booleanPreferencesKey("magnet_mode")
        val STAY_DRAW_MODE = booleanPreferencesKey("stay_draw_mode")
        val DRAWINGS_LOCKED = booleanPreferencesKey("drawings_locked")
        val DRAWINGS_HIDDEN = booleanPreferencesKey("drawings_hidden")
        val SHOW_LEFT_RAIL = booleanPreferencesKey("show_left_rail")
        val SHOW_COUNTDOWN = booleanPreferencesKey("show_countdown")
        val DRAWING_COLOR_HEX = stringPreferencesKey("drawing_color_hex")
        val BULL_CANDLE_COLOR_HEX = stringPreferencesKey("bull_candle_color_hex")
        val BEAR_CANDLE_COLOR_HEX = stringPreferencesKey("bear_candle_color_hex")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val TEXT_SCALE = floatPreferencesKey("text_scale")
        val FAVORITE_TOOLS_JSON = stringPreferencesKey("favorite_tools_json")
        val INDICATORS_JSON = stringPreferencesKey("indicators_json")
        val INDICATOR_DEFAULTS_JSON = stringPreferencesKey("indicator_defaults_json")
        val DRAWING_TOOL_DEFAULTS_JSON = stringPreferencesKey("drawing_tool_defaults_json")
        val PREFS_UPDATED_AT_MS = longPreferencesKey("prefs_updated_at_ms")
        val LAST_SYNCED_UID = stringPreferencesKey("last_synced_uid")
        val SYNC_ENTITY_TS_JSON = stringPreferencesKey("sync_entity_ts_json")
        val WATCHLIST_USER_EDITED = booleanPreferencesKey("watchlist_user_edited")
        val CHART_VIEWPORTS_JSON = stringPreferencesKey("chart_viewports_json")
    }

    @Volatile
    var onLocalPreferencesChanged: ((WorkspacePreferences, Long) -> Unit)? = null

    private suspend fun editAndNotify(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        val now = System.currentTimeMillis()
        context.dataStore.edit { prefs ->
            block(prefs)
            prefs[Keys.PREFS_UPDATED_AT_MS] = now
        }
        val callback = onLocalPreferencesChanged ?: return
        callback(getCurrentPreferencesOnce(), now)
    }

    val preferences: Flow<WorkspacePreferences> = context.dataStore.data.map { prefs ->
        val defaultPrefs = WorkspacePreferences()
        val paneKeys = prefs[Keys.PANE_SYMBOLS_JSON]?.let(::parseStringList)?.takeIf { it.size >= 4 }
            ?: listOf(
                prefs[Keys.ACTIVE_SYMBOL] ?: defaultPrefs.paneInstrumentKeys[0],
                prefs[Keys.SECONDARY_SYMBOL] ?: defaultPrefs.paneInstrumentKeys[1],
                defaultPrefs.paneInstrumentKeys[2],
                defaultPrefs.paneInstrumentKeys[3]
            )
        val mainTfId = prefs[Keys.TIMEFRAME] ?: defaultPrefs.timeframe.id
        val paneTfs = prefs[Keys.PANE_TFS_JSON]?.let(::parseStringList)?.takeIf { it.size >= 4 }
            ?: List(4) { mainTfId }
        val customTfs = prefs[Keys.CUSTOM_TFS_JSON]?.let(::parseStringList)?.map { TimeframeSpec.fromId(it) }
            ?: defaultPrefs.customTimeframes
        val pinnedTfs = prefs[Keys.PINNED_TFS_JSON]?.let(::parseStringList)?.takeIf { it.isNotEmpty() }
            ?.distinctBy { it.lowercase() }
            ?.sortedBy { TimeframeSpec.fromId(it).ms }
            ?: defaultPrefs.pinnedTimeframes
        val favTools = prefs[Keys.FAVORITE_TOOLS_JSON]?.let(::parseStringList)
            ?: defaultPrefs.favoriteTools

        WorkspacePreferences(
            activeInstrumentKey = paneKeys[0],
            secondaryInstrumentKey = paneKeys[1],
            paneInstrumentKeys = paneKeys,
            paneTimeframeIds = paneTfs,
            timeframe = TimeframeSpec.fromId(mainTfId),
            customTimeframes = customTfs,
            pinnedTimeframes = pinnedTfs,
            favoriteTools = favTools,
            chartType = ChartType.fromId(prefs[Keys.CHART_TYPE] ?: defaultPrefs.chartType.id),
            settings = ChartSettings(
                crosshairMode = CrosshairMode.fromId(prefs[Keys.CROSSHAIR_MODE] ?: CrosshairMode.FULL.id),
                showGrid = prefs[Keys.SHOW_GRID] ?: true,
                gridShowHorizontal = prefs[Keys.GRID_HORIZONTAL] ?: true,
                gridShowVertical = prefs[Keys.GRID_VERTICAL] ?: true,
                gridDashed = prefs[Keys.GRID_DASHED] ?: false,
                gridAlpha = prefs[Keys.GRID_ALPHA] ?: 0.30f,
                gridColorHex = prefs[Keys.GRID_COLOR_HEX]?.toLongOrNull() ?: 0L,
                showVolume = prefs[Keys.SHOW_VOLUME] ?: false,
                logScale = prefs[Keys.LOG_SCALE] ?: false,
                autoScale = prefs[Keys.AUTO_SCALE] ?: true,
                layoutPreset = LayoutPreset.fromId(prefs[Keys.LAYOUT_PRESET] ?: LayoutPreset.SINGLE.id),
                syncSymbol = prefs[Keys.SYNC_SYMBOL] ?: false,
                syncTimeframe = prefs[Keys.SYNC_TIMEFRAME] ?: true,
                magnetMode = prefs[Keys.MAGNET_MODE] ?: false,
                stayInDrawingMode = prefs[Keys.STAY_DRAW_MODE] ?: false,
                drawingsLocked = prefs[Keys.DRAWINGS_LOCKED] ?: false,
                drawingsHidden = prefs[Keys.DRAWINGS_HIDDEN] ?: false,
                showLeftRail = prefs[Keys.SHOW_LEFT_RAIL] ?: true,
                showCountdown = prefs[Keys.SHOW_COUNTDOWN] ?: true,
                drawingColorHex = prefs[Keys.DRAWING_COLOR_HEX]?.toLongOrNull() ?: 0xFF2962FFL,
                bullCandleColorHex = prefs[Keys.BULL_CANDLE_COLOR_HEX]?.toLongOrNull() ?: 0xFF089981L,
                bearCandleColorHex = prefs[Keys.BEAR_CANDLE_COLOR_HEX]?.toLongOrNull() ?: 0xFFF23645L,
                themeMode = AppThemeMode.fromId(prefs[Keys.THEME_MODE] ?: AppThemeMode.DARK.id),
                textScale = (prefs[Keys.TEXT_SCALE] ?: 1.0f).coerceIn(0.8f, 1.35f)
            ),
            indicators = prefs[Keys.INDICATORS_JSON]?.let(::parseIndicators) ?: defaultPrefs.indicators,
            indicatorDefaults = prefs[Keys.INDICATOR_DEFAULTS_JSON]?.let(::parseIndicatorDefaults) ?: emptyMap(),
            drawingToolDefaults = prefs[Keys.DRAWING_TOOL_DEFAULTS_JSON]?.let(::parseDrawingToolDefaults) ?: emptyMap()
        )
    }

    suspend fun setActiveInstrument(key: String) {
        setPaneInstrument(0, key, syncAll = false)
    }

    suspend fun setSecondaryInstrument(key: String) {
        setPaneInstrument(1, key, syncAll = false)
    }

    suspend fun setPaneInstrument(index: Int, key: String, syncAll: Boolean) {
        editAndNotify { prefs ->
            val current = prefs[Keys.PANE_SYMBOLS_JSON]?.let(::parseStringList)?.toMutableList()
                ?: WorkspacePreferences().paneInstrumentKeys.toMutableList()
            while (current.size < 4) current.add("binance:spot:BTCUSDT")
            if (syncAll) {
                for (i in 0 until 4) current[i] = key
            } else if (index in 0..3) {
                current[index] = key
            }
            prefs[Keys.PANE_SYMBOLS_JSON] = encodeStringList(current)
            prefs[Keys.ACTIVE_SYMBOL] = current[0]
            prefs[Keys.SECONDARY_SYMBOL] = current[1]
        }
    }

    suspend fun setTimeframe(spec: TimeframeSpec, paneIndex: Int = 0, syncAll: Boolean = true) {
        editAndNotify { prefs ->
            val current = prefs[Keys.PANE_TFS_JSON]?.let(::parseStringList)?.toMutableList()
                ?: MutableList(4) { prefs[Keys.TIMEFRAME] ?: "4h" }
            while (current.size < 4) current.add("4h")
            if (syncAll) {
                for (i in 0 until 4) current[i] = spec.id
                prefs[Keys.TIMEFRAME] = spec.id
            } else if (paneIndex in 0..3) {
                current[paneIndex] = spec.id
                if (paneIndex == 0) prefs[Keys.TIMEFRAME] = spec.id
            }
            prefs[Keys.PANE_TFS_JSON] = encodeStringList(current)
        }
    }

    suspend fun saveCustomTimeframes(list: List<TimeframeSpec>) {
        editAndNotify {
            it[Keys.CUSTOM_TFS_JSON] = encodeStringList(list.map { tf -> tf.id }.distinct())
        }
    }

    suspend fun savePinnedTimeframes(ids: List<String>) {
        val sorted = ids
            .distinctBy { it.lowercase() }
            .sortedBy { TimeframeSpec.fromId(it).ms }
        editAndNotify {
            it[Keys.PINNED_TFS_JSON] = encodeStringList(sorted)
        }
    }

    suspend fun saveFavoriteTools(ids: List<String>) {
        editAndNotify {
            it[Keys.FAVORITE_TOOLS_JSON] = encodeStringList(ids.distinct())
        }
    }

    suspend fun setChartType(type: ChartType) {
        editAndNotify { it[Keys.CHART_TYPE] = type.id }
    }

    suspend fun updateSettings(settings: ChartSettings) {
        editAndNotify {
            it[Keys.CROSSHAIR_MODE] = settings.crosshairMode.id
            it[Keys.SHOW_GRID] = settings.showGrid
            it[Keys.GRID_HORIZONTAL] = settings.gridShowHorizontal
            it[Keys.GRID_VERTICAL] = settings.gridShowVertical
            it[Keys.GRID_DASHED] = settings.gridDashed
            it[Keys.GRID_ALPHA] = settings.gridAlpha
            it[Keys.GRID_COLOR_HEX] = settings.gridColorHex.toString()
            it[Keys.SHOW_VOLUME] = settings.showVolume
            it[Keys.LOG_SCALE] = settings.logScale
            it[Keys.AUTO_SCALE] = settings.autoScale
            it[Keys.LAYOUT_PRESET] = settings.layoutPreset.id
            it[Keys.SYNC_SYMBOL] = settings.syncSymbol
            it[Keys.SYNC_TIMEFRAME] = settings.syncTimeframe
            it[Keys.MAGNET_MODE] = settings.magnetMode
            it[Keys.STAY_DRAW_MODE] = settings.stayInDrawingMode
            it[Keys.DRAWINGS_LOCKED] = settings.drawingsLocked
            it[Keys.DRAWINGS_HIDDEN] = settings.drawingsHidden
            it[Keys.SHOW_LEFT_RAIL] = settings.showLeftRail
            it[Keys.SHOW_COUNTDOWN] = settings.showCountdown
            it[Keys.DRAWING_COLOR_HEX] = settings.drawingColorHex.toString()
            it[Keys.BULL_CANDLE_COLOR_HEX] = settings.bullCandleColorHex.toString()
            it[Keys.BEAR_CANDLE_COLOR_HEX] = settings.bearCandleColorHex.toString()
            it[Keys.THEME_MODE] = settings.themeMode.id
            it[Keys.TEXT_SCALE] = settings.textScale.coerceIn(0.8f, 1.35f)
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        editAndNotify { it[Keys.THEME_MODE] = mode.id }
    }

    suspend fun setTextScale(scale: Float) {
        editAndNotify { it[Keys.TEXT_SCALE] = scale.coerceIn(0.8f, 1.35f) }
    }

    suspend fun setIndicators(list: List<IndicatorConfig>) {
        val arr = JSONArray()
        list.forEach { ind ->
            arr.put(ChartJsonCodecs.encodeIndicatorConfig(ind))
        }
        editAndNotify { it[Keys.INDICATORS_JSON] = arr.toString() }
    }

    suspend fun saveIndicatorDefault(config: IndicatorConfig) {
        editAndNotify { prefs ->
            val current = prefs[Keys.INDICATOR_DEFAULTS_JSON]?.let(::parseIndicatorDefaults)?.toMutableMap()
                ?: mutableMapOf()
            current[config.type] = config.copy(id = "default_${config.type.id}", visible = true)
            val arr = JSONArray()
            current.values.forEach { arr.put(ChartJsonCodecs.encodeIndicatorConfig(it)) }
            prefs[Keys.INDICATOR_DEFAULTS_JSON] = arr.toString()
        }
    }

    suspend fun saveDrawingToolDefault(drawing: ChartDrawing) {
        editAndNotify { prefs ->
            val current = prefs[Keys.DRAWING_TOOL_DEFAULTS_JSON]?.let(::parseDrawingToolDefaults)?.toMutableMap()
                ?: mutableMapOf()
            current[drawing.tool] = drawing.copy(
                id = "tpl_${drawing.tool.id}",
                instrumentKey = "",
                points = emptyList(),
                customText = "",
                locked = false
            )
            val arr = JSONArray()
            current.values.forEach { arr.put(ChartJsonCodecs.encodeDrawingTemplate(it)) }
            prefs[Keys.DRAWING_TOOL_DEFAULTS_JSON] = arr.toString()
        }
    }

    // --- Cloud Sync Metadata & Remote Apply Helpers (do NOT trigger echo hook) ---

    suspend fun getCurrentPreferencesOnce(): WorkspacePreferences = preferences.first()

    suspend fun getPrefsUpdatedAtMsOnce(): Long =
        context.dataStore.data.first()[Keys.PREFS_UPDATED_AT_MS] ?: 0L

    suspend fun setPrefsUpdatedAtMs(timestampMs: Long) {
        context.dataStore.edit { it[Keys.PREFS_UPDATED_AT_MS] = timestampMs.coerceAtLeast(0L) }
    }

    suspend fun getLastSyncedUidOnce(): String? =
        context.dataStore.data.first()[Keys.LAST_SYNCED_UID]

    suspend fun setLastSyncedUid(uid: String) {
        context.dataStore.edit { it[Keys.LAST_SYNCED_UID] = uid }
    }

    suspend fun hasWatchlistUserEditsOnce(): Boolean =
        context.dataStore.data.first()[Keys.WATCHLIST_USER_EDITED] ?: false

    suspend fun markWatchlistUserEdited(edited: Boolean) {
        context.dataStore.edit { it[Keys.WATCHLIST_USER_EDITED] = edited }
    }

    suspend fun getEntityTimestampsOnce(): Map<String, Long> {
        val raw = context.dataStore.data.first()[Keys.SYNC_ENTITY_TS_JSON] ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    put(k, obj.optLong(k, 0L))
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    suspend fun setEntityTimestamp(key: String, timestampMs: Long) {
        context.dataStore.edit { prefs ->
            val map = try {
                prefs[Keys.SYNC_ENTITY_TS_JSON]?.let { JSONObject(it) } ?: JSONObject()
            } catch (_: Exception) {
                JSONObject()
            }
            map.put(key, timestampMs.coerceAtLeast(0L))
            prefs[Keys.SYNC_ENTITY_TS_JSON] = map.toString()
        }
    }

    suspend fun saveEntityTimestamps(timestamps: Map<String, Long>) {
        val obj = JSONObject()
        timestamps.forEach { (k, v) -> obj.put(k, v.coerceAtLeast(0L)) }
        context.dataStore.edit { it[Keys.SYNC_ENTITY_TS_JSON] = obj.toString() }
    }

    // --- Local-only chart zoom & scroll viewport persistence (not synced to Firestore) ---

    val chartViewports: Flow<Map<String, SavedChartViewport>> = context.dataStore.data.map { prefs ->
        parseChartViewports(prefs[Keys.CHART_VIEWPORTS_JSON])
    }

    suspend fun getChartViewportsOnce(): Map<String, SavedChartViewport> {
        return parseChartViewports(context.dataStore.data.first()[Keys.CHART_VIEWPORTS_JSON])
    }

    suspend fun saveChartViewport(chartKey: String, viewport: SavedChartViewport) {
        if (chartKey.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = parseChartViewports(prefs[Keys.CHART_VIEWPORTS_JSON]).toMutableMap()
            current[chartKey] = viewport.copy(updatedAtMs = System.currentTimeMillis())
            val bounded = if (current.size > 40) {
                current.entries
                    .sortedByDescending { it.value.updatedAtMs }
                    .take(40)
                    .associate { it.key to it.value }
            } else {
                current
            }
            prefs[Keys.CHART_VIEWPORTS_JSON] = encodeChartViewports(bounded)
        }
    }

    private fun encodeChartViewports(map: Map<String, SavedChartViewport>): String {
        val root = JSONObject()
        map.forEach { (k, vp) ->
            val obj = JSONObject()
            obj.put("barSpacingDp", vp.barSpacingDp.toDouble())
            obj.put("rightOffsetBars", vp.rightOffsetBars.toDouble())
            if (vp.manualPriceLo != null && vp.manualPriceLo.isFinite()) {
                obj.put("manualPriceLo", vp.manualPriceLo)
            }
            if (vp.manualPriceHi != null && vp.manualPriceHi.isFinite()) {
                obj.put("manualPriceHi", vp.manualPriceHi)
            }
            obj.put("updatedAtMs", vp.updatedAtMs)
            root.put(k, obj)
        }
        return root.toString()
    }

    private fun parseChartViewports(raw: String?): Map<String, SavedChartViewport> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            val root = JSONObject(raw)
            buildMap {
                val keys = root.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val o = root.optJSONObject(k) ?: continue
                    val spacing = o.optDouble("barSpacingDp", Double.NaN).toFloat()
                    val offset = o.optDouble("rightOffsetBars", Double.NaN).toFloat()
                    if (!spacing.isFinite() || !offset.isFinite() || spacing <= 0.5f) continue
                    val lo = if (o.has("manualPriceLo")) o.optDouble("manualPriceLo", Double.NaN).takeIf { it.isFinite() } else null
                    val hi = if (o.has("manualPriceHi")) o.optDouble("manualPriceHi", Double.NaN).takeIf { it.isFinite() } else null
                    val validManual = lo != null && hi != null && hi > lo
                    put(
                        k,
                        SavedChartViewport(
                            barSpacingDp = spacing.coerceIn(1.2f, 45f),
                            rightOffsetBars = offset,
                            manualPriceLo = if (validManual) lo else null,
                            manualPriceHi = if (validManual) hi else null,
                            updatedAtMs = o.optLong("updatedAtMs", 0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    suspend fun applyRemotePreferences(remote: WorkspacePreferences, updatedAtMs: Long) {
        val indArr = JSONArray().apply {
            remote.indicators.forEach { put(ChartJsonCodecs.encodeIndicatorConfig(it)) }
        }
        val indDefArr = JSONArray().apply {
            remote.indicatorDefaults.values.forEach { put(ChartJsonCodecs.encodeIndicatorConfig(it)) }
        }
        val drawDefArr = JSONArray().apply {
            remote.drawingToolDefaults.values.forEach { put(ChartJsonCodecs.encodeDrawingTemplate(it)) }
        }
        val s = remote.settings
        context.dataStore.edit { prefs ->
            prefs[Keys.ACTIVE_SYMBOL] = remote.activeInstrumentKey
            prefs[Keys.SECONDARY_SYMBOL] = remote.secondaryInstrumentKey
            prefs[Keys.PANE_SYMBOLS_JSON] = encodeStringList(remote.paneInstrumentKeys)
            prefs[Keys.PANE_TFS_JSON] = encodeStringList(remote.paneTimeframeIds)
            prefs[Keys.TIMEFRAME] = remote.timeframe.id
            prefs[Keys.CUSTOM_TFS_JSON] = encodeStringList(remote.customTimeframes.map { it.id }.distinct())
            prefs[Keys.PINNED_TFS_JSON] = encodeStringList(remote.pinnedTimeframes)
            prefs[Keys.FAVORITE_TOOLS_JSON] = encodeStringList(remote.favoriteTools)
            prefs[Keys.CHART_TYPE] = remote.chartType.id
            prefs[Keys.CROSSHAIR_MODE] = s.crosshairMode.id
            prefs[Keys.SHOW_GRID] = s.showGrid
            prefs[Keys.GRID_HORIZONTAL] = s.gridShowHorizontal
            prefs[Keys.GRID_VERTICAL] = s.gridShowVertical
            prefs[Keys.GRID_DASHED] = s.gridDashed
            prefs[Keys.GRID_ALPHA] = s.gridAlpha
            prefs[Keys.GRID_COLOR_HEX] = s.gridColorHex.toString()
            prefs[Keys.SHOW_VOLUME] = s.showVolume
            prefs[Keys.LOG_SCALE] = s.logScale
            prefs[Keys.AUTO_SCALE] = s.autoScale
            prefs[Keys.LAYOUT_PRESET] = s.layoutPreset.id
            prefs[Keys.SYNC_SYMBOL] = s.syncSymbol
            prefs[Keys.SYNC_TIMEFRAME] = s.syncTimeframe
            prefs[Keys.MAGNET_MODE] = s.magnetMode
            prefs[Keys.STAY_DRAW_MODE] = s.stayInDrawingMode
            prefs[Keys.DRAWINGS_LOCKED] = s.drawingsLocked
            prefs[Keys.DRAWINGS_HIDDEN] = s.drawingsHidden
            prefs[Keys.SHOW_LEFT_RAIL] = s.showLeftRail
            prefs[Keys.SHOW_COUNTDOWN] = s.showCountdown
            prefs[Keys.DRAWING_COLOR_HEX] = s.drawingColorHex.toString()
            prefs[Keys.BULL_CANDLE_COLOR_HEX] = s.bullCandleColorHex.toString()
            prefs[Keys.BEAR_CANDLE_COLOR_HEX] = s.bearCandleColorHex.toString()
            prefs[Keys.THEME_MODE] = s.themeMode.id
            prefs[Keys.TEXT_SCALE] = s.textScale.coerceIn(0.8f, 1.35f)
            prefs[Keys.INDICATORS_JSON] = indArr.toString()
            prefs[Keys.INDICATOR_DEFAULTS_JSON] = indDefArr.toString()
            prefs[Keys.DRAWING_TOOL_DEFAULTS_JSON] = drawDefArr.toString()
            prefs[Keys.PREFS_UPDATED_AT_MS] = updatedAtMs.coerceAtLeast(0L)
        }
    }

    private fun encodeStringList(items: List<String>): String {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        return arr.toString()
    }

    private fun parseStringList(raw: String): List<String>? {
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i)
                    if (v.isNotBlank()) add(v)
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseIndicators(raw: String): List<IndicatorConfig>? {
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    ChartJsonCodecs.parseIndicatorConfig(arr.getJSONObject(i))?.let(::add)
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseIndicatorDefaults(raw: String): Map<IndicatorType, IndicatorConfig>? {
        return try {
            val arr = JSONArray(raw)
            buildMap {
                for (i in 0 until arr.length()) {
                    val cfg = ChartJsonCodecs.parseIndicatorConfig(arr.getJSONObject(i)) ?: continue
                    put(cfg.type, cfg)
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseDrawingToolDefaults(raw: String): Map<DrawingTool, ChartDrawing>? {
        return try {
            val arr = JSONArray(raw)
            buildMap {
                for (i in 0 until arr.length()) {
                    val tpl = ChartJsonCodecs.parseDrawingTemplate(arr.getJSONObject(i)) ?: continue
                    put(tpl.tool, tpl)
                }
            }
        } catch (_: Exception) {
            null
        }
    }
}
