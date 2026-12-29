package com.sayanthrock.githubrock.core.util

import com.sayanthrock.githubrock.core.model.ReleaseAsset

enum class ReleasePlatform(val label: String) {
    Android("Android"),
    MacOS("macOS"),
    Windows("Windows"),
    Linux("Linux"),
    IOS("iOS"),
    Other("Other")
}

data class ReleaseAssetInfo(
    val platform: ReleasePlatform,
    val format: String,
    val architecture: String,
    val isInstallablePackage: Boolean,
    val isSupportFile: Boolean
)

object ReleaseAssetClassifier {
    private val supportSuffixes = listOf(
        ".sha256sums",
        ".sha512sums",
        ".sha256sum",
        ".sha512sum",
        ".sha256.txt",
        ".sha512.txt",
        ".sha256",
        ".sha512",
        ".checksum",
        ".checksums",
        ".blockmap",
        ".minisig",
        ".sig",
        ".asc"
    )

    fun classify(name: String): ReleaseAssetInfo {
        val normalized = name.trim().lowercase()
        val supportSuffix = supportSuffixes.firstOrNull(normalized::endsWith)
        val packageName = supportSuffix?.let { normalized.removeSuffix(it) } ?: normalized
        // Root-module zips (Magisk/Zygisk/KernelSU) are Android files, but
        // they are flashed from the root manager app — never installable
        // APKs. Name tokens are the only signal available before download,
        // so a module zip without one stays a plain ZIP.
        val platform = if (rootModuleFormat(packageName) != null) {
            ReleasePlatform.Android
        } else explicitPlatform(packageName) ?: when {
            isAndroidFile(packageName) -> ReleasePlatform.Android
            isMacOSFile(packageName) -> ReleasePlatform.MacOS
            isWindowsFile(packageName) -> ReleasePlatform.Windows
            isLinuxFile(packageName) -> ReleasePlatform.Linux
            isIOSFile(packageName) -> ReleasePlatform.IOS
            else -> ReleasePlatform.Other
        }
        val format = assetFormat(normalized, platform)
        return ReleaseAssetInfo(
            platform = platform,
            format = format,
            architecture = assetArchitecture(normalized),
            isInstallablePackage = isInstallablePackage(packageName, platform, format),
            isSupportFile = supportSuffix != null
        )
    }

    fun assetsForPlatform(
        assets: List<ReleaseAsset>,
        platform: ReleasePlatform
    ): List<ReleaseAsset> = assets.filter { classify(it.name).platform == platform }

    fun preferredPlatform(assets: List<ReleaseAsset>): ReleasePlatform =
        ReleasePlatform.entries.firstOrNull { platform ->
            assets.any { classify(it.name).platform == platform }
        } ?: ReleasePlatform.Android

    fun preferredAsset(
        assets: List<ReleaseAsset>,
        platform: ReleasePlatform,
        supportedAbis: List<String> = emptyList()
    ): ReleaseAsset? = assetsForPlatform(assets, platform)
        .minByOrNull { assetPreferenceScore(it.name, platform, supportedAbis) }

    private fun explicitPlatform(name: String): ReleasePlatform? = when {
        listOf("android").any { hasToken(name, it) } -> ReleasePlatform.Android
        listOf("macos", "macosx", "darwin", "osx").any { hasToken(name, it) } ->
            ReleasePlatform.MacOS
        listOf("windows", "win", "win32", "win64").any { hasToken(name, it) } ->
            ReleasePlatform.Windows
        listOf("linux", "ubuntu", "debian", "fedora", "alpine", "archlinux")
            .any { hasToken(name, it) } -> ReleasePlatform.Linux
        listOf("ios", "iphone", "ipad").any { hasToken(name, it) } -> ReleasePlatform.IOS
        else -> null
    }

    private fun isAndroidFile(name: String): Boolean =
        name.endsWith(".apk") ||
            name.endsWith(".aab") ||
            name.endsWith(".apks") ||
            name.endsWith(".apkm") ||
            name.endsWith(".xapk")

    private fun isMacOSFile(name: String): Boolean =
        listOf(".dmg", ".pkg", ".app.zip", ".app.tar.gz", ".app.tar.xz")
            .any(name::endsWith)

    private fun isWindowsFile(name: String): Boolean =
        listOf(".exe", ".msi", ".msix", ".msixbundle", ".appx", ".appxbundle", ".nupkg")
            .any(name::endsWith)

    private fun isLinuxFile(name: String): Boolean =
        listOf(".appimage", ".deb", ".rpm", ".snap", ".flatpak", ".pkg.tar.zst")
            .any(name::endsWith)

    private fun isIOSFile(name: String): Boolean =
        name.endsWith(".ipa") ||
            name.endsWith(".xcarchive") ||
            name.endsWith(".xcarchive.zip")

    private fun isInstallablePackage(
        name: String,
        platform: ReleasePlatform,
        format: String
    ): Boolean {
        if (format in setOf(
                "APK", "IPA", "DMG", "PKG", "MSI", "MSIX", "MSIX bundle", "EXE",
                "APPX", "APPX bundle", "AppImage", "DEB", "RPM", "Flatpak", "Snap",
                "Alpine APK", "Arch package"
            )
        ) {
            return true
        }

        return when (platform) {
            ReleasePlatform.Windows -> format == "ZIP" && hasToken(name, "portable")
            ReleasePlatform.MacOS -> format == "ZIP" && name.endsWith(".app.zip")
            ReleasePlatform.Linux ->
                format in setOf("ZIP", "TAR.GZ", "TAR.XZ", "TAR.ZST") &&
                    hasToken(name, "portable")
            else -> false
        }
    }

    /**
     * Label for a root-module zip named for its root manager, or null when
     * the name carries no such token. Only `.zip` counts: the Magisk app
     * itself ships as `Magisk-vXX.apk` and must stay an installable APK.
     */
    fun rootModuleFormat(name: String): String? {
        val normalized = name.trim().lowercase()
        if (!normalized.endsWith(".zip")) return null
        return when {
            hasToken(normalized, "magisk") -> "Magisk module"
            hasToken(normalized, "zygisk") -> "Zygisk module"
            hasToken(normalized, "kernelsu") -> "KernelSU module"
            else -> null
        }
    }

    private fun hasToken(name: String, token: String): Boolean =
        Regex("(^|[._\\- ])${Regex.escape(token)}([._\\- ]|$)").containsMatchIn(name)

    private fun assetFormat(name: String, platform: ReleasePlatform): String = when {
        name.endsWith(".appimage") -> "AppImage"
        name.endsWith(".appxbundle") -> "APPX bundle"
        name.endsWith(".msixbundle") -> "MSIX bundle"
        name.endsWith(".xcarchive.zip") -> "XCArchive ZIP"
        name.endsWith(".xcarchive") -> "XCArchive"
        name.endsWith(".pkg.tar.zst") -> "Arch package"
        name.endsWith(".flatpak") -> "Flatpak"
        name.endsWith(".tar.zst") -> "TAR.ZST"
        name.endsWith(".tar.gz") -> "TAR.GZ"
        name.endsWith(".tar.xz") -> "TAR.XZ"
        name.endsWith(".sha256") ||
            name.endsWith(".sha256sum") ||
            name.endsWith(".sha256sums") ||
            name.endsWith(".sha256.txt") -> "SHA-256"
        name.endsWith(".sha512") ||
            name.endsWith(".sha512sum") ||
            name.endsWith(".sha512sums") ||
            name.endsWith(".sha512.txt") -> "SHA-512"
        name.endsWith(".checksum") || name.endsWith(".checksums") -> "Checksum"
        name.endsWith(".blockmap") -> "Update metadata"
        name.endsWith(".minisig") -> "Signature"
        name.endsWith(".apk") && platform == ReleasePlatform.Linux -> "Alpine APK"
        name.endsWith(".apk") -> "APK"
        name.endsWith(".aab") -> "AAB"
        name.endsWith(".apks") -> "APKS"
        name.endsWith(".apkm") -> "APKM"
        name.endsWith(".xapk") -> "XAPK"
        name.endsWith(".ipa") -> "IPA"
        name.endsWith(".dmg") -> "DMG"
        name.endsWith(".pkg") -> "PKG"
        name.endsWith(".msi") -> "MSI"
        name.endsWith(".msix") -> "MSIX"
        name.endsWith(".appx") -> "APPX"
        name.endsWith(".exe") -> "EXE"
        name.endsWith(".nupkg") -> "NuGet package"
        name.endsWith(".deb") -> "DEB"
        name.endsWith(".rpm") -> "RPM"
        name.endsWith(".snap") -> "Snap"
        rootModuleFormat(name) != null -> rootModuleFormat(name)!!
        name.endsWith(".zip") -> "ZIP"
        name.endsWith(".7z") -> "7Z"
        name.endsWith(".gz") -> "GZIP"
        name.endsWith(".sig") -> "Signature"
        name.endsWith(".asc") -> "Signature"
        else -> "File"
    }

    /**
     * Architecture from whole name tokens, plus architecture markers glued
     * onto the app name with no separator. Substring matching treated every
     * APK of an app whose name contains "universal" (or "fat") as a
     * universal build; a leading "universal" token is the app name, while a
     * later token (app-1.0-universal.apk) describes the build.
     *
     * Some publishers concatenate instead: Brave ships Bravearm64Universal.apk
     * and BraveMonox64.apk (Komi #1254), which token matching read as
     * "Architecture not specified" for both, so an arm64 phone could be
     * offered the x64 build. A glued marker only counts at the end of a
     * token (after an optional trailing "universal") with a real app-name
     * prefix in front of it, so words like "alarm", "charm64" or "max64"
     * stay unspecified.
     */
    private fun assetArchitecture(name: String): String {
        val tokens = name.split(Regex("[^a-z0-9]+")).filter(String::isNotBlank)
        fun has(vararg values: String) = values.any { it in tokens }
        // Token with a glued trailing "universal" removed, e.g.
        // bravearm64universal -> bravearm64.
        fun gluedCore(token: String): String =
            if (token.length > "universal".length) token.removeSuffix("universal") else token
        fun gluedSuffix(vararg markers: String): Boolean = tokens.any { token ->
            val core = gluedCore(token)
            markers.any { marker ->
                core.endsWith(marker) && core.length - marker.length >= 3
            }
        }
        return when {
            has("arm64", "aarch64", "arm64v8a") || name.contains("arm64-v8a") ||
                gluedSuffix("arm64", "aarch64", "arm64v8a") -> "ARM64"
            has("armeabi", "armv7", "arm32", "armeabiv7a") ||
                name.contains("armeabi-v7a") ||
                gluedSuffix("armeabiv7a", "armv7", "arm32", "monoarm") ||
                tokens.any { it.endsWith("armuniversal") && it.length - "armuniversal".length >= 3 } ->
                "ARMv7"
            has("riscv64") || name.contains("risc-v64") || gluedSuffix("riscv64") -> "RISC-V 64"
            has("x8664", "amd64", "x64") || name.contains("x86_64") || name.contains("x86-64") ||
                gluedSuffix("x8664", "amd64", "x64") -> "x64"
            has("i386", "i686", "x86") || gluedSuffix("i386", "i686", "x86") -> "x86"
            tokens.drop(1).any { it in setOf("universal", "universal2", "noarch", "fat") } ||
                tokens.any { it.endsWith("universal") && it.length - "universal".length >= 4 } ||
                name.contains("all-platforms") -> "Universal"
            else -> "Architecture not specified"
        }
    }

    private fun assetPreferenceScore(
        name: String,
        platform: ReleasePlatform,
        supportedAbis: List<String> = emptyList()
    ): Int {
        val info = classify(name)
        val normalized = name.lowercase()
        if (info.isSupportFile) return 1_000
        return when (platform) {
            ReleasePlatform.Android -> {
                // Device-ABI aware: an arm64-only APK cannot install on a
                // 32-bit ARM or x86 device (INSTALL_FAILED_NO_MATCHING_ABIS),
                // so a universal/unspecified build must win there. Debug,
                // unsigned and split-config APKs are never the update a user
                // wants when a normal release APK exists (wrong signer /
                // missing splits), so they are heavily deprioritised.
                val tokens = normalized.split(Regex("[^a-z0-9]+")).filter(String::isNotBlank)
                var penalty = 0
                // Whole token or glued suffix (appdebug.apk), with a real
                // app-name prefix so a short word ending alike is not hit.
                if (tokens.any { token ->
                        token in setOf("debug", "unsigned") ||
                            listOf("debug", "unsigned").any { marker ->
                                token.endsWith(marker) && token.length - marker.length >= 3
                            }
                    }) penalty += 40
                if (tokens.firstOrNull() == "config" || "split" in tokens) penalty += 30
                val deviceArchitectures = supportedAbis.mapNotNull { abi ->
                    when (abi.lowercase()) {
                        "arm64-v8a" -> "ARM64"
                        "armeabi-v7a", "armeabi" -> "ARMv7"
                        "x86_64" -> "x64"
                        "x86" -> "x86"
                        "riscv64" -> "RISC-V 64"
                        else -> null
                    }
                }
                val base = when {
                    info.format == "APK" && deviceArchitectures.isNotEmpty() -> when {
                        // ABI preference order matters: an arm64 phone also
                        // runs ARMv7, but the arm64 build must win over it
                        // (BraveMonoarm vs Bravearm64Universal). A universal
                        // build carries the primary ABI, so it ranks above
                        // a secondary-ABI-only build.
                        info.architecture == deviceArchitectures.first() -> 0
                        info.architecture == "Universal" -> 1
                        info.architecture in deviceArchitectures ->
                            1 + deviceArchitectures.indexOf(info.architecture)
                        info.architecture == "Architecture not specified" -> 10
                        else -> 50 // known-incompatible ABI: last resort only
                    }
                    info.format == "APK" && info.architecture == "ARM64" -> 0
                    info.format == "APK" && info.architecture == "Universal" -> 1
                    info.format == "APK" -> 2
                    info.format in setOf("APKS", "APKM", "XAPK") -> 3
                    info.format == "AAB" -> 4
                    else -> 20
                }
                base + penalty
            }
            ReleasePlatform.MacOS -> when (info.format) {
                "DMG" -> 0
                "PKG" -> 1
                "ZIP", "TAR.GZ", "TAR.XZ" -> 2
                else -> 20
            }
            ReleasePlatform.Windows -> when (info.format) {
                "MSIX", "MSIX bundle", "MSI" -> 0
                "EXE" -> 1
                "APPX", "APPX bundle" -> 2
                "ZIP" -> 3
                "NuGet package" -> 4
                else -> 20
            }
            ReleasePlatform.Linux -> when (info.format) {
                "AppImage" -> 0
                "DEB" -> 1
                "RPM" -> 2
                "Flatpak", "Snap", "Alpine APK", "Arch package" -> 3
                "TAR.GZ", "TAR.XZ", "TAR.ZST" -> 4
                else -> 20
            }
            ReleasePlatform.IOS -> if (info.format == "IPA") 0 else 20
            ReleasePlatform.Other -> if (normalized.endsWith(".zip")) 0 else 10
        }
    }
}
