package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppThemeMode
import com.example.model.ChartSettings
import com.example.model.ChartType
import com.example.model.CrossoverMode
import com.example.model.CrosshairMode
import com.example.model.IndicatorConfig
import com.example.model.IndicatorMaType
import com.example.model.IndicatorSource
import com.example.model.IndicatorType
import com.example.model.LayoutPreset
import com.example.model.MarketStructureConfig
import com.example.model.PivotMethod
import com.example.model.StructureLabelSize
import com.example.model.StructureLineStyle
import com.example.model.TimeframeSpec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "youchart_prefs")

data class WorkspacePreferences(
    val activeInstrumentKey: String = "binance:spot:BTCUSDT",
    val secondaryInstrumentKey: String = "binance:spot:ETHUSDT",
    val paneInstrumentKeys: List<String> = listOf(
        "binance:spot:BTCUSDT",
        "binance:spot:ETHUSDT",
        "binance:spot:SOLUSDT",
        "frankfurter:forex:EURUSD"
    ),
    val paneTimeframeIds: List<String> = listOf("1h", "1h", "1h", "1h"),
    val timeframe: TimeframeSpec = TimeframeSpec.fromId("1h"),
    val customTimeframes: List<TimeframeSpec> = listOf(
        TimeframeSpec.fromId("45m"),
        TimeframeSpec.fromId("3h"),
        TimeframeSpec.fromId("1M")
    ),
    val pinnedTimeframes: List<String> = TimeframeSpec.DEFAULT_PINNED,
    val favoriteTools: List<String> = listOf("trendline", "hline", "fibret", "longpos", "rect", "measure"),
    val chartType: ChartType = ChartType.CANDLES,
    val settings: ChartSettings = ChartSettings(),
    val indicators: List<IndicatorConfig> = emptyList()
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
                gridAlpha = prefs[Keys.GRID_ALPHA] ?: 0.20f,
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
            indicators = prefs[Keys.INDICATORS_JSON]?.let(::parseIndicators) ?: defaultPrefs.indicators
        )
    }

    suspend fun setActiveInstrument(key: String) {
        setPaneInstrument(0, key, syncAll = false)
    }

    suspend fun setSecondaryInstrument(key: String) {
        setPaneInstrument(1, key, syncAll = false)
    }

    suspend fun setPaneInstrument(index: Int, key: String, syncAll: Boolean) {
        context.dataStore.edit { prefs ->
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
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.PANE_TFS_JSON]?.let(::parseStringList)?.toMutableList()
                ?: MutableList(4) { prefs[Keys.TIMEFRAME] ?: "1h" }
            while (current.size < 4) current.add("1h")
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
        context.dataStore.edit {
            it[Keys.CUSTOM_TFS_JSON] = encodeStringList(list.map { tf -> tf.id }.distinct())
        }
    }

    suspend fun savePinnedTimeframes(ids: List<String>) {
        val sorted = ids
            .distinctBy { it.lowercase() }
            .sortedBy { TimeframeSpec.fromId(it).ms }
        context.dataStore.edit {
            it[Keys.PINNED_TFS_JSON] = encodeStringList(sorted)
        }
    }

    suspend fun saveFavoriteTools(ids: List<String>) {
        context.dataStore.edit {
            it[Keys.FAVORITE_TOOLS_JSON] = encodeStringList(ids.distinct())
        }
    }

    suspend fun setChartType(type: ChartType) {
        context.dataStore.edit { it[Keys.CHART_TYPE] = type.id }
    }

    suspend fun updateSettings(settings: ChartSettings) {
        context.dataStore.edit {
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
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.id }
    }

    suspend fun setTextScale(scale: Float) {
        context.dataStore.edit { it[Keys.TEXT_SCALE] = scale.coerceIn(0.8f, 1.35f) }
    }

    suspend fun setIndicators(list: List<IndicatorConfig>) {
        val arr = JSONArray()
        list.forEach { ind ->
            arr.put(
                JSONObject().apply {
                    put("id", ind.id)
                    put("type", ind.type.id)
                    put("period", ind.period)
                    put("period2", ind.period2)
                    put("period3", ind.period3)
                    put("period4", ind.period4)
                    put("mult", ind.mult)
                    put("mult2", ind.mult2)
                    put("visible", ind.visible)
                    put("source", ind.source.id)
                    put("crossoverMode", ind.crossoverMode.id)
                    put("crossoverPeriod", ind.crossoverPeriod)
                    put("crossoverMaType", ind.crossoverMaType.id)
                    put("maType", ind.maType.id)
                    put("upperLevel", ind.upperLevel)
                    put("midLevel", ind.midLevel)
                    put("lowerLevel", ind.lowerLevel)
                    put("showSecondary", ind.showSecondary)
                    put("pivotMethod", ind.pivotMethod.id)
                    put("lineColorHex", ind.lineColorHex)
                    put("secondaryColorHex", ind.secondaryColorHex)
                    put("tertiaryColorHex", ind.tertiaryColorHex)
                    put("paneHeightRatio", ind.paneHeightRatio.toDouble())
                    put("paneBgColorHex", ind.paneBgColorHex)
                    put("paneBgAlpha", ind.paneBgAlpha.toDouble())
                    put("paneDividerColorHex", ind.paneDividerColorHex)
                    put("paneDividerWidthDp", ind.paneDividerWidthDp.toDouble())
                    put("paneShowGrid", ind.paneShowGrid)
                    put("paneShowLevels", ind.paneShowLevels)
                    put("paneAutoScale", ind.paneAutoScale)
                    ind.paneMinValue?.let { put("paneMinValue", it) }
                    ind.paneMaxValue?.let { put("paneMaxValue", it) }
                    if (ind.type == IndicatorType.MARKET_STRUCTURE) {
                        put("marketStructure", encodeMarketStructure(ind.marketStructure))
                    }
                }
            )
        }
        context.dataStore.edit { it[Keys.INDICATORS_JSON] = arr.toString() }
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
                    val o = arr.getJSONObject(i)
                    val type = IndicatorType.fromId(o.optString("type")) ?: continue
                    add(
                        IndicatorConfig(
                            id = o.optString("id"),
                            type = type,
                            period = o.optInt("period", type.defaultPeriod),
                            period2 = o.optInt("period2", type.defaultPeriod2),
                            period3 = o.optInt("period3", type.defaultPeriod3),
                            period4 = o.optInt("period4", type.defaultPeriod4),
                            mult = o.optDouble("mult", type.defaultMult),
                            mult2 = o.optDouble("mult2", type.defaultMult2()),
                            visible = o.optBoolean("visible", true),
                            source = if (o.has("source")) IndicatorSource.fromId(o.optString("source")) else type.defaultSource(),
                            crossoverMode = CrossoverMode.fromId(o.optString("crossoverMode", type.defaultCrossoverMode().id)),
                            crossoverPeriod = o.optInt("crossoverPeriod", type.defaultCrossoverPeriod()),
                            crossoverMaType = if (o.has("crossoverMaType")) IndicatorMaType.fromId(o.optString("crossoverMaType")) else type.defaultCrossoverMaType(),
                            maType = if (o.has("maType")) IndicatorMaType.fromId(o.optString("maType")) else type.defaultMaType(),
                            upperLevel = o.optDouble("upperLevel", type.defaultUpperLevel()),
                            midLevel = o.optDouble("midLevel", type.defaultMidLevel()),
                            lowerLevel = o.optDouble("lowerLevel", type.defaultLowerLevel()),
                            showSecondary = if (o.has("showSecondary")) o.optBoolean("showSecondary") else type != IndicatorType.VWAP,
                            pivotMethod = PivotMethod.fromId(o.optString("pivotMethod", PivotMethod.STANDARD.id)),
                            lineColorHex = if (o.has("lineColorHex")) o.optLong("lineColorHex") else type.primaryColorHex,
                            secondaryColorHex = if (o.has("secondaryColorHex")) o.optLong("secondaryColorHex") else type.secondaryColorHex,
                            tertiaryColorHex = if (o.has("tertiaryColorHex")) o.optLong("tertiaryColorHex") else type.tertiaryColorHex,
                            paneHeightRatio = o.optDouble("paneHeightRatio", 0.22).toFloat().coerceIn(0.08f, 0.72f),
                            paneBgColorHex = o.optLong("paneBgColorHex", 0L),
                            paneBgAlpha = o.optDouble("paneBgAlpha", 0.34).toFloat().coerceIn(0f, 0.9f),
                            paneDividerColorHex = o.optLong("paneDividerColorHex", 0L),
                            paneDividerWidthDp = o.optDouble("paneDividerWidthDp", 1.6).toFloat().coerceIn(0.5f, 4f),
                            paneShowGrid = o.optBoolean("paneShowGrid", true),
                            paneShowLevels = o.optBoolean("paneShowLevels", true),
                            paneAutoScale = o.optBoolean("paneAutoScale", true),
                            paneMinValue = if (o.has("paneMinValue") && !o.isNull("paneMinValue")) o.optDouble("paneMinValue") else null,
                            paneMaxValue = if (o.has("paneMaxValue") && !o.isNull("paneMaxValue")) o.optDouble("paneMaxValue") else null,
                            marketStructure = o.optJSONObject("marketStructure")?.let(::parseMarketStructure) ?: MarketStructureConfig()
                        )
                    )
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun encodeMarketStructure(ms: MarketStructureConfig): JSONObject = JSONObject().apply {
        put("showInternalChoch", ms.showInternalChoch)
        put("showInternalBos", ms.showInternalBos)
        put("showInternalHigh", ms.showInternalHigh)
        put("showInternalLow", ms.showInternalLow)
        put("internalLineStyle", ms.internalLineStyle.id)
        put("internalLabelSize", ms.internalLabelSize.id)
        put("internalBullColorHex", ms.internalBullColorHex)
        put("internalBearColorHex", ms.internalBearColorHex)
        put("internalHighColorHex", ms.internalHighColorHex)
        put("internalLowColorHex", ms.internalLowColorHex)
        put("internalSwingLength", ms.internalSwingLength)
        put("showExternalChoch", ms.showExternalChoch)
        put("showExternalBos", ms.showExternalBos)
        put("showExternalHigh", ms.showExternalHigh)
        put("showExternalLow", ms.showExternalLow)
        put("externalLineStyle", ms.externalLineStyle.id)
        put("externalLabelSize", ms.externalLabelSize.id)
        put("externalBullColorHex", ms.externalBullColorHex)
        put("externalBearColorHex", ms.externalBearColorHex)
        put("externalHighColorHex", ms.externalHighColorHex)
        put("externalLowColorHex", ms.externalLowColorHex)
        put("externalSwingLength", ms.externalSwingLength)
        put("showWeeklyHigh", ms.showWeeklyHigh)
        put("showWeeklyLow", ms.showWeeklyLow)
        put("showMonthlyHigh", ms.showMonthlyHigh)
        put("showMonthlyLow", ms.showMonthlyLow)
        put("weeklyLineStyle", ms.weeklyLineStyle.id)
        put("monthlyLineStyle", ms.monthlyLineStyle.id)
        put("htfLabelSize", ms.htfLabelSize.id)
        put("weeklyHighColorHex", ms.weeklyHighColorHex)
        put("weeklyLowColorHex", ms.weeklyLowColorHex)
        put("monthlyHighColorHex", ms.monthlyHighColorHex)
        put("monthlyLowColorHex", ms.monthlyLowColorHex)
    }

    private fun parseMarketStructure(o: JSONObject): MarketStructureConfig {
        val d = MarketStructureConfig()
        return MarketStructureConfig(
            showInternalChoch = o.optBoolean("showInternalChoch", d.showInternalChoch),
            showInternalBos = o.optBoolean("showInternalBos", d.showInternalBos),
            showInternalHigh = o.optBoolean("showInternalHigh", d.showInternalHigh),
            showInternalLow = o.optBoolean("showInternalLow", d.showInternalLow),
            internalLineStyle = StructureLineStyle.fromId(o.optString("internalLineStyle", d.internalLineStyle.id)),
            internalLabelSize = StructureLabelSize.fromId(o.optString("internalLabelSize", d.internalLabelSize.id)),
            internalBullColorHex = if (o.has("internalBullColorHex")) o.optLong("internalBullColorHex") else d.internalBullColorHex,
            internalBearColorHex = if (o.has("internalBearColorHex")) o.optLong("internalBearColorHex") else d.internalBearColorHex,
            internalHighColorHex = if (o.has("internalHighColorHex")) o.optLong("internalHighColorHex") else d.internalHighColorHex,
            internalLowColorHex = if (o.has("internalLowColorHex")) o.optLong("internalLowColorHex") else d.internalLowColorHex,
            internalSwingLength = o.optInt("internalSwingLength", d.internalSwingLength).coerceIn(2, 30),
            showExternalChoch = o.optBoolean("showExternalChoch", d.showExternalChoch),
            showExternalBos = o.optBoolean("showExternalBos", d.showExternalBos),
            showExternalHigh = o.optBoolean("showExternalHigh", d.showExternalHigh),
            showExternalLow = o.optBoolean("showExternalLow", d.showExternalLow),
            externalLineStyle = StructureLineStyle.fromId(o.optString("externalLineStyle", d.externalLineStyle.id)),
            externalLabelSize = StructureLabelSize.fromId(o.optString("externalLabelSize", d.externalLabelSize.id)),
            externalBullColorHex = if (o.has("externalBullColorHex")) o.optLong("externalBullColorHex") else d.externalBullColorHex,
            externalBearColorHex = if (o.has("externalBearColorHex")) o.optLong("externalBearColorHex") else d.externalBearColorHex,
            externalHighColorHex = if (o.has("externalHighColorHex")) o.optLong("externalHighColorHex") else d.externalHighColorHex,
            externalLowColorHex = if (o.has("externalLowColorHex")) o.optLong("externalLowColorHex") else d.externalLowColorHex,
            externalSwingLength = o.optInt("externalSwingLength", d.externalSwingLength).coerceIn(6, 60),
            showWeeklyHigh = o.optBoolean("showWeeklyHigh", d.showWeeklyHigh),
            showWeeklyLow = o.optBoolean("showWeeklyLow", d.showWeeklyLow),
            showMonthlyHigh = o.optBoolean("showMonthlyHigh", d.showMonthlyHigh),
            showMonthlyLow = o.optBoolean("showMonthlyLow", d.showMonthlyLow),
            weeklyLineStyle = StructureLineStyle.fromId(o.optString("weeklyLineStyle", d.weeklyLineStyle.id)),
            monthlyLineStyle = StructureLineStyle.fromId(o.optString("monthlyLineStyle", d.monthlyLineStyle.id)),
            htfLabelSize = StructureLabelSize.fromId(o.optString("htfLabelSize", d.htfLabelSize.id)),
            weeklyHighColorHex = if (o.has("weeklyHighColorHex")) o.optLong("weeklyHighColorHex") else d.weeklyHighColorHex,
            weeklyLowColorHex = if (o.has("weeklyLowColorHex")) o.optLong("weeklyLowColorHex") else d.weeklyLowColorHex,
            monthlyHighColorHex = if (o.has("monthlyHighColorHex")) o.optLong("monthlyHighColorHex") else d.monthlyHighColorHex,
            monthlyLowColorHex = if (o.has("monthlyLowColorHex")) o.optLong("monthlyLowColorHex") else d.monthlyLowColorHex
        )
    }
}
