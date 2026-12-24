package com.example.domain.usecase

import com.example.domain.model.DataDisplayUnit
import com.example.domain.model.SpeedUnit
import java.util.Locale

/**
 * Formats byte volumes, live speeds (Bytes/s or Bits/s) with optional fixed unit (KB/MB/GB),
 * and ultra-compact status-bar icon labels.
 */
class FormatSpeedUseCase {

    fun formatSpeed(
        bytesPerSec: Long,
        unit: SpeedUnit,
        displayUnit: DataDisplayUnit = DataDisplayUnit.AUTO
    ): String {
        val (number, label) = formatSpeedParts(bytesPerSec, unit, displayUnit)
        return "$number $label"
    }

    fun formatSpeedParts(
        bytesPerSec: Long,
        unit: SpeedUnit,
        displayUnit: DataDisplayUnit = DataDisplayUnit.AUTO
    ): Pair<String, String> {
        val safe = bytesPerSec.coerceAtLeast(0L)
        if (displayUnit == DataDisplayUnit.AUTO) {
            return when (unit) {
                SpeedUnit.BYTES_PER_SEC -> formatScaledParts(safe.toDouble(), BYTE_RATE_UNITS)
                SpeedUnit.BITS_PER_SEC -> formatScaledParts(safe.toDouble() * 8.0, BIT_RATE_UNITS)
            }
        }
        val (value, label) = if (unit == SpeedUnit.BITS_PER_SEC) {
            val bits = safe.toDouble() * 8.0
            when (displayUnit) {
                DataDisplayUnit.KB -> (bits / 1_000.0) to "Kbps"
                DataDisplayUnit.MB -> (bits / 1_000_000.0) to "Mbps"
                DataDisplayUnit.GB -> (bits / 1_000_000_000.0) to "Gbps"
                DataDisplayUnit.AUTO -> bits to "bps"
            }
        } else {
            val bytes = safe.toDouble()
            when (displayUnit) {
                DataDisplayUnit.KB -> (bytes / 1024.0) to "KB/s"
                DataDisplayUnit.MB -> (bytes / (1024.0 * 1024.0)) to "MB/s"
                DataDisplayUnit.GB -> (bytes / (1024.0 * 1024.0 * 1024.0)) to "GB/s"
                DataDisplayUnit.AUTO -> bytes to "B/s"
            }
        }
        return formatFixedNumber(value) to label
    }

    fun formatBytes(
        bytes: Long,
        displayUnit: DataDisplayUnit = DataDisplayUnit.AUTO
    ): String {
        val (number, label) = formatBytesParts(bytes, displayUnit)
        return "$number $label"
    }

    fun formatBytesParts(
        bytes: Long,
        displayUnit: DataDisplayUnit = DataDisplayUnit.AUTO
    ): Pair<String, String> {
        val safe = bytes.coerceAtLeast(0L).toDouble()
        return when (displayUnit) {
            DataDisplayUnit.AUTO -> formatScaledParts(safe, BYTE_SIZE_UNITS)
            DataDisplayUnit.KB -> formatFixedNumber(safe / 1024.0) to "KB"
            DataDisplayUnit.MB -> formatFixedNumber(safe / (1024.0 * 1024.0)) to "MB"
            DataDisplayUnit.GB -> formatFixedNumber(safe / (1024.0 * 1024.0 * 1024.0)) to "GB"
        }
    }

    fun formatBytesCompact(
        bytes: Long,
        displayUnit: DataDisplayUnit = DataDisplayUnit.AUTO
    ): String {
        if (displayUnit != DataDisplayUnit.AUTO) {
            return formatBytes(bytes, displayUnit)
        }
        val safe = bytes.coerceAtLeast(0L).toDouble()
        return when {
            safe < 1024.0 -> "${safe.toLong()}B"
            safe < 1000.0 * 1024.0 -> "${(safe / 1024.0).toInt()}K"
            safe < 1000.0 * 1024.0 * 1024.0 -> formatOneDecOrInt(safe / (1024.0 * 1024.0), "M")
            else -> formatOneDecOrInt(safe / (1024.0 * 1024.0 * 1024.0), "G")
        }
    }

    /**
     * Returns a pair of (valueText, unitText) for the monochrome notification status-bar Canvas icon.
     * Adapts immediately to [unit] (Bytes/s vs Bits/s) and optional fixed [displayUnit] (KB/MB/GB).
     */
    fun formatIconParts(
        bytesPerSec: Long,
        unit: SpeedUnit,
        displayUnit: DataDisplayUnit = DataDisplayUnit.AUTO
    ): Pair<String, String> {
        val safe = bytesPerSec.coerceAtLeast(0L).toDouble()
        if (displayUnit != DataDisplayUnit.AUTO) {
            return if (unit == SpeedUnit.BITS_PER_SEC) {
                val bits = safe * 8.0
                when (displayUnit) {
                    DataDisplayUnit.KB -> formatIconValue(bits / 1_000.0) to "Kbps"
                    DataDisplayUnit.MB -> formatIconValue(bits / 1_000_000.0) to "Mbps"
                    DataDisplayUnit.GB -> formatIconValue(bits / 1_000_000_000.0) to "Gbps"
                    DataDisplayUnit.AUTO -> formatIconValue(bits) to "bps"
                }
            } else {
                when (displayUnit) {
                    DataDisplayUnit.KB -> formatIconValue(safe / 1024.0) to "KB/s"
                    DataDisplayUnit.MB -> formatIconValue(safe / (1024.0 * 1024.0)) to "MB/s"
                    DataDisplayUnit.GB -> formatIconValue(safe / (1024.0 * 1024.0 * 1024.0)) to "GB/s"
                    DataDisplayUnit.AUTO -> formatIconValue(safe) to "B/s"
                }
            }
        }
        return if (unit == SpeedUnit.BITS_PER_SEC) {
            val bits = safe * 8.0
            when {
                bits < 1000.0 -> "${bits.toInt()}" to "b/s"
                bits < 1_000_000.0 -> "${(bits / 1000.0).toInt()}" to "Kb/s"
                bits < 1_000_000_000.0 -> String.format(Locale.US, "%.1f", bits / 1_000_000.0) to "Mb/s"
                else -> String.format(Locale.US, "%.1f", bits / 1_000_000_000.0) to "Gb/s"
            }
        } else {
            when {
                safe < 1024.0 -> "${safe.toInt()}" to "B/s"
                safe < 1000.0 * 1024.0 -> "${(safe / 1024.0).toInt()}" to "KB/s"
                safe < 1000.0 * 1024.0 * 1024.0 -> String.format(Locale.US, "%.1f", safe / (1024.0 * 1024.0)) to "MB/s"
                else -> String.format(Locale.US, "%.1f", safe / (1024.0 * 1024.0 * 1024.0)) to "GB/s"
            }
        }
    }

    private fun formatIconValue(value: Double): String = when {
        value <= 0.0 -> "0"
        value >= 100.0 -> String.format(Locale.US, "%.0f", value)
        value >= 10.0 -> String.format(Locale.US, "%.1f", value)
        value >= 0.1 -> String.format(Locale.US, "%.1f", value)
        else -> String.format(Locale.US, "%.2f", value)
    }

    private fun formatScaledParts(value: Double, units: Array<String>): Pair<String, String> {
        val base = if (units === BIT_RATE_UNITS) 1000.0 else 1024.0
        var v = value
        var idx = 0
        while (idx < units.lastIndex && (v >= base || (idx >= 1 && v >= 1000.0))) {
            v /= base
            idx++
        }
        val num = when {
            idx == 0 -> "${v.toLong()}"
            v >= 100.0 -> String.format(Locale.US, "%.0f", v)
            v >= 10.0 -> String.format(Locale.US, "%.1f", v)
            else -> String.format(Locale.US, "%.2f", v)
        }
        return num to units[idx]
    }

    private fun formatFixedNumber(value: Double): String = when {
        value <= 0.0 -> "0"
        value >= 100.0 -> String.format(Locale.US, "%.0f", value)
        value >= 10.0 -> String.format(Locale.US, "%.1f", value)
        value >= 0.01 -> String.format(Locale.US, "%.2f", value)
        else -> String.format(Locale.US, "%.3f", value)
    }

    private fun formatOneDecOrInt(value: Double, suffix: String): String =
        if (value >= 10.0) "${value.toInt()}$suffix"
        else String.format(Locale.US, "%.1f%s", value, suffix)

    companion object {
        private val BYTE_RATE_UNITS = arrayOf("B/s", "KB/s", "MB/s", "GB/s")
        private val BIT_RATE_UNITS = arrayOf("bps", "Kbps", "Mbps", "Gbps")
        private val BYTE_SIZE_UNITS = arrayOf("B", "KB", "MB", "GB", "TB")
    }
}
