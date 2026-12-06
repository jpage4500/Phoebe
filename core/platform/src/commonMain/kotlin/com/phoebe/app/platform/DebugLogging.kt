package com.phoebe.app.platform

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The Settings > About "Debug logging" switch. Release builds keep [PhoebeLog] output off the
 * device log; this turns it on so a release build can be diagnosed with `adb logcat`. On Android
 * the same lines are also kept in a small rotating file on the device (see DebugLogFile), so an
 * issue can be read back later. Nothing is sent anywhere. Debug builds always log.
 */
object DebugLogging {
    private const val StorageFile = "debug_logging"

    private val mutableEnabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = mutableEnabled

    private val storage by lazy { PlatformStorage() }

    /** Load the saved switch. Call once at startup, as early as storage can be read. */
    suspend fun restore() {
        val saved = runCatching { storage.readText(StorageFile) }.getOrNull()?.trim() == "true"
        mutableEnabled.value = saved
        if (saved) logEnabled()
    }

    suspend fun setEnabled(enabled: Boolean) {
        mutableEnabled.value = enabled
        if (enabled) logEnabled()
        runCatching { storage.writeText(StorageFile, enabled.toString()) }
    }

    private fun logEnabled() {
        platformLog(
            "Phoebe",
            "debug logging on: version=${PhoebeBuildInfo.versionName} code=${PhoebeBuildInfo.versionCode}",
        )
    }
}
