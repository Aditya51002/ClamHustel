package com.example.clamhustel.core.util

import java.time.Instant
import javax.inject.Inject

interface Clock {
    fun now(): Instant
}

class RealClock @Inject constructor() : Clock {
    override fun now(): Instant = Instant.now()
}
