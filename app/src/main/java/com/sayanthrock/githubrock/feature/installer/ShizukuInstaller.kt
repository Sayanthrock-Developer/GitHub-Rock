package com.sayanthrock.githubrock.feature.installer

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import java.io.FileInputStream
import rikka.shizuku.Shizuku
import rikka.sui.Sui

/**
 * Shizuku / Sui privileged installer, coded against
 *   dev.rikka.shizuku:api:13.1.5  +  dev.rikka.shizuku:provider:13.1.5
 * (see NOTES.md for the exact Gradle + manifest additions required).
 *
 * Sui is a Magisk/Zygisk module implementing the same Shizuku API; one code
 * path serves both. Sui.init() is attempted first; if it returns false the
 * normal Shizuku provider flow applies. Root is never requested by us:
 * the server identity (shell uid 2000 or root uid 0) is whatever the user
 * already started Shizuku/Sui with, and authorization is Shizuku's own
 * consent dialog. No security check is bypassed: Android still enforces
 * signature/downgrade rules for the session.
 *
 * Install path: IPackageInstaller obtained via ShizukuBinderWrapper around
 * the "package" system service, accessed reflectively because
 * android.content.pm.IPackageInstaller is a hidden API. Any reflection /
 * binder failure falls back to the standard installer (never a fake success).
 * UNVERIFIED on-device in this environment (see NOTES.md).
 */
class ShizukuInstaller(private val context: Context) {

    @Volatile private var suiChecked = false
    @Volatile private var suiPresent = false

    private fun ensureSuiInit() {
        if (suiChecked) return
        suiChecked = true
        suiPresent = runCatching { Sui.init(context.packageName) }.getOrDefault(false)
    }

    fun status(preferred: InstallerMode): InstallerStatus {
        ensureSuiInit()
        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!binderAlive) {
            val appInstalled = isPackageInstalled(SHIZUKU_PACKAGE)
            return InstallerStatus(preferred,
                if (appInstalled || suiPresent)
                    PrivilegedAvailability.INSTALLED_NOT_RUNNING
                else PrivilegedAvailability.NOT_INSTALLED,
                detail = if (suiPresent) "Sui detected but binder not alive"
                    else if (appInstalled) "Shizuku app installed, server not running"
                    else "Neither Shizuku nor Sui detected")
        }
        val authorized = runCatching {
            !Shizuku.isPreV11() &&
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        // Sui and Shizuku share the API/binder; if the user picked Sui but
        // Sui.init() found no Sui, a live binder is plain Shizuku — say so
        // instead of claiming Sui is authorized.
        if (preferred == InstallerMode.SUI && !suiPresent) {
            return InstallerStatus(preferred, PrivilegedAvailability.NOT_INSTALLED,
                detail = "Sui not detected. Shizuku appears to be running; select Shizuku to use it.")
        }
        val uid = runCatching { Shizuku.getUid() }.getOrNull()
        return InstallerStatus(preferred,
            if (authorized) PrivilegedAvailability.READY
            else PrivilegedAvailability.RUNNING_NOT_AUTHORIZED,
            serverUid = uid,
            detail = when (uid) { 0 -> "Server running as root (user-started)"
                2000 -> "Server running as shell/adb"; else -> "Server uid: $uid" })
    }

    /** Explicit authorization only — call from a user tap, never automatically. */
    fun requestAuthorization(onResult: (Boolean) -> Unit) {
        ensureSuiInit()
        if (!runCatching { Shizuku.pingBinder() }.getOrDefault(false)) {
            onResult(false); return
        }
        if (runCatching { Shizuku.checkSelfPermission() ==
                PackageManager.PERMISSION_GRANTED }.getOrDefault(false)) {
            onResult(true); return
        }
        val listener = object : Shizuku.OnRequestPermissionResultListener {
            override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
                if (requestCode != REQUEST_CODE) return
                Shizuku.removeRequestPermissionResultListener(this)
                onResult(grantResult == PackageManager.PERMISSION_GRANTED)
            }
        }
        Shizuku.addRequestPermissionResultListener(listener)
        runCatching { Shizuku.requestPermission(REQUEST_CODE) }
            .onFailure { Shizuku.removeRequestPermissionResultListener(listener); onResult(false) }
    }

    fun addBinderListeners(onReceived: () -> Unit, onDead: () -> Unit) {
        ensureSuiInit()
        runCatching {
            Shizuku.addBinderReceivedListener { onReceived() }
            Shizuku.addBinderDeadListener { onDead() }
        }
    }

    fun install(request: InstallRequest, preferred: InstallerMode): InstallOutcome {
        if (!request.expectedPackage.isNullOrBlank()) {
            val archivePackage = runCatching {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageArchiveInfo(request.apkFile.absolutePath, 0)?.packageName
            }.getOrNull()
            if (archivePackage != null && archivePackage != request.expectedPackage) {
                return InstallOutcome.Failed(
                    "This APK is $archivePackage, not the expected ${request.expectedPackage}."
                )
            }
        }
        if (!request.userConfirmed)
            return InstallOutcome.Failed("Install cancelled: no user confirmation.")
        val status = status(preferred)
        if (status.availability == PrivilegedAvailability.RUNNING_NOT_AUTHORIZED)
            return InstallOutcome.NeedsAuthorization(preferred,
                "Authorize GitHub Rock in ${preferred.name} first.")
        if (status.availability != PrivilegedAvailability.READY)
            return InstallOutcome.FellBackToStandard(
                InstallerSelection.explain(preferred, status))
        return runCatching { privilegedSessionInstall(request, preferred) }
            .getOrElse { e -> InstallOutcome.FellBackToStandard(
                "${preferred.name} install failed (${e.message ?: e.javaClass.simpleName}); " +
                "using the standard installer.") }
    }

    /**
     * Reflective IPackageInstaller session through the Shizuku binder.
     * Mirrors the approach used by open-source Shizuku installers:
     * SystemServiceHelper.getSystemService("package") -> IPackageManager.Stub
     * -> getPackageInstaller() -> IPackageInstaller.Stub with binder wrapped.
     */
    private fun privilegedSessionInstall(request: InstallRequest,
                                         preferred: InstallerMode): InstallOutcome {
        val systemServiceHelper = Class.forName("rikka.shizuku.SystemServiceHelper")
        val binderWrapper = Class.forName("rikka.shizuku.ShizukuBinderWrapper")
        val packageBinder = systemServiceHelper
            .getMethod("getSystemService", String::class.java).invoke(null, "package")
            as android.os.IBinder
        val wrapped = binderWrapper.getConstructor(android.os.IBinder::class.java)
            .newInstance(packageBinder) as android.os.IBinder

        val ipmStub = Class.forName("android.content.pm.IPackageManager\$Stub")
        val packageManager = ipmStub.getMethod("asInterface", android.os.IBinder::class.java)
            .invoke(null, wrapped)
        // getPackageInstaller() returns an IPackageInstaller proxy, not an
        // IBinder; take its binder via IInterface.asBinder() before wrapping.
        val installerProxy = packageManager.javaClass
            .getMethod("getPackageInstaller").invoke(packageManager)
        val installerBinder = installerProxy.javaClass.getMethod("asBinder")
            .invoke(installerProxy) as android.os.IBinder
        val wrappedInstaller = binderWrapper.getConstructor(android.os.IBinder::class.java)
            .newInstance(installerBinder) as android.os.IBinder
        val ipiStub = Class.forName("android.content.pm.IPackageInstaller\$Stub")
        val packageInstaller = ipiStub.getMethod("asInterface", android.os.IBinder::class.java)
            .invoke(null, wrappedInstaller)

        val paramsClass = Class.forName("android.content.pm.PackageInstaller\$SessionParams")
        val params = paramsClass.getConstructor(Int::class.javaPrimitiveType)
            .newInstance(1 /* MODE_FULL_INSTALL */)
        // setInstallerPackageName(String) exists on SessionParams (hidden-ish, API 26+ field via method on some versions)
        runCatching {
            paramsClass.getMethod("setInstallerPackageName", String::class.java)
                .invoke(params, context.packageName)
        }
        if (Build.VERSION.SDK_INT >= 31) runCatching {
            // PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED = 2 (0 is UNSPECIFIED).
            paramsClass.getMethod("setRequireUserAction", Int::class.javaPrimitiveType)
                .invoke(params, 2)
        }

        val createSession = packageInstaller.javaClass.methods.first {
            it.name == "createSession" && it.parameterTypes.size >= 2 }
        // IPackageInstaller.createSession grew parameters across Android
        // versions: (params, pkg), (params, pkg, userId), and on newer
        // Android (params, pkg, attributionTag, userId). Invoking the
        // 4-parameter method with 2 arguments always failed on Android
        // 15, silently falling back to the standard installer.
        val sessionId = when (createSession.parameterTypes.size) {
            4 -> createSession.invoke(packageInstaller, params, context.packageName, null, 0)
            3 -> createSession.invoke(packageInstaller, params, context.packageName, 0)
            else -> createSession.invoke(packageInstaller, params, context.packageName)
        } as Int

        try {
        val openSession = packageInstaller.javaClass.methods.first {
            it.name == "openSession" && it.parameterTypes.size == 1 }
        // openSession() likewise returns an IPackageInstallerSession proxy.
        val sessionProxy = openSession.invoke(packageInstaller, sessionId)
        val sessionBinder = sessionProxy.javaClass.getMethod("asBinder")
            .invoke(sessionProxy) as android.os.IBinder
        val wrappedSession = binderWrapper.getConstructor(android.os.IBinder::class.java)
            .newInstance(sessionBinder) as android.os.IBinder
        val sessionStub = Class.forName("android.content.pm.IPackageInstallerSession\$Stub")
        val session = sessionStub.getMethod("asInterface", android.os.IBinder::class.java)
            .invoke(null, wrappedSession)

        val write = session.javaClass.methods.first { it.name == "openWrite" }
        val out = when (write.parameterTypes.size) {
            3 -> write.invoke(session, "base.apk", 0L, request.apkFile.length())
            else -> write.invoke(session, "base.apk", 0L, request.apkFile.length(), null)
        } as android.os.ParcelFileDescriptor
        android.os.ParcelFileDescriptor.AutoCloseOutputStream(out).use { stream ->
            FileInputStream(request.apkFile).use { it.copyTo(stream) }
            stream.flush()
            // fsync while the descriptor is still open (use{} closes it after).
            runCatching { session.javaClass.getMethod("fsync", android.os.ParcelFileDescriptor::class.java)
                .invoke(session, out) }
        }

        // Commit with our status receiver; system may still prompt the user.
        val intent = Intent(context, InstallStatusReceiver::class.java)
            .setAction(StandardPackageInstaller.ACTION_INSTALL_STATUS)
        val flags = android.app.PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= 31) android.app.PendingIntent.FLAG_MUTABLE else 0
        val pending = android.app.PendingIntent.getBroadcast(context, sessionId, intent, flags)
        val commit = session.javaClass.methods.first { it.name == "commit" }
        when (commit.parameterTypes.size) {
            1 -> commit.invoke(session, pending.intentSender)
            else -> commit.invoke(session, pending.intentSender, false)
        }
        return InstallOutcome.Started(preferred, sessionId)
        } catch (error: Exception) {
            // Abandon the staged session so repeated failures do not leak
            // sessions/APKs until Android refuses new installs.
            runCatching {
                packageInstaller.javaClass.methods
                    .first { it.name == "abandonSession" && it.parameterTypes.size == 1 }
                    .invoke(packageInstaller, sessionId)
            }
            throw error
        }
    }

    private fun isPackageInstalled(pkg: String): Boolean = runCatching {
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT >= 33)
            context.packageManager.getPackageInfo(pkg,
                PackageManager.PackageInfoFlags.of(0))
        else context.packageManager.getPackageInfo(pkg, 0)
        true
    }.getOrDefault(false)

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        private const val REQUEST_CODE = 0x5A17
    }
}
