package com.example.data.local

import com.example.model.ChartDrawing
import com.example.model.CrossoverMode
import com.example.model.DrawingLineStyle
import com.example.model.DrawingTool
import com.example.model.FibLevelConfig
import com.example.model.FibSettingsConfig
import com.example.model.IndicatorConfig
import com.example.model.IndicatorMaType
import com.example.model.IndicatorSource
import com.example.model.IndicatorType
import com.example.model.MarketStructureConfig
import com.example.model.PivotMethod
import com.example.model.PositionSettingsConfig
import com.example.model.StructureLabelSize
import com.example.model.StructureLineStyle
import org.json.JSONArray
import org.json.JSONObject

internal object ChartJsonCodecs {

    fun encodeFibConfig(cfg: FibSettingsConfig): JSONObject = JSONObject().apply {
        val levelsArr = JSONArray()
        cfg.levels.forEach { lvl ->
            levelsArr.put(JSONObject().apply {
                put("ratio", lvl.ratio)
                put("enabled", lvl.enabled)
                put("colorHex", lvl.colorHex)
            })
        }
        put("levels", levelsArr)
        put("showPrices", cfg.showPrices)
        put("showRatios", cfg.showRatios)
        put("labelsAsPercent", cfg.labelsAsPercent)
        put("showTrendLine", cfg.showTrendLine)
        put("reverse", cfg.reverse)
        put("useSingleColor", cfg.useSingleColor)
        put("labelsOnRight", cfg.labelsOnRight)
        put("showBackground", cfg.showBackground)
    }

    fun parseFibConfig(o: JSONObject, tool: DrawingTool): FibSettingsConfig {
        val def = FibSettingsConfig.defaultFor(tool)
        val levels = o.optJSONArray("levels")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val ratio = item.optDouble("ratio", Double.NaN)
                    if (!ratio.isFinite()) continue
                    add(
                        FibLevelConfig(
                            ratio = ratio,
                            enabled = item.optBoolean("enabled", true),
                            colorHex = if (item.has("colorHex")) item.optLong("colorHex") else 0xFF2962FFL
                        )
                    )
                }
            }
        }?.takeIf { it.isNotEmpty() } ?: def.levels

        return FibSettingsConfig(
            levels = levels,
            showPrices = o.optBoolean("showPrices", def.showPrices),
            showRatios = o.optBoolean("showRatios", def.showRatios),
            labelsAsPercent = o.optBoolean("labelsAsPercent", def.labelsAsPercent),
            showTrendLine = o.optBoolean("showTrendLine", def.showTrendLine),
            reverse = o.optBoolean("reverse", def.reverse),
            useSingleColor = o.optBoolean("useSingleColor", def.useSingleColor),
            labelsOnRight = o.optBoolean("labelsOnRight", def.labelsOnRight),
            showBackground = o.optBoolean("showBackground", def.showBackground)
        )
    }

    fun encodePositionConfig(cfg: PositionSettingsConfig): JSONObject = JSONObject().apply {
        put("accountSize", cfg.accountSize)
        put("riskPercent", cfg.riskPercent)
        put("defaultRiskReward", cfg.defaultRiskReward)
        put("profitColorHex", cfg.profitColorHex)
        put("stopColorHex", cfg.stopColorHex)
        put("entryColorHex", cfg.entryColorHex)
        put("compactStats", cfg.compactStats)
        put("showTargetStopTags", cfg.showTargetStopTags)
        put("showEntryLine", cfg.showEntryLine)
        put("entryLineWidth", cfg.entryLineWidth.toDouble())
        put("alwaysShowDetails", cfg.alwaysShowDetails)
    }

    fun parsePositionConfig(o: JSONObject): PositionSettingsConfig {
        val d = PositionSettingsConfig()
        return PositionSettingsConfig(
            accountSize = o.optDouble("accountSize", d.accountSize).coerceIn(1.0, 1_000_000_000.0),
            riskPercent = o.optDouble("riskPercent", d.riskPercent).coerceIn(0.05, 100.0),
            defaultRiskReward = o.optDouble("defaultRiskReward", d.defaultRiskReward).coerceIn(0.2, 20.0),
            profitColorHex = if (o.has("profitColorHex")) o.optLong("profitColorHex") else d.profitColorHex,
            stopColorHex = if (o.has("stopColorHex")) o.optLong("stopColorHex") else d.stopColorHex,
            entryColorHex = if (o.has("entryColorHex")) o.optLong("entryColorHex") else d.entryColorHex,
            compactStats = o.optBoolean("compactStats", d.compactStats),
            showTargetStopTags = o.optBoolean("showTargetStopTags", d.showTargetStopTags),
            showEntryLine = o.optBoolean("showEntryLine", d.showEntryLine),
            entryLineWidth = o.optDouble("entryLineWidth", d.entryLineWidth.toDouble()).toFloat().coerceIn(0.5f, 8f),
            alwaysShowDetails = o.optBoolean("alwaysShowDetails", d.alwaysShowDetails)
        )
    }

    fun encodeDrawingTemplate(d: ChartDrawing): JSONObject = JSONObject().apply {
        put("tool", d.tool.id)
        put("colorHex", d.colorHex)
        put("strokeWidth", d.strokeWidth.toDouble())
        put("style", d.lineStyle.id)
        put("fillAlpha", d.fillAlpha.toDouble())
        put("showLabels", d.showLabels)
        put("extendLeft", d.extendLeft)
        put("extendRight", d.extendRight)
        d.fibConfig?.let { put("fibConfig", encodeFibConfig(it)) }
        d.positionConfig?.let { put("positionConfig", encodePositionConfig(it)) }
    }

    fun parseDrawingTemplate(o: JSONObject): ChartDrawing? {
        val tool = DrawingTool.fromId(o.optString("tool"))
        return ChartDrawing(
            id = "tpl_${tool.id}",
            instrumentKey = "",
            tool = tool,
            points = emptyList(),
            colorHex = if (o.has("colorHex")) o.optLong("colorHex") else 0xFF2962FFL,
            strokeWidth = o.optDouble("strokeWidth", 2.0).toFloat().coerceIn(1f, 8f),
            lineStyle = DrawingLineStyle.fromId(o.optString("style", "solid")),
            fillAlpha = o.optDouble("fillAlpha", 0.14).toFloat().coerceIn(0f, 0.7f),
            showLabels = o.optBoolean("showLabels", true),
            extendLeft = o.optBoolean("extendLeft", false),
            extendRight = o.optBoolean("extendRight", false),
            fibConfig = o.optJSONObject("fibConfig")?.let { parseFibConfig(it, tool) },
            positionConfig = o.optJSONObject("positionConfig")?.let(::parsePositionConfig)
        )
    }

    fun encodeIndicatorConfig(ind: IndicatorConfig): JSONObject = JSONObject().apply {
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
        if (ind.type == IndicatorType.CUSTOM_SCRIPT) {
            ind.customScriptId?.let { put("customScriptId", it) }
            ind.customScriptName?.let { put("customScriptName", it) }
            put("customScriptOverlay", ind.customScriptOverlay)
            put("customScriptLineWidth", ind.customScriptLineWidth.toDouble())
            if (ind.customScriptInputOverrides.isNotEmpty()) {
                val mapObj = JSONObject()
                ind.customScriptInputOverrides.forEach { (k, v) -> mapObj.put(k, v) }
                put("customScriptInputOverrides", mapObj)
            }
        }
    }

    fun parseIndicatorConfig(o: JSONObject): IndicatorConfig? {
        val type = IndicatorType.fromId(o.optString("type")) ?: return null
        return IndicatorConfig(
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
            paneDividerWidthDp = o.optDouble("paneDividerWidthDp", 0.1).toFloat().coerceIn(0.1f, 4f),
            paneShowGrid = o.optBoolean("paneShowGrid", true),
            paneShowLevels = o.optBoolean("paneShowLevels", true),
            paneAutoScale = o.optBoolean("paneAutoScale", true),
            paneMinValue = if (o.has("paneMinValue") && !o.isNull("paneMinValue")) o.optDouble("paneMinValue") else null,
            paneMaxValue = if (o.has("paneMaxValue") && !o.isNull("paneMaxValue")) o.optDouble("paneMaxValue") else null,
            marketStructure = o.optJSONObject("marketStructure")?.let(::parseMarketStructure) ?: MarketStructureConfig(),
            customScriptId = o.optString("customScriptId").takeIf { it.isNotBlank() },
            customScriptName = o.optString("customScriptName").takeIf { it.isNotBlank() },
            customScriptOverlay = o.optBoolean("customScriptOverlay", true),
            customScriptLineWidth = o.optDouble("customScriptLineWidth", 1.6).toFloat().coerceIn(0.5f, 5f),
            customScriptInputOverrides = o.optJSONObject("customScriptInputOverrides")?.let { obj ->
                buildMap {
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        put(k, obj.optString(k))
                    }
                }
            } ?: emptyMap()
        )
    }

    fun encodeMarketStructure(ms: MarketStructureConfig): JSONObject = JSONObject().apply {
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

    fun parseMarketStructure(o: JSONObject): MarketStructureConfig {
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
