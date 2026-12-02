package com.commutecheck.app.domain

/**
 * Android 12+ throws ForegroundServiceStartNotAllowedException when a cached
 * app starts a foreground service from a broadcast. The class is detected by
 * name so unit tests do not need the platform type.
 */
fun isBlockedForegroundStart(error: Throwable): Boolean {
    return generateSequence(error) { it.cause }.any { throwable ->
        throwable.javaClass.name.endsWith("ForegroundServiceStartNotAllowedException")
    }
}
