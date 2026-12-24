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

    private val boldTypeface: Typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.LEFT
        typeface = boldTypeface
        style = Paint.Style.FILL
    }

    private val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.LEFT
        typeface = boldTypeface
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

        // Reserve light top/bottom safe padding so OEM status bars and the notification badge never clip.
        val progressAbove80 = ((clamped - 80).coerceAtLeast(0)) / 120f
        val below80Ratio = ((clamped - 40).coerceAtLeast(0)) / 40f

        val targetTotalHeight = if (clamped <= 80) {
            sizePx * (0.60f + below80Ratio * 0.18f) // 40% -> 0.60, 80% -> 0.78
        } else {
            sizePx * (0.78f + progressAbove80 * 0.15f) // 80% -> 0.78, 200% -> 0.93
        }

        val gapShare = 0.07f
        val unitShare = if (clamped <= 80) 0.38f else (0.38f + progressAbove80 * 0.03f)
        val valueShare = (1f - unitShare - gapShare).coerceAtLeast(0.45f)
        val gap = (targetTotalHeight * gapShare).coerceAtLeast(sizePx * 0.045f)

        val targetValueHeight = targetTotalHeight * valueShare
        val targetUnitHeight = targetTotalHeight * unitShare
        val maxInkWidth = sizePx * (0.88f + if (clamped > 80) progressAbove80 * 0.06f else 0f)

        valuePaint.style = Paint.Style.FILL
        valuePaint.strokeWidth = 0f
        unitPaint.style = Paint.Style.FILL
        unitPaint.strokeWidth = 0f

        fitByInkBounds(valuePaint, valueText, targetValueHeight, maxInkWidth, valueBounds, maxScaleX = 1.15f)
        fitByInkBounds(unitPaint, unitText, targetUnitHeight, maxInkWidth, unitBounds, maxScaleX = 1.05f)

        val actualValueH = valueBounds.height().toFloat().coerceAtLeast(1f)
        val actualUnitH = unitBounds.height().toFloat().coerceAtLeast(1f)
        val usedTotalH = actualValueH + gap + actualUnitH

        val cx = sizePx / 2f
        val safeMargin = sizePx * 0.035f
        val topY = ((sizePx - usedTotalH) / 2f).coerceIn(safeMargin, (sizePx - usedTotalH - safeMargin).coerceAtLeast(safeMargin))
        val valueX = cx - valueBounds.exactCenterX()
        val unitX = cx - unitBounds.exactCenterX()
        val valueBaseline = topY - valueBounds.top
        val unitBaseline = topY + actualValueH + gap - unitBounds.top

        canvas.drawText(valueText, valueX, valueBaseline, valuePaint)
        canvas.drawText(unitText, unitX, unitBaseline, unitPaint)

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
        val desiredSize = (100f * (targetHeight / refHeight)).coerceIn(12f, sizePx * 1.25f)
        paint.textSize = desiredSize
        paint.getTextBounds(text, 0, text.length, bounds)

        val inkW = bounds.width().toFloat().coerceAtLeast(1f)
        if (inkW > maxWidth) {
            val compress = (maxWidth / inkW).coerceAtLeast(0.60f)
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
