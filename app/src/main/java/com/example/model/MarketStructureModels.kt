package com.example.model

enum class StructureLineStyle(val id: String, val label: String) {
    SOLID("solid", "Solid"),
    DASHED("dashed", "Dashed"),
    DOTTED("dotted", "Dotted");

    companion object {
        fun fromId(id: String): StructureLineStyle = entries.find { it.id == id } ?: SOLID
    }
}

enum class StructureLabelSize(val id: String, val label: String, val fontSizeSp: Float) {
    SMALL("small", "Small", 8.5f),
    MEDIUM("medium", "Medium", 10.0f),
    LARGE("large", "Large", 11.5f);

    companion object {
        fun fromId(id: String): StructureLabelSize = entries.find { it.id == id } ?: MEDIUM
    }
}

data class MarketStructureConfig(
    // 1. Internal Structure toggles
    val showInternalChoch: Boolean = true,
    val showInternalBos: Boolean = true,
    val showInternalHigh: Boolean = true,
    val showInternalLow: Boolean = true,

    // Internal Structure customization
    val internalLineStyle: StructureLineStyle = StructureLineStyle.DASHED,
    val internalLabelSize: StructureLabelSize = StructureLabelSize.SMALL,
    val internalBullColorHex: Long = 0xFF26C6DAL,
    val internalBearColorHex: Long = 0xFFEC407AL,
    val internalHighColorHex: Long = 0xFF26A69AL,
    val internalLowColorHex: Long = 0xFFFFB74DL,
    val internalSwingLength: Int = 5,

    // 2. External Structure toggles
    val showExternalChoch: Boolean = true,
    val showExternalBos: Boolean = true,
    val showExternalHigh: Boolean = true,
    val showExternalLow: Boolean = true,

    // External Structure customization
    val externalLineStyle: StructureLineStyle = StructureLineStyle.SOLID,
    val externalLabelSize: StructureLabelSize = StructureLabelSize.MEDIUM,
    val externalBullColorHex: Long = 0xFF089981L,
    val externalBearColorHex: Long = 0xFFF23645L,
    val externalHighColorHex: Long = 0xFF2962FFL,
    val externalLowColorHex: Long = 0xFFF5A524L,
    val externalSwingLength: Int = 20,

    // 3. Weekly / Monthly Levels toggles
    val showWeeklyHigh: Boolean = true,
    val showWeeklyLow: Boolean = true,
    val showMonthlyHigh: Boolean = true,
    val showMonthlyLow: Boolean = true,

    // Weekly / Monthly customization
    val weeklyLineStyle: StructureLineStyle = StructureLineStyle.DOTTED,
    val monthlyLineStyle: StructureLineStyle = StructureLineStyle.DASHED,
    val htfLabelSize: StructureLabelSize = StructureLabelSize.SMALL,
    val weeklyHighColorHex: Long = 0xFFAB47BCL,
    val weeklyLowColorHex: Long = 0xFFAB47BCL,
    val monthlyHighColorHex: Long = 0xFFF5A524L,
    val monthlyLowColorHex: Long = 0xFFF5A524L
)

enum class StructureScope {
    INTERNAL,
    EXTERNAL
}

enum class StructureBreakKind {
    BOS,
    CHOCH
}

enum class StructureExtremeKind {
    HIGH,
    LOW
}

enum class HtfLevelKind {
    WEEKLY_HIGH,
    WEEKLY_LOW,
    MONTHLY_HIGH,
    MONTHLY_LOW
}

data class StructureBreakEvent(
    val scope: StructureScope,
    val kind: StructureBreakKind,
    val isBullish: Boolean,
    val fromBar: Int,
    val toBar: Int,
    val price: Double
)

data class SwingPointMarker(
    val scope: StructureScope,
    val kind: StructureExtremeKind,
    val barIndex: Int,
    val price: Double,
    val tag: String
)

data class ActiveStructureLevel(
    val scope: StructureScope,
    val kind: StructureExtremeKind,
    val startBar: Int,
    val endBar: Int,
    val price: Double,
    val label: String
)

data class HtfStructureLevel(
    val kind: HtfLevelKind,
    val startBar: Int,
    val endBar: Int,
    val price: Double,
    val label: String,
    val isCurrentPeriod: Boolean
)

data class MarketStructureResult(
    val breaks: List<StructureBreakEvent>,
    val swingPoints: List<SwingPointMarker>,
    val activeLevels: List<ActiveStructureLevel>,
    val htfLevels: List<HtfStructureLevel>
)
