package com.example.ui.charts

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.network.ExchangeCatalogData
import com.example.model.AlertCondition
import com.example.model.AlertHistoryEntry
import com.example.model.AlertTriggerMode
import com.example.model.PriceAlert
import com.example.ui.components.FilterChipPill
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.YcAccent
import com.example.ui.theme.YcAmber
import com.example.ui.theme.YcAmberBg
import com.example.ui.theme.YcAmberSoft
import com.example.ui.theme.YcBg
import com.example.ui.theme.YcCard
import com.example.ui.theme.YcCardElevated
import com.example.ui.theme.YcInk
import com.example.ui.theme.YcLine
import com.example.ui.theme.YcMuted
import com.example.ui.theme.YcNeg
import com.example.ui.theme.YcPos
import com.example.ui.theme.YcSurface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PriceAlertDialog(
    symbolLabel: String,
    lastPrice: Double?,
    decimals: Int,
    initialPrice: Double?,
    editingAlert: PriceAlert?,
    onSave: (AlertCondition, Double, AlertTriggerMode, String) -> Unit,
    onDelete: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val startPrice = editingAlert?.price ?: initialPrice ?: lastPrice ?: 0.0
    var priceText by remember(editingAlert, initialPrice) {
        mutableStateOf(
            if (startPrice > 0) String.format(Locale.US, "%.${decimals}f", startPrice) else ""
        )
    }
    var condition by remember(editingAlert) {
        mutableStateOf(editingAlert?.condition ?: AlertCondition.CROSSING)
    }
    var triggerMode by remember(editingAlert) {
        mutableStateOf(editingAlert?.triggerMode ?: AlertTriggerMode.ONCE)
    }
    var message by remember(editingAlert) {
        mutableStateOf(editingAlert?.message.orEmpty())
    }
    var error by remember { mutableStateOf<String?>(null) }

    val parsedPrice = priceText.toDoubleOrNull()
    val distancePct = if (parsedPrice != null && lastPrice != null && lastPrice > 0) {
        ((parsedPrice - lastPrice) / lastPrice) * 100.0
    } else null

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = YcCardElevated,
        titleContentColor = YcInk,
        title = {
            Text(
                text = if (editingAlert != null) "Edit Alert · $symbolLabel" else "Create Alert · $symbolLabel",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Last Price readout (matches .pa-last)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(YcCard)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text("Last price", color = YcMuted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Text(
                        text = ExchangeCatalogData.formatPrice(lastPrice, decimals),
                        color = YcInk,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }

                // Condition chips
                Text("Condition", color = YcMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AlertCondition.entries.forEach { cond ->
                        FilterChipPill(
                            label = "${cond.glyph} ${cond.label}",
                            selected = condition == cond,
                            onClick = { condition = cond }
                        )
                    }
                }

                // Target Price Input
                OutlinedTextField(
                    value = priceText,
                    onValueChange = {
                        priceText = it
                        error = null
                    },
                    label = { Text("Target price", color = YcMuted, fontSize = 12.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = YcAmber,
                        unfocusedBorderColor = YcLine,
                        focusedTextColor = YcInk,
                        unfocusedTextColor = YcInk
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("alert_price_input")
                )

                // Quick Offset Chips (-5%, -1%, Last, +1%, +5%)
                if (lastPrice != null && lastPrice > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(-5.0 to "-5%", -1.0 to "-1%", 0.0 to "Last", 1.0 to "+1%", 5.0 to "+5%").forEach { (pct, lbl) ->
                            val newP = lastPrice * (1.0 + pct / 100.0)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(999.dp))
                                    .border(1.dp, YcLine, RoundedCornerShape(999.dp))
                                    .clickable {
                                        priceText = String.format(Locale.US, "%.${decimals}f", newP)
                                        error = null
                                    }
                                    .padding(vertical = 6.dp)
                            ) {
                                Text(lbl, color = YcInk, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // Distance from last price
                distancePct?.let { pct ->
                    val col = if (pct >= 0) YcPos else YcNeg
                    Text(
                        text = "${if (pct >= 0) "+" else ""}${"%.2f".format(pct)}% from last price",
                        color = col,
                        fontFamily = JetBrainsMono,
                        fontSize = 11.sp
                    )
                }

                // Trigger mode
                Text("Trigger", color = YcMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AlertTriggerMode.entries.forEach { tm ->
                        FilterChipPill(tm.label, triggerMode == tm) { triggerMode = tm }
                    }
                }

                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Note (optional)", color = YcMuted, fontSize = 12.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = YcAccent,
                        unfocusedBorderColor = YcLine,
                        focusedTextColor = YcInk,
                        unfocusedTextColor = YcInk
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                error?.let { Text(it, color = YcNeg, fontSize = 12.sp) }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (editingAlert != null && onDelete != null) {
                    TextButton(onClick = { onDelete(editingAlert.id) }) {
                        Text("Delete", color = YcNeg)
                    }
                }
                Button(
                    onClick = {
                        val p = priceText.toDoubleOrNull()
                        if (p == null || !p.isFinite() || p <= 0.0) {
                            error = "Enter a valid positive price."
                        } else {
                            onSave(condition, p, triggerMode, message)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = YcAmber),
                    modifier = Modifier.testTag("alert_save_button")
                ) {
                    Text(
                        text = if (editingAlert != null) "Save" else "Create",
                        color = com.example.ui.theme.LocalYcColors.current.onAmber,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = YcMuted)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertsManagerSheet(
    symbolLabel: String,
    lastPrice: Double?,
    decimals: Int,
    alerts: List<PriceAlert>,
    history: List<AlertHistoryEntry>,
    onCreateNew: () -> Unit,
    onEditAlert: (PriceAlert) -> Unit,
    onToggleActive: (PriceAlert) -> Unit,
    onDeleteAlert: (String) -> Unit,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tab by remember { mutableStateOf("alerts") }
    val fmt = remember { SimpleDateFormat("MMM dd HH:mm", Locale.US) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = YcSurface,
        contentColor = YcInk
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.82f)
                .padding(horizontal = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Price Alerts",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = YcInk,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close alerts", tint = YcMuted)
                }
            }

            // Segmented Tabs: Alerts / History
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(YcCard)
                    .border(1.dp, YcLine, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("alerts" to "Alerts (${alerts.size})", "history" to "History (${history.size})").forEach { (id, lbl) ->
                    val sel = tab == id
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (sel) YcAccent else Color.Transparent)
                            .clickable { tab = id }
                            .padding(vertical = 8.dp)
                    ) {
                        Text(lbl, color = if (sel) Color.White else YcMuted, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            if (tab == "alerts") {
                // Dashed "+ New alert" button matching .pa-new
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(YcAmberBg)
                        .border(1.dp, YcAmber.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .clickable(onClick = onCreateNew)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("alerts_new_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = YcAmberSoft, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "New alert on $symbolLabel",
                        color = YcAmberSoft,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = ExchangeCatalogData.formatPrice(lastPrice, decimals),
                        color = YcInk,
                        fontFamily = JetBrainsMono,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(12.dp))

                if (alerts.isEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxWidth().padding(32.dp)
                    ) {
                        Text(
                            text = "No price alerts yet. Double-tap the chart and tap the amber + button, or tap above.",
                            color = YcMuted,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(alerts, key = { it.id }) { al ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(YcCard)
                                    .border(1.dp, YcLine, RoundedCornerShape(14.dp))
                                    .clickable { onEditAlert(al) }
                                    .padding(12.dp)
                            ) {
                                Icon(
                                    imageVector = if (al.active) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                                    contentDescription = null,
                                    tint = if (al.active) YcAmber else YcMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${al.symbolLabel} · ${al.condition.label} ${ExchangeCatalogData.formatPrice(al.price, al.decimals)}",
                                        color = if (al.active) YcInk else YcMuted,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = buildString {
                                            append(al.triggerMode.label)
                                            if (al.triggeredCount > 0) append(" · fired ${al.triggeredCount}×")
                                            if (al.message.isNotEmpty()) append(" · \"${al.message}\"")
                                        },
                                        color = YcMuted,
                                        fontSize = 11.sp
                                    )
                                }
                                Switch(
                                    checked = al.active,
                                    onCheckedChange = { onToggleActive(al) },
                                    colors = SwitchDefaults.colors(checkedThumbColor = YcBg, checkedTrackColor = YcAmber)
                                )
                                IconButton(onClick = { onDeleteAlert(al.id) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete alert", tint = YcMuted, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Triggered log", color = YcMuted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    if (history.isNotEmpty()) {
                        TextButton(onClick = onClearHistory) {
                            Text("Clear", color = YcAccent, fontSize = 12.sp)
                        }
                    }
                }
                if (history.isEmpty()) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().padding(32.dp)) {
                        Text("No triggered alerts yet.", color = YcMuted, fontSize = 13.sp)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(history, key = { it.id }) { h ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(YcCard)
                                    .border(1.dp, YcLine, RoundedCornerShape(14.dp))
                                    .padding(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${h.symbolLabel} ${h.condition.label} ${ExchangeCatalogData.formatPrice(h.targetPrice, h.decimals)}",
                                        color = YcInk,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = fmt.format(Date(h.triggeredAt)),
                                        color = YcMuted,
                                        fontSize = 11.sp
                                    )
                                }
                                Text(
                                    text = "Hit at ${ExchangeCatalogData.formatPrice(h.hitPrice, h.decimals)}",
                                    color = YcAmberSoft,
                                    fontFamily = JetBrainsMono,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                                if (h.message.isNotEmpty()) {
                                    Text(
                                        text = h.message,
                                        color = YcMuted,
                                        fontStyle = FontStyle.Italic,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(top = 3.dp)
                                    )
                                }
                            }
                        }
                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }
}
