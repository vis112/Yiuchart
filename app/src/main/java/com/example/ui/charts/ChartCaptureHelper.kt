package com.example.ui.charts

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.PixelCopy
import android.view.View
import android.view.Window
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import androidx.core.view.drawToBitmap
import com.example.R
import com.example.ui.theme.YcAccent
import com.example.ui.theme.YcCard
import com.example.ui.theme.YcInk
import com.example.ui.theme.YcLine
import com.example.ui.theme.YcMuted
import com.example.ui.theme.YcSurface
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.min
import kotlin.math.roundToInt

object ChartCaptureHelper {

    suspend fun captureChartBounds(
        view: View,
        bounds: Rect?,
        isDarkTheme: Boolean = true,
        chartLayer: GraphicsLayer? = null
    ): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && view.isAttachedToWindow) {
            val window = view.context.findWindow()
            if (window != null) {
                val pixelCopyBitmap = captureWithPixelCopy(window, view, bounds, isDarkTheme)
                if (pixelCopyBitmap != null) {
                    return pixelCopyBitmap
                }
            }
        }

        if (chartLayer != null) {
            try {
                val layerBitmap = chartLayer.toImageBitmap().asAndroidBitmap()
                if (layerBitmap.width >= 16 && layerBitmap.height >= 16) {
                    return applyYouChartWatermark(view.context, layerBitmap, isDarkTheme)
                }
            } catch (_: Exception) {
                // Fall through to legacy fallback on pre-O devices if layer snapshot fails
            }
        }

        return try {
            val full = view.drawToBitmap()
            val cropped = if (bounds == null || bounds.width < 16f || bounds.height < 16f) {
                full
            } else {
                val left = bounds.left.roundToInt().coerceIn(0, (full.width - 2).coerceAtLeast(0))
                val top = bounds.top.roundToInt().coerceIn(0, (full.height - 2).coerceAtLeast(0))
                val width = bounds.width.roundToInt().coerceIn(1, full.width - left)
                val height = bounds.height.roundToInt().coerceIn(1, full.height - top)
                Bitmap.createBitmap(full, left, top, width, height)
            }
            applyYouChartWatermark(view.context, cropped, isDarkTheme)
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun captureWithPixelCopy(
        window: Window,
        view: View,
        bounds: Rect?,
        isDarkTheme: Boolean
    ): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        if (view.width < 16 || view.height < 16) return null

        val loc = IntArray(2)
        view.getLocationInWindow(loc)
        val decorW = window.decorView.width.takeIf { it > 1 } ?: (loc[0] + view.width)
        val decorH = window.decorView.height.takeIf { it > 1 } ?: (loc[1] + view.height)

        val srcRect = if (bounds == null || bounds.width < 16f || bounds.height < 16f) {
            val left = loc[0].coerceIn(0, (decorW - 2).coerceAtLeast(0))
            val top = loc[1].coerceIn(0, (decorH - 2).coerceAtLeast(0))
            val right = (loc[0] + view.width).coerceIn(left + 1, decorW.coerceAtLeast(left + 1))
            val bottom = (loc[1] + view.height).coerceIn(top + 1, decorH.coerceAtLeast(top + 1))
            android.graphics.Rect(left, top, right, bottom)
        } else {
            val left = (loc[0] + bounds.left.roundToInt()).coerceIn(0, (decorW - 2).coerceAtLeast(0))
            val top = (loc[1] + bounds.top.roundToInt()).coerceIn(0, (decorH - 2).coerceAtLeast(0))
            val right = (loc[0] + bounds.right.roundToInt()).coerceIn(left + 1, decorW.coerceAtLeast(left + 1))
            val bottom = (loc[1] + bounds.bottom.roundToInt()).coerceIn(top + 1, decorH.coerceAtLeast(top + 1))
            android.graphics.Rect(left, top, right, bottom)
        }

        if (srcRect.width() < 16 || srcRect.height() < 16) return null

        val dest = Bitmap.createBitmap(srcRect.width(), srcRect.height(), Bitmap.Config.ARGB_8888)
        return suspendCancellableCoroutine { cont ->
            try {
                PixelCopy.request(
                    window,
                    srcRect,
                    dest,
                    { copyResult ->
                        if (!cont.isActive) {
                            if (!dest.isRecycled) dest.recycle()
                            return@request
                        }
                        if (copyResult == PixelCopy.SUCCESS) {
                            cont.resume(applyYouChartWatermark(view.context, dest, isDarkTheme))
                        } else {
                            if (!dest.isRecycled) dest.recycle()
                            cont.resume(null)
                        }
                    },
                    Handler(Looper.getMainLooper())
                )
            } catch (_: Exception) {
                if (!dest.isRecycled) dest.recycle()
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    private tailrec fun Context.findWindow(): Window? = when (this) {
        is Activity -> window
        is ContextWrapper -> baseContext.findWindow()
        else -> null
    }

    private fun applyYouChartWatermark(
        context: Context,
        source: Bitmap,
        isDarkTheme: Boolean
    ): Bitmap {
        val result = if (source.isMutable && source.config == Bitmap.Config.ARGB_8888) {
            source
        } else {
            source.copy(Bitmap.Config.ARGB_8888, true)
        }
        val w = result.width.toFloat()
        val h = result.height.toFloat()
        if (w < 80f || h < 60f) return result

        val canvas = Canvas(result)
        val scale = (min(w, h) / 360f).coerceIn(1.0f, 3.5f)

        // Subtle center-plot YouChart background watermark
        val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDarkTheme) {
                android.graphics.Color.argb(26, 255, 255, 255)
            } else {
                android.graphics.Color.argb(24, 15, 23, 42)
            }
            textSize = 34f * scale
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.05f
        }
        val centerMetrics = centerPaint.fontMetrics
        val centerX = w * 0.44f
        val centerY = h * 0.47f - (centerMetrics.ascent + centerMetrics.descent) * 0.5f
        canvas.drawText("YouChart", centerX, centerY, centerPaint)

        // Crisp bottom-left branded YouChart watermark pill with exact launcher logo
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDarkTheme) {
                android.graphics.Color.argb(235, 235, 241, 250)
            } else {
                android.graphics.Color.argb(235, 15, 23, 42)
            }
            textSize = 11.5f * scale
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val label = "YouChart"
        val textW = textPaint.measureText(label)
        val fm = textPaint.fontMetrics
        val textH = fm.descent - fm.ascent

        val padH = 7f * scale
        val padV = 4.5f * scale
        val logoBitmap = try {
            BitmapFactory.decodeResource(context.resources, R.drawable.yc_splash_logo)
        } catch (_: Exception) {
            null
        }
        val iconSize = if (logoBitmap != null) 16f * scale else 0f
        val iconGap = if (logoBitmap != null) 6f * scale else 0f
        val pillW = padH * 2f + iconSize + iconGap + textW
        val pillH = maxOf(textH + padV * 2f, iconSize + padV * 1.4f)

        val left = (10f * scale).coerceAtMost((w - pillW - 6f * scale).coerceAtLeast(4f))
        val bottom = (h - 28f * scale).coerceIn(pillH + 4f * scale, h - 4f * scale)
        val top = bottom - pillH
        val pillRect = RectF(left, top, left + pillW, bottom)
        val cornerR = 7f * scale

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDarkTheme) {
                android.graphics.Color.argb(215, 18, 24, 36)
            } else {
                android.graphics.Color.argb(225, 255, 255, 255)
            }
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(145, 41, 98, 255)
            style = Paint.Style.STROKE
            strokeWidth = 1f * scale
        }
        canvas.drawRoundRect(pillRect, cornerR, cornerR, bgPaint)
        canvas.drawRoundRect(pillRect, cornerR, cornerR, borderPaint)

        val glyphLeft = left + padH
        val glyphCenterY = (top + bottom) * 0.5f

        if (logoBitmap != null) {
            val iconTop = glyphCenterY - iconSize * 0.5f
            val iconRect = RectF(glyphLeft, iconTop, glyphLeft + iconSize, iconTop + iconSize)
            val iconRadius = 4f * scale
            val saveCount = canvas.save()
            val clipPath = Path().apply {
                addRoundRect(iconRect, iconRadius, iconRadius, Path.Direction.CW)
            }
            canvas.clipPath(clipPath)
            val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(logoBitmap, null, iconRect, bitmapPaint)
            canvas.restoreToCount(saveCount)

            val iconBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(90, 255, 255, 255)
                style = Paint.Style.STROKE
                strokeWidth = 0.7f * scale
            }
            canvas.drawRoundRect(iconRect, iconRadius, iconRadius, iconBorderPaint)
            logoBitmap.recycle()
        }

        val textX = glyphLeft + iconSize + iconGap
        val textY = glyphCenterY - (fm.ascent + fm.descent) * 0.5f
        canvas.drawText(label, textX, textY, textPaint)

        return result
    }

    fun saveSnapshotToGallery(context: Context, bitmap: Bitmap, symbolLabel: String): Boolean {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeSym = symbolLabel.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val fileName = "YouChart_${safeSym}_$stamp.png"

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/YouChart")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                Toast.makeText(context, "Saved to Pictures/YouChart", Toast.LENGTH_SHORT).show()
                true
            } else {
                // Save to app external files or cache and notify cleanly without legacy storage permission
                val dir = File(context.cacheDir, "screenshots").apply { mkdirs() }
                val file = File(dir, fileName)
                FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
                Toast.makeText(context, "Snapshot saved to app cache — tap Share to export", Toast.LENGTH_SHORT).show()
                true
            }
        } catch (_: Exception) {
            Toast.makeText(context, "Could not save snapshot", Toast.LENGTH_SHORT).show()
            false
        }
    }

    fun shareSnapshot(context: Context, bitmap: Bitmap, symbolLabel: String) {
        try {
            val dir = File(context.cacheDir, "screenshots").apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val safeSym = symbolLabel.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val file = File(dir, "YouChart_${safeSym}_$stamp.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "YouChart · $symbolLabel")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Chart Snapshot"))
        } catch (_: Exception) {
            Toast.makeText(context, "Unable to open share sheet", Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
fun SnapshotPreviewDialog(
    bitmap: Bitmap,
    symbolLabel: String,
    timeframeLabel: String,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    val ratio = (bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1).toFloat()).coerceIn(0.6f, 2.2f)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(YcSurface)
                .border(1.dp, YcLine, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Chart Snapshot", color = YcInk, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("$symbolLabel · $timeframeLabel", color = YcMuted, fontSize = 11.sp)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close preview", tint = YcMuted)
                }
            }

            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Captured chart snapshot",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(ratio)
                    .clip(RoundedCornerShape(10.dp))
                    .background(YcCard)
                    .border(1.dp, YcLine, RoundedCornerShape(10.dp))
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onSave,
                    modifier = Modifier.weight(1f).testTag("snapshot_save_button")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, tint = YcInk, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save", color = YcInk, fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = onShare,
                    colors = ButtonDefaults.buttonColors(containerColor = YcAccent),
                    modifier = Modifier.weight(1f).testTag("snapshot_share_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
