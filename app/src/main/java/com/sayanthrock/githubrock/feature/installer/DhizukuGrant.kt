package com.sayanthrock.githubrock.feature.installer

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

/**
 * Dhizuku Device Owner grant, checked separately from Shizuku.
 *
 * Shizuku-Next can act as the Device Owner and share that access through
 * the Dhizuku API, but apps are granted Dhizuku access separately from
 * Shizuku access. A ready/authorized Shizuku binder therefore never proves
 * a Dhizuku grant, and this check never reads Shizuku state.
 *
 * A grant is only reported when both are true on this device:
 *  1. a Dhizuku provider package is the active Device Owner, and
 *  2. GitHub Rock holds the Dhizuku API permission.
 * Anything else is honestly "not granted" or "not available" — never a
 * fake Connected/Allowed state.
 */
enum class DhizukuGrantStatus { GRANTED, NOT_GRANTED, NOT_AVAILABLE }

data class DhizukuGrant(
    val status: DhizukuGrantStatus,
    /** Provider package that is Device Owner, when one is. */
    val deviceOwnerPackage: String? = null,
    val apiPermissionGranted: Boolean = false,
    /**
     * Whether any installed app actually defines
     * [DhizukuGrantCheck.DHIZUKU_PERMISSION] on this phone. The standalone
     * Dhizuku app defines it; Shizuku/Shizuku-Next alone may not. Requesting
     * an undefined permission is denied immediately by Android, so the
     * "Allow Dhizuku" button must only appear when this is true.
     */
    val apiPermissionDefined: Boolean = false,
    val detail: String = ""
) {
    val granted: Boolean get() = status == DhizukuGrantStatus.GRANTED
}

object DhizukuGrantCheck {
    /** Standalone Dhizuku app. */
    const val DHIZUKU_PACKAGE = "com.rosan.dhizuku"

    /** Shizuku / Shizuku-Next keep this package; its Dhizuku mode makes
     *  this package the Device Owner instead of the standalone app. */
    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"

    const val DHIZUKU_PERMISSION = "com.rosan.dhizuku.permission.API"

    val PROVIDER_PACKAGES = listOf(DHIZUKU_PACKAGE, SHIZUKU_PACKAGE)

    /**
     * Pure decision (unit-tested). Note there is deliberately no Shizuku
     * authorization input: Shizuku access can never satisfy this check.
     */
    /**
     * Pure decision for the "Allow Dhizuku" button (unit-tested): only offer
     * a runtime request when some installed app defines the permission and
     * GitHub Rock does not already hold it. An undefined permission would be
     * denied immediately with no dialog, which looked like a dead button.
     */
    fun canRequestApiPermission(
        apiPermissionDefined: Boolean,
        apiPermissionGranted: Boolean
    ): Boolean = apiPermissionDefined && !apiPermissionGranted

    fun canRequestApiPermission(grant: DhizukuGrant): Boolean =
        canRequestApiPermission(grant.apiPermissionDefined, grant.apiPermissionGranted)

    fun evaluate(
        installedProviders: Set<String>,
        deviceOwnerProviders: Set<String>,
        apiPermissionGranted: Boolean,
        apiPermissionDefined: Boolean
    ): DhizukuGrant {
        val owner = PROVIDER_PACKAGES.firstOrNull { it in deviceOwnerProviders }
        val undefinedNote = if (!apiPermissionDefined && !apiPermissionGranted) {
            " The Dhizuku API permission is not defined by any app on this " +
                "phone (Shizuku/Shizuku-Next alone does not define it), so " +
                "there is no Allow button to tap: Android would deny the " +
                "request immediately. Install/activate the Dhizuku provider " +
                "that defines it, then approve GitHub Rock there."
        } else {
            ""
        }
        return when {
            installedProviders.isEmpty() && owner == null -> DhizukuGrant(
                status = DhizukuGrantStatus.NOT_AVAILABLE,
                apiPermissionGranted = apiPermissionGranted,
                apiPermissionDefined = apiPermissionDefined,
                detail = "No Dhizuku provider (Dhizuku or Shizuku-Next) was found " +
                    "on this phone, so there is no Dhizuku grant to test." +
                    undefinedNote
            )
            owner != null && apiPermissionGranted -> DhizukuGrant(
                status = DhizukuGrantStatus.GRANTED,
                deviceOwnerPackage = owner,
                apiPermissionGranted = true,
                apiPermissionDefined = apiPermissionDefined,
                detail = "Dhizuku grant verified separately from Shizuku: " +
                    "$owner is the Device Owner and GitHub Rock holds the " +
                    "Dhizuku API permission."
            )
            owner == null -> DhizukuGrant(
                status = DhizukuGrantStatus.NOT_GRANTED,
                apiPermissionGranted = apiPermissionGranted,
                apiPermissionDefined = apiPermissionDefined,
                detail = "Not granted: no Dhizuku provider is active as Device " +
                    "Owner on this phone. Shizuku being authorized does not " +
                    "count as a Dhizuku grant." + undefinedNote
            )
            else -> DhizukuGrant(
                status = DhizukuGrantStatus.NOT_GRANTED,
                deviceOwnerPackage = owner,
                apiPermissionGranted = false,
                apiPermissionDefined = apiPermissionDefined,
                detail = "Not granted: $owner is the Device Owner, but GitHub " +
                    "Rock does not hold the Dhizuku API permission yet. " +
                    "Approve GitHub Rock in the Dhizuku provider; Shizuku " +
                    "authorization alone is not enough." + undefinedNote
            )
        }
    }

    /** Real on-device probe; reads only Dhizuku/Device Owner state. */
    fun probe(context: Context): DhizukuGrant {
        val installed = PROVIDER_PACKAGES.filter { pkg ->
            runCatching {
                context.packageManager.getPackageInfo(pkg, 0)
            }.isSuccess
        }.toSet()
        val policy = context.getSystemService(Context.DEVICE_POLICY_SERVICE)
            as? DevicePolicyManager
        val owners = PROVIDER_PACKAGES.filter { pkg ->
            runCatching { policy?.isDeviceOwnerApp(pkg) == true }
                .getOrDefault(false)
        }.toSet()
        val permission = ContextCompat.checkSelfPermission(
            context, DHIZUKU_PERMISSION
        ) == PackageManager.PERMISSION_GRANTED
        // Defined by an installed app (the standalone Dhizuku app), or not
        // defined at all (e.g. only Shizuku/Shizuku-Next present): requesting
        // an undefined permission is an instant silent denial.
        val permissionDefined = runCatching {
            context.packageManager.getPermissionInfo(DHIZUKU_PERMISSION, 0)
        }.isSuccess
        return evaluate(installed, owners, permission, permissionDefined)
    }
}
