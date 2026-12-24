package com.example.core.notification

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.core.graphics.drawable.IconCompat
import com.example.domain.model.UserSettings

/**
 * Generates and caches a crisp monochrome white speed bitmap for the Android status bar.
 * Uses tight visual ink bounds (no wasted ascent headroom) so 80% matches the previous full-height
 * 200% look, while 85%–200% push dramatically larger, heavier, edge-to-edge bold digits.
 */
class SpeedIconRenderer(
    private val sizePx: Int = 128
) {
    private val bitmap: Bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    private val canvas: Canvas = Canvas(bitmap)
    private val valueBounds = Rect()
    private val unitBounds = Rect()

    private val regularTypeface: Typeface = Typeface.create("sans-serif-condensed", Typeface.NORMAL)

    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = regularTypeface
        style = Paint.Style.FILL
    }

    private val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = regularTypeface
        style = Paint.Style.FILL
    }

    private var lastKey: String? = null
    private var cachedIcon: IconCompat? = null

    fun render(
        valueText: String,
        unitText: String,
        scalePercent: Int = UserSettings.DEFAULT_ICON_SCALE_PERCENT
    ): IconCompat {
        val clamped = scalePercent.coerceIn(
            UserSettings.MIN_ICON_SCALE_PERCENT,
            UserSettings.MAX_ICON_SCALE_PERCENT
        )
        val key = "$valueText|$unitText|$clamped"
        val existing = cachedIcon
        if (key == lastKey && existing != null) {
            return existing
        }

        bitmap.eraseColor(Color.TRANSPARENT)

        // Calibrate so 80% fills ~76% of the square (previous 200% visual size),
        // and 85%..200% grow dramatically larger using true ink bounds + full width.
        val progressAbove80 = ((clamped - 80).coerceAtLeast(0)) / 120f // 0f at 80%, 1f at 200%
        val below80Ratio = (clamped / 80f).coerceIn(0.45f, 1f)

        val targetTotalHeight = if (clamped <= 80) {
            sizePx * (0.44f + below80Ratio * 0.34f) // 40% -> ~0.61, 80% -> ~0.78
        } else {
            sizePx * (0.78f + progressAbove80 * 0.21f) // 80% -> 0.78, 200% -> 0.99 (edge-to-edge)
        }

        val valueShare = if (clamped <= 80) 0.62f else (0.62f + progressAbove80 * 0.14f) // up to 76% value!
        val unitShare = if (clamped <= 80) 0.32f else (0.32f - progressAbove80 * 0.10f)  // down to 22% unit
        val gap = (targetTotalHeight * (1f - valueShare - unitShare)).coerceAtLeast(1f)

        val targetValueHeight = targetTotalHeight * valueShare
        val targetUnitHeight = targetTotalHeight * unitShare
        val maxInkWidth = sizePx * (0.86f + if (clamped > 80) progressAbove80 * 0.13f else 0f)

        valuePaint.style = Paint.Style.FILL
        valuePaint.strokeWidth = 0f
        unitPaint.style = Paint.Style.FILL
        unitPaint.strokeWidth = 0f

        fitByInkBounds(valuePaint, valueText, targetValueHeight, maxInkWidth, valueBounds, maxScaleX = 1.28f)
        fitByInkBounds(unitPaint, unitText, targetUnitHeight, maxInkWidth, unitBounds, maxScaleX = 1.18f)

        val actualValueH = valueBounds.height().toFloat().coerceAtLeast(1f)
        val actualUnitH = unitBounds.height().toFloat().coerceAtLeast(1f)
        val usedTotalH = actualValueH + gap + actualUnitH

        val cx = sizePx / 2f
        val topY = (sizePx - usedTotalH) / 2f
        val valueBaseline = topY - valueBounds.top
        val unitBaseline = topY + actualValueH + gap - unitBounds.top

        canvas.drawText(valueText, cx, valueBaseline, valuePaint)
        canvas.drawText(unitText, cx, unitBaseline, unitPaint)

        // Fresh immutable copy so NotificationManager never reads a mutated buffer
        val snapshot = bitmap.copy(Bitmap.Config.ARGB_8888, false)
        val icon = IconCompat.createWithBitmap(snapshot)
        lastKey = key
        cachedIcon = icon
        return icon
    }

    private fun fitByInkBounds(
        paint: Paint,
        text: String,
        targetHeight: Float,
        maxWidth: Float,
        bounds: Rect,
        maxScaleX: Float
    ) {
        paint.textScaleX = 1f
        paint.textSize = 100f
        paint.getTextBounds(text, 0, text.length, bounds)
        val refHeight = bounds.height().toFloat().coerceAtLeast(1f)
        val desiredSize = (100f * (targetHeight / refHeight)).coerceIn(12f, sizePx * 1.45f)
        paint.textSize = desiredSize
        paint.getTextBounds(text, 0, text.length, bounds)

        val inkW = bounds.width().toFloat().coerceAtLeast(1f)
        if (inkW > maxWidth) {
            val compress = (maxWidth / inkW).coerceAtLeast(0.55f)
            paint.textScaleX = compress
            paint.getTextBounds(text, 0, text.length, bounds)
            val reWidth = bounds.width().toFloat()
            if (reWidth > maxWidth && reWidth > 0f) {
                paint.textSize *= (maxWidth / reWidth)
                paint.getTextBounds(text, 0, text.length, bounds)
            }
        } else if (maxWidth / inkW > 1.05f && text.length <= 2) {
            paint.textScaleX = (maxWidth / inkW).coerceAtMost(maxScaleX)
            paint.getTextBounds(text, 0, text.length, bounds)
        }
    }

    fun release() {
        cachedIcon = null
        lastKey = null
        if (!bitmap.isRecycled) {
            bitmap.recycle()
        }
    }
}
