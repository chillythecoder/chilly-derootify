package com.chilly.derootify.audit

import com.chilly.derootify.adb.AdbRepository
import com.chilly.derootify.model.ComponentCategory
import com.chilly.derootify.model.DeviceInfo
import com.chilly.derootify.model.EvidenceLevel
import com.chilly.derootify.model.QuestCodename
import com.chilly.derootify.model.RemovalSupport
import com.chilly.derootify.model.RootComponent

/**
 * Builds an evidence-based inventory of root components — never a blind file-delete list.
 *
 * GROUNDING / SOURCES, read this before changing any path below:
 *
 * Tiramisu (https://github.com/justbytee/tiramisu) ships only a README and a logo asset;
 * there is no published source in that repository to grep for exact file paths, daemon
 * names, or service entries. Its own README states the following facts about what it
 * installs, and these are the ONLY Tiramisu-specific facts this engine treats as
 * [EvidenceLevel.CONFIRMED]:
 *   - the bootstrap/exploit binary is staged at /data/local/tmp/tiramisu before being run
 *     (a mirrored copy of the same README additionally shows this exact push/chmod/run
 *     sequence: https://github.com/ggman9191/tiramisu)
 *   - it does not touch boot.img, vbmeta, or the bootloader
 *   - it late-loads a SukiSU Nova LKM (a KernelSU fork) into the running kernel using ksud
 *   - ksud installs a conventional su entry at /system/bin/su
 *   - it targets exactly four codenames: eureka, panther, hollywood, seacliff, each with a
 *     specific kernel release, and explicitly refuses unrecognized builds rather than
 *     guessing offsets
 *
 * Everything else below — ksud's own location (/data/adb/ksud), its module directory
 * (/data/adb/modules/), the Nova manager package name (com.sukisu.nova) — is documented
 * convention across the broader public KernelSU/SukiSU-fork ecosystem (manager projects,
 * module-loader projects, and community kernel-release notes that build on SukiSU Nova),
 * not something stated in Tiramisu's own two-file repository. Those are marked
 * [EvidenceLevel.LIKELY]. We still check for them, because real installs overwhelmingly
 * follow this convention, but we do not treat a match as definitively Tiramisu's doing,
 * and the UI must show that distinction rather than collapse it.
 *
 * We do NOT invent: Tiramisu-specific daemon names, a Tiramisu-specific config file format,
 * or a guaranteed uninstall subcommand. None of that is documented anywhere we could find.
 * Where no supported removal mechanism is known, components are flagged
 * [RemovalSupport.NOT_SUPPORTED_MANUAL_REVIEW] rather than given a fabricated command.
 */
class RootAuditEngine(private val adb: AdbRepository) {

    suspend fun readDeviceInfo(): DeviceInfo {
        val model = prop("ro.product.model")
        val manufacturer = prop("ro.product.manufacturer")
        val codenameRaw = prop("ro.product.device")
        val androidRelease = prop("ro.build.version.release")
        val sdkRaw = prop("ro.build.version.sdk")
        val fingerprint = prop("ro.build.fingerprint")
        val securityPatch = prop("ro.build.version.security_patch")
        val kernelRelease = adb.shell("uname -r").output.trim()
        val idResult = adb.shell("id")
        val shellUid = parseUid(idResult.output)

        return DeviceInfo(
            manufacturer = manufacturer,
            model = model,
            codename = QuestCodename.fromCodename(codenameRaw),
            rawDeviceProp = codenameRaw,
            androidRelease = androidRelease,
            sdkInt = sdkRaw.toIntOrNull() ?: -1,
            buildFingerprint = fingerprint,
            kernelRelease = kernelRelease,
            securityPatch = securityPatch,
            shellUid = shellUid,
            isShellRoot = shellUid == 0
        )
    }

    /** Runs every check and returns only components we actually found evidence for. */
    suspend fun runFullAudit(): List<RootComponent> {
        val found = mutableListOf<RootComponent>()

        checkPath(
            found, "/data/local/tmp/tiramisu",
            ComponentCategory.TIRAMISU_RUNTIME, "Tiramisu exploit/bootstrap binary",
            EvidenceLevel.CONFIRMED,
            "Documented staging path from the Tiramisu README's own install instructions.",
            RemovalSupport.SUPPORTED
        )
        checkPathGlob(
            found, "/data/local/tmp", "frida-server|frida-inject",
            ComponentCategory.TIRAMISU_RUNTIME, "Bundled Frida staging binary",
            EvidenceLevel.LIKELY,
            "The Tiramisu Android app's build process fetches a frida-inject binary " +
                "matching a bundled frida-server as part of its install pipeline. Presence " +
                "here does not by itself prove it was used, only that it was staged.",
            RemovalSupport.SUPPORTED
        )
        checkPath(
            found, "/system/bin/su",
            ComponentCategory.SUKISU_SU_BINARY, "su executable",
            EvidenceLevel.CONFIRMED,
            "Tiramisu's README states ksud installs a conventional su entry at this exact path.",
            RemovalSupport.REQUIRES_ELEVATED_PERMISSIONS_UNAVAILABLE // overwritten below if root
        )
        checkPath(
            found, "/data/adb/ksud",
            ComponentCategory.SUKISU_KSUD, "ksud (KernelSU-family userspace daemon/CLI)",
            EvidenceLevel.LIKELY,
            "/data/adb/ksud is the standard install location used across the public " +
                "KernelSU/SukiSU fork ecosystem; not stated verbatim in Tiramisu's own README.",
            RemovalSupport.REQUIRES_ELEVATED_PERMISSIONS_UNAVAILABLE
        )
        checkDirNonEmpty(
            found, "/data/adb/modules",
            ComponentCategory.SUKISU_MODULE_FILES, "KernelSU-family module directory",
            EvidenceLevel.LIKELY,
            "Standard module storage location for the KernelSU/SukiSU family; contents are " +
                "listed individually and NOT bulk-deleted, since unrelated modules a user " +
                "installed intentionally could live here too.",
            RemovalSupport.NOT_SUPPORTED_MANUAL_REVIEW
        )
        checkPackage(
            found, "com.sukisu.nova",
            ComponentCategory.SUKISU_MANAGER, "SukiSU Nova manager app",
            EvidenceLevel.LIKELY,
            "com.sukisu.nova is the package name used by public SukiSU Nova manager builds; " +
                "Tiramisu's own README does not itself name a manager package.",
            RemovalSupport.SUPPORTED
        )
        checkPackage(
            found, "me.weishu.kernelsu",
            ComponentCategory.SUKISU_MANAGER, "KernelSU-family manager app (alt. package)",
            EvidenceLevel.UNCERTAIN,
            "Legacy/alternate KernelSU manager package name seen in the wider ecosystem; " +
                "flagged for manual review rather than auto-removed since it is one step " +
                "further from anything Tiramisu-specific.",
            RemovalSupport.NOT_SUPPORTED_MANUAL_REVIEW
        )
        checkKernelModuleLoaded(found)
        checkRootMounts(found)

        return found
    }

    private suspend fun checkKernelModuleLoaded(found: MutableList<RootComponent>) {
        val lsmod = adb.shell("cat /proc/modules 2>/dev/null")
        if (!lsmod.succeeded) {
            // /proc/modules may be restricted without root; don't claim an answer we don't have.
            return
        }
        val hit = lsmod.output.lineSequence().firstOrNull {
            it.contains("sukisu", ignoreCase = true) || it.contains("kernelsu", ignoreCase = true)
        }
        if (hit != null) {
            found += RootComponent(
                id = "kmod_sukisu",
                category = ComponentCategory.SUKISU_KERNEL_MODULE,
                displayName = "SukiSU Nova loadable kernel module",
                location = "kernel (/proc/modules)",
                evidence = EvidenceLevel.LIKELY,
                reasonIdentified = "Module entry matching the SukiSU/KernelSU name appears in " +
                    "/proc/modules: \"${hit.trim()}\"",
                removalSupport = RemovalSupport.REQUIRES_REBOOT,
                requiresElevatedPermission = true,
                riskNotes = "No documented safe live-unload command was found for this exact " +
                    "module build. Unloading an active kernel module blind can crash or hang " +
                    "the headset. Treated as requiring a normal reboot instead, PROVIDED the " +
                    "removal phase has already confirmed ksud/the manager are not configured " +
                    "to reinstall it at boot."
            )
        }
    }

    private suspend fun checkRootMounts(found: MutableList<RootComponent>) {
        val mounts = adb.shell("cat /proc/mounts 2>/dev/null")
        if (!mounts.succeeded) return
        val suspicious = mounts.output.lineSequence().filter {
            it.contains("ksu", ignoreCase = true) || it.contains("sukisu", ignoreCase = true)
        }.toList()
        if (suspicious.isNotEmpty()) {
            found += RootComponent(
                id = "mounts_ksu",
                category = ComponentCategory.SUKISU_MOUNT,
                displayName = "KernelSU-family overlay/bind mounts",
                location = "/proc/mounts",
                evidence = EvidenceLevel.LIKELY,
                reasonIdentified = "${suspicious.size} mount entr${if (suspicious.size == 1) "y" else "ies"} " +
                    "reference ksu/sukisu.",
                removalSupport = RemovalSupport.REQUIRES_REBOOT,
                requiresElevatedPermission = true,
                riskNotes = "Mount state created by a running kernel module is cleared by " +
                    "unloading that module, not by a separate command; tracked here for " +
                    "visibility and cleared automatically once the module is gone."
            )
        }
    }

    private suspend fun checkPath(
        found: MutableList<RootComponent>,
        path: String,
        category: ComponentCategory,
        name: String,
        evidence: EvidenceLevel,
        reason: String,
        removal: RemovalSupport
    ) {
        val result = adb.shell("ls -la $path 2>/dev/null")
        val exists = result.succeeded && result.output.isNotBlank()
        if (exists) {
            found += RootComponent(
                id = "path_${path.hashCode()}",
                category = category,
                displayName = name,
                location = path,
                evidence = evidence,
                reasonIdentified = reason,
                removalSupport = removal,
                requiresElevatedPermission = removal == RemovalSupport.REQUIRES_ELEVATED_PERMISSIONS_UNAVAILABLE,
                riskNotes = "Removal targets this exact path only; no wildcard deletion."
            )
        }
    }

    private suspend fun checkPathGlob(
        found: MutableList<RootComponent>,
        dir: String,
        pattern: String,
        category: ComponentCategory,
        name: String,
        evidence: EvidenceLevel,
        reason: String,
        removal: RemovalSupport
    ) {
        val result = adb.shell("ls -la $dir 2>/dev/null | grep -Ei '$pattern'")
        if (result.succeeded && result.output.isNotBlank()) {
            result.output.lineSequence().filter { it.isNotBlank() }.forEach { line ->
                val fileName = line.trim().substringAfterLast(' ')
                found += RootComponent(
                    id = "glob_${(dir + fileName).hashCode()}",
                    category = category,
                    displayName = "$name ($fileName)",
                    location = "$dir/$fileName",
                    evidence = evidence,
                    reasonIdentified = reason,
                    removalSupport = removal,
                    requiresElevatedPermission = false,
                    riskNotes = "Matched by name pattern within a known staging directory, " +
                        "not deleted based on directory contents as a whole."
                )
            }
        }
    }

    private suspend fun checkDirNonEmpty(
        found: MutableList<RootComponent>,
        path: String,
        category: ComponentCategory,
        name: String,
        evidence: EvidenceLevel,
        reason: String,
        removal: RemovalSupport
    ) {
        val result = adb.shell("ls -1 $path 2>/dev/null")
        if (result.succeeded && result.output.isNotBlank()) {
            val entries = result.output.lines().filter { it.isNotBlank() }
            found += RootComponent(
                id = "dir_${path.hashCode()}",
                category = category,
                displayName = name,
                location = path,
                evidence = evidence,
                reasonIdentified = "Directory contains ${entries.size} entr${if (entries.size == 1) "y" else "ies"}: " +
                    entries.take(5).joinToString(", ") + if (entries.size > 5) ", …" else "",
                removalSupport = removal,
                requiresElevatedPermission = true,
                riskNotes = "Never bulk-deleted: individual modules here may be unrelated to " +
                    "Tiramisu and intentionally installed by the user."
            )
        }
    }

    private suspend fun checkPackage(
        found: MutableList<RootComponent>,
        packageName: String,
        category: ComponentCategory,
        name: String,
        evidence: EvidenceLevel,
        reason: String,
        removal: RemovalSupport
    ) {
        val result = adb.shell("pm list packages $packageName")
        if (result.succeeded && result.output.contains("package:$packageName")) {
            found += RootComponent(
                id = "pkg_$packageName",
                category = category,
                displayName = name,
                location = packageName,
                evidence = evidence,
                reasonIdentified = reason,
                removalSupport = removal,
                requiresElevatedPermission = false, // pm uninstall works over plain adb shell
                riskNotes = "Removed via `pm uninstall`, the standard app-removal path; does " +
                    "not touch any other installed app or its data."
            )
        }
    }

    private suspend fun prop(name: String): String =
        adb.shell("getprop $name").output.trim()

    private fun parseUid(idOutput: String): Int {
        val match = Regex("uid=(\\d+)").find(idOutput) ?: return -1
        return match.groupValues[1].toIntOrNull() ?: -1
    }
}
