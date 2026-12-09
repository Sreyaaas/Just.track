package com.justtrack.app.data.local

import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/** Milliseconds since 1970, on any platform. */
@OptIn(ExperimentalTime::class)
fun nowMillis(): Long = Clock.System.now().toEpochMilliseconds()
