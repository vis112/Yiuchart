package com.example.data.repository

import com.example.data.local.AlertDao
import com.example.data.local.AlertHistoryEntity
import com.example.data.local.ChartDrawingEntity
import com.example.data.local.DrawingDao
import com.example.data.local.PriceAlertEntity
import com.example.model.AlertCondition
import com.example.model.AlertHistoryEntry
import com.example.model.AlertTriggerMode
import com.example.model.ChartDrawing
import com.example.model.ChartPoint
import com.example.model.DrawingTool
import com.example.model.PriceAlert
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class AlertsAndDrawingsRepository(
    private val alertDao: AlertDao,
    private val drawingDao: DrawingDao
) {
    @Volatile var onAlertUpserted: ((PriceAlertEntity) -> Unit)? = null
    @Volatile var onAlertDeleted: ((String) -> Unit)? = null
    @Volatile var onAlertHistoryAdded: ((AlertHistoryEntity) -> Unit)? = null
    @Volatile var onAlertHistoryCleared: ((List<AlertHistoryEntity>) -> Unit)? = null
    @Volatile var onDrawingUpserted: ((ChartDrawingEntity) -> Unit)? = null
    @Volatile var onDrawingDeleted: ((String) -> Unit)? = null
    @Volatile var onDrawingsCleared: ((List<ChartDrawingEntity>) -> Unit)? = null

    private val _triggeredEvents = MutableSharedFlow<AlertHistoryEntry>(extraBufferCapacity = 16)
    val triggeredEvents: SharedFlow<AlertHistoryEntry> = _triggeredEvents.asSharedFlow()

    val alerts: Flow<List<PriceAlert>> = alertDao.observeAlerts().map { list ->
        list.map { it.toDomain() }
    }

    val history: Flow<List<AlertHistoryEntry>> = alertDao.observeHistory().map { list ->
        list.map { it.toDomain() }
    }

    fun observeDrawings(instrumentKey: String): Flow<List<ChartDrawing>> {
        return drawingDao.observeDrawings(instrumentKey).map { list ->
            list.map { it.toDomain() }
        }
    }

    suspend fun createAlert(
        instrumentKey: String,
        symbolLabel: String,
        condition: AlertCondition,
        price: Double,
        triggerMode: AlertTriggerMode,
        message: String,
        decimals: Int,
        currentPrice: Double?
    ): PriceAlert {
        val alert = PriceAlert(
            id = "al_${UUID.randomUUID().toString().take(8)}",
            instrumentKey = instrumentKey,
            symbolLabel = symbolLabel,
            condition = condition,
            price = price,
            triggerMode = triggerMode,
            active = true,
            message = message.trim(),
            decimals = decimals,
            lastEvaluatedPrice = currentPrice,
            createdAt = System.currentTimeMillis()
        )
        val entity = alert.toEntity()
        alertDao.upsertAlert(entity)
        onAlertUpserted?.invoke(entity)
        return alert
    }

    suspend fun updateAlert(alert: PriceAlert) {
        val entity = alert.toEntity()
        alertDao.upsertAlert(entity)
        onAlertUpserted?.invoke(entity)
    }

    suspend fun moveAlertPrice(alert: PriceAlert, newPrice: Double) {
        if (!newPrice.isFinite() || newPrice <= 0.0) return
        val entity = alert.copy(
            price = newPrice,
            lastEvaluatedPrice = null
        ).toEntity()
        alertDao.upsertAlert(entity)
        onAlertUpserted?.invoke(entity)
    }

    suspend fun toggleAlertActive(alert: PriceAlert) {
        val entity = alert.copy(active = !alert.active).toEntity()
        alertDao.upsertAlert(entity)
        onAlertUpserted?.invoke(entity)
    }

    suspend fun deleteAlert(id: String) {
        alertDao.deleteAlert(id)
        onAlertDeleted?.invoke(id)
    }

    suspend fun clearHistory() {
        val entries = alertDao.getAllHistoryOnce()
        alertDao.clearHistory()
        onAlertHistoryCleared?.invoke(entries)
    }

    /** Evaluates active alerts against latest price tick for [instrumentKey]. */
    suspend fun evaluateTick(instrumentKey: String, currentPrice: Double) {
        if (!currentPrice.isFinite() || currentPrice <= 0.0) return
        val activeForSym = alertDao.getActiveAlertsOnce().filter { it.instrumentKey == instrumentKey }
        val now = System.currentTimeMillis()
        for (entity in activeForSym) {
            val prev = entity.lastEvaluatedPrice
            val cond = AlertCondition.fromId(entity.conditionId)
            val target = entity.price
            val fired = when (cond) {
                AlertCondition.ABOVE -> currentPrice > target && (prev == null || prev <= target)
                AlertCondition.BELOW -> currentPrice < target && (prev == null || prev >= target)
                AlertCondition.CROSSING_UP -> prev != null && prev < target && currentPrice >= target
                AlertCondition.CROSSING_DOWN -> prev != null && prev > target && currentPrice <= target
                AlertCondition.CROSSING -> prev != null && (
                    (prev < target && currentPrice >= target) ||
                        (prev > target && currentPrice <= target)
                    )
            }

            val cooldownOk = entity.lastTriggeredAt == null || (now - entity.lastTriggeredAt) >= 30_000L
            if (fired && cooldownOk) {
                val trigMode = AlertTriggerMode.fromId(entity.triggerModeId)
                val nextActive = trigMode == AlertTriggerMode.EVERY
                val hist = AlertHistoryEntry(
                    id = "ah_${UUID.randomUUID().toString().take(8)}",
                    alertId = entity.id,
                    instrumentKey = entity.instrumentKey,
                    symbolLabel = entity.symbolLabel,
                    condition = cond,
                    targetPrice = target,
                    hitPrice = currentPrice,
                    message = entity.message,
                    decimals = entity.decimals,
                    triggeredAt = now
                )
                val histEntity = hist.toEntity()
                val updatedAlert = entity.copy(
                    active = nextActive,
                    lastEvaluatedPrice = currentPrice,
                    triggeredCount = entity.triggeredCount + 1,
                    lastTriggeredAt = now
                )
                alertDao.insertHistory(histEntity)
                alertDao.upsertAlert(updatedAlert)
                onAlertHistoryAdded?.invoke(histEntity)
                onAlertUpserted?.invoke(updatedAlert)
                _triggeredEvents.tryEmit(hist)
            } else if (prev != currentPrice) {
                alertDao.upsertAlert(entity.copy(lastEvaluatedPrice = currentPrice))
            }
        }
    }

    suspend fun saveDrawing(drawing: ChartDrawing) {
        val entity = drawing.toEntity()
        drawingDao.upsertDrawing(entity)
        onDrawingUpserted?.invoke(entity)
    }

    suspend fun deleteDrawing(id: String) {
        drawingDao.deleteDrawing(id)
        onDrawingDeleted?.invoke(id)
    }

    suspend fun clearDrawings(instrumentKey: String) {
        val existing = drawingDao.getDrawingsByInstrumentOnce(instrumentKey)
        drawingDao.clearDrawings(instrumentKey)
        onDrawingsCleared?.invoke(existing)
    }

    private fun PriceAlertEntity.toDomain() = PriceAlert(
        id = id,
        instrumentKey = instrumentKey,
        symbolLabel = symbolLabel,
        condition = AlertCondition.fromId(conditionId),
        price = price,
        triggerMode = AlertTriggerMode.fromId(triggerModeId),
        active = active,
        message = message,
        decimals = decimals,
        lastEvaluatedPrice = lastEvaluatedPrice,
        createdAt = createdAt,
        triggeredCount = triggeredCount,
        lastTriggeredAt = lastTriggeredAt
    )

    private fun PriceAlert.toEntity() = PriceAlertEntity(
        id = id,
        instrumentKey = instrumentKey,
        symbolLabel = symbolLabel,
        conditionId = condition.id,
        price = price,
        triggerModeId = triggerMode.id,
        active = active,
        message = message,
        decimals = decimals,
        lastEvaluatedPrice = lastEvaluatedPrice,
        createdAt = createdAt,
        triggeredCount = triggeredCount,
        lastTriggeredAt = lastTriggeredAt
    )

    private fun AlertHistoryEntity.toDomain() = AlertHistoryEntry(
        id = id,
        alertId = alertId,
        instrumentKey = instrumentKey,
        symbolLabel = symbolLabel,
        condition = AlertCondition.fromId(conditionId),
        targetPrice = targetPrice,
        hitPrice = hitPrice,
        message = message,
        decimals = decimals,
        triggeredAt = triggeredAt
    )

    private fun AlertHistoryEntry.toEntity() = AlertHistoryEntity(
        id = id,
        alertId = alertId,
        instrumentKey = instrumentKey,
        symbolLabel = symbolLabel,
        conditionId = condition.id,
        targetPrice = targetPrice,
        hitPrice = hitPrice,
        message = message,
        decimals = decimals,
        triggeredAt = triggeredAt
    )

    private fun ChartDrawingEntity.toDomain(): ChartDrawing {
        val tool = DrawingTool.fromId(toolId)
        var lineStyle = com.example.model.DrawingLineStyle.SOLID
        var fillAlpha = 0.14f
        var showLabels = true
        var customText = ""
        var locked = false
        var extendLeft = false
        var extendRight = false
        var fibConfig: com.example.model.FibSettingsConfig? = null
        var positionConfig: com.example.model.PositionSettingsConfig? = null
        val pts = try {
            val trimmed = pointsJson.trim()
            val arr = if (trimmed.startsWith("{")) {
                val root = JSONObject(trimmed)
                lineStyle = com.example.model.DrawingLineStyle.fromId(root.optString("style", "solid"))
                fillAlpha = root.optDouble("fillAlpha", 0.14).toFloat().coerceIn(0f, 0.7f)
                showLabels = root.optBoolean("showLabels", true)
                customText = root.optString("customText", "")
                locked = root.optBoolean("locked", false)
                extendLeft = root.optBoolean("extendLeft", false)
                extendRight = root.optBoolean("extendRight", false)
                fibConfig = root.optJSONObject("fibConfig")?.let {
                    com.example.data.local.ChartJsonCodecs.parseFibConfig(it, tool)
                }
                positionConfig = root.optJSONObject("positionConfig")?.let {
                    com.example.data.local.ChartJsonCodecs.parsePositionConfig(it)
                }
                root.optJSONArray("pts") ?: JSONArray()
            } else {
                JSONArray(trimmed)
            }
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val tVal = if (o.has("t") && !o.isNull("t")) o.optLong("t", -1L).takeIf { it > 0L } else null
                    add(ChartPoint(o.getDouble("x").toFloat(), o.getDouble("p"), tVal))
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
        return ChartDrawing(
            id = id,
            instrumentKey = instrumentKey,
            tool = tool,
            points = pts,
            colorHex = colorHex,
            strokeWidth = strokeWidth,
            lineStyle = lineStyle,
            fillAlpha = fillAlpha,
            showLabels = showLabels,
            customText = customText,
            locked = locked,
            extendLeft = extendLeft,
            extendRight = extendRight,
            fibConfig = fibConfig,
            positionConfig = positionConfig
        )
    }

    private fun ChartDrawing.toEntity(): ChartDrawingEntity {
        val arr = JSONArray()
        points.forEach { pt ->
            arr.put(JSONObject().apply {
                put("x", pt.barIndex.toDouble())
                put("p", pt.price)
                if (pt.timeMs != null && pt.timeMs > 0L) {
                    put("t", pt.timeMs)
                }
            })
        }
        val root = JSONObject().apply {
            put("pts", arr)
            put("style", lineStyle.id)
            put("fillAlpha", fillAlpha.toDouble())
            put("showLabels", showLabels)
            put("customText", customText)
            put("locked", locked)
            put("extendLeft", extendLeft)
            put("extendRight", extendRight)
            fibConfig?.let { put("fibConfig", com.example.data.local.ChartJsonCodecs.encodeFibConfig(it)) }
            positionConfig?.let { put("positionConfig", com.example.data.local.ChartJsonCodecs.encodePositionConfig(it)) }
        }
        return ChartDrawingEntity(
            id = id,
            instrumentKey = instrumentKey,
            toolId = tool.id,
            pointsJson = root.toString(),
            colorHex = colorHex,
            strokeWidth = strokeWidth
        )
    }
}
