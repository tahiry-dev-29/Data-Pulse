package com.example.core.util

import android.os.SystemClock
import com.example.domain.repository.Clock

class SystemClockImpl : Clock {
    override fun currentTimeMillis(): Long = System.currentTimeMillis()
    override fun elapsedRealtimeMillis(): Long = SystemClock.elapsedRealtime()
}
