package com.sayanthrock.githubrock.core.util

import java.util.Locale

/**
 * Android 17 (API level 37) compatibility helpers.
 *
 * The app still compiles/targets API 36 because the current toolchain
 * (AGP 8.13 / Gradle 8.13 / CI SDK platform 36) cannot build against API 37:
 * AGP 9.1.1+ with Gradle 9.3.1+ is required for compileSdk 37. These helpers
 * use literal values instead of API 37 symbols so the same code runs on older
 * Android versions and is ready when the target SDK is raised.
 */
object Android17Support {
    const val API_LEVEL = 37
    const val LOCAL_NETWORK_PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"

    /** True when [host] names a device on the local network. */
    fun isLocalNetworkHost(host: String): Boolean {
        val normalized = host.trim().trim('[', ']').lowercase(Locale.ROOT)
        if (normalized.isBlank()) return false
        if (normalized == "localhost" || normalized.endsWith(".local")) return true
        if (normalized == "::1" || normalized.startsWith("fe80:")) return true
        val parts = normalized.split('.')
        if (parts.size != 4) return false
        val octets = parts.map { it.toIntOrNull() ?: return false }
        if (octets.any { it !in 0..255 }) return false
        return when {
            octets[0] == 10 -> true
            octets[0] == 127 -> true
            octets[0] == 169 && octets[1] == 254 -> true
            octets[0] == 172 && octets[1] in 16..31 -> true
            octets[0] == 192 && octets[1] == 168 -> true
            else -> false
        }
    }

    /**
     * Android 17 blocks local-network access for apps targeting API 37 unless
     * [LOCAL_NETWORK_PERMISSION] is granted. Older devices/targets do not
     * need the approval.
     */
    fun requiresLocalNetworkPermission(deviceSdk: Int, targetSdk: Int, host: String): Boolean =
        deviceSdk >= API_LEVEL && targetSdk >= API_LEVEL && isLocalNetworkHost(host)
}
