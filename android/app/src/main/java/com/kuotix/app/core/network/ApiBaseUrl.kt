package com.kuotix.app.core.network

import android.os.Build
import com.kuotix.app.BuildConfig

fun resolveApiBaseUrl(): String {
    // For local testing, prefer the physical/local-reverse URL on real devices.
    // Emulator keeps 10.0.2.2.
    val isEmulator = Build.FINGERPRINT.contains("generic", ignoreCase = true) ||
        Build.FINGERPRINT.contains("emulator", ignoreCase = true) ||
        Build.MODEL.contains("Emulator", ignoreCase = true) ||
        Build.MODEL.contains("Android SDK built for", ignoreCase = true) ||
        Build.MANUFACTURER.contains("Genymotion", ignoreCase = true) ||
        (Build.BRAND.startsWith("generic") && Build.DEVICE.startsWith("generic")) ||
        Build.PRODUCT.contains("sdk", ignoreCase = true) ||
        Build.HARDWARE.contains("ranchu", ignoreCase = true) ||
        Build.HARDWARE.contains("goldfish", ignoreCase = true)

    return if (isEmulator) BuildConfig.API_BASE_URL else BuildConfig.API_BASE_URL_PHYSICAL
}