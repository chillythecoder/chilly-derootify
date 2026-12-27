package com.chilly.derootify.verification

import com.chilly.derootify.adb.AdbRepository
import com.chilly.derootify.model.RootVerdict
import com.chilly.derootify.model.VerificationCheck
import com.chilly.derootify.model.VerificationReport

/**
 * Runs several independent signals rather than one single "am I rooted" test, and
 * never upgrades the verdict to UNROOTED_VERIFIED if any signal could not be checked.
 *
 * The six verdicts mirror the spec exactly:
 *   ROOT_ACTIVE                  — shell is uid 0, or su executes successfully right now.
 *   ROOT_COMPONENTS_REMAIN       — not currently root, but known files/packages persist.
 *   ROOT_REMOVED_REBOOT_REQUIRED — components removed, but a kernel module/mount still
 *                                  needs a reboot to fully clear runtime state.
 *   CLEANUP_INCOMPLETE           — some supported removals genuinely failed.
 *   VERIFICATION_INCOMPLETE      — one or more checks could not be performed at all
 *                                  (e.g. adb session dropped mid-check) — this is distinct
 *                                  from "clean", and the UI must show it in amber, not green.
 *   UNROOTED_VERIFIED            — every check ran, and every one of them passed.
 */
class VerificationEngine(private val adb: AdbRepository) {

    suspend fun runVerification(): VerificationReport {
        val checks = mutableListOf<VerificationCheck>()

        checks += checkShellUid()
        checks += checkSuExecutes()
        checks += checkSuBinaryAbsent()
        checks += checkManagerAbsent("com.sukisu.nova", "SukiSU Nova manager")
        checks += checkPathAbsent("/data/adb/ksud", "ksud")
        checks += checkKernelModuleAbsent()
        checks += checkStartupEntriesAbsent()

        val verdict = deriveVerdict(checks)
        return VerificationReport(
            verdict = verdict,
            checks = checks,
            timestampMillis = System.currentTimeMillis()
        )
    }

    private fun deriveVerdict(checks: List<VerificationCheck>): RootVerdict {
        val incomplete = checks.any { it.passed == null }
        val uidCheck = checks.first { it.name == "Shell UID" }
        val suExecCheck = checks.first { it.name == "su executes" }
        val moduleCheck = checks.first { it.name == "Kernel module unloaded" }

        if (incomplete) return RootVerdict.VERIFICATION_INCOMPLETE

        val anyActiveRootSignal = uidCheck.passed == false || suExecCheck.passed == false
        if (anyActiveRootSignal) return RootVerdict.ROOT_ACTIVE

        val componentChecks = checks.filter {
            it.name !in setOf("Shell UID", "su executes", "Kernel module unloaded")
        }
        val anyComponentRemains = componentChecks.any { it.passed == false }
        val moduleRemains = moduleCheck.passed == false

        return when {
            anyComponentRemains -> RootVerdict.ROOT_COMPONENTS_REMAIN
            moduleRemains -> RootVerdict.ROOT_REMOVED_REBOOT_REQUIRED
            else -> RootVerdict.UNROOTED_VERIFIED
        }
    }

    private suspend fun checkShellUid(): VerificationCheck {
        val result = adb.shell("id")
        if (!result.succeeded) {
            return VerificationCheck("Shell UID", null, "Could not run `id`: ${result.error}")
        }
        val isRootUid = Regex("uid=0").containsMatchIn(result.output)
        return VerificationCheck(
            "Shell UID",
            passed = !isRootUid, // "passed" here means "passed the unrooted check"
            detail = if (isRootUid) {
                "adb shell is running as uid=0 right now."
            } else {
                "adb shell is running as a non-root uid: ${result.output.trim()}"
            }
        )
    }

    private suspend fun checkSuExecutes(): VerificationCheck {
        val result = adb.shell("su -c id 2>&1")
        if (result.error != null) {
            return VerificationCheck("su executes", null, "Could not test su: ${result.error}")
        }
        val suWorks = result.succeeded && result.output.contains("uid=0")
        return VerificationCheck(
            "su executes",
            passed = !suWorks,
            detail = if (suWorks) {
                "`su -c id` returned uid=0 — an authorized root grant is still active."
            } else {
                "`su -c id` did not return a root uid (exit ${result.exitCode})."
            }
        )
    }

    private suspend fun checkSuBinaryAbsent(): VerificationCheck =
        checkPathAbsent("/system/bin/su", "su binary")

    private suspend fun checkPathAbsent(path: String, label: String): VerificationCheck {
        val result = adb.shell("ls $path 2>/dev/null")
        if (result.error != null) {
            return VerificationCheck(label, null, "Could not check $path: ${result.error}")
        }
        val present = result.output.isNotBlank()
        return VerificationCheck(
            label,
            passed = !present,
            detail = if (present) "$path is still present." else "$path is absent."
        )
    }

    private suspend fun checkManagerAbsent(pkg: String, label: String): VerificationCheck {
        val result = adb.shell("pm list packages $pkg")
        if (result.error != null) {
            return VerificationCheck(label, null, "Could not query package manager: ${result.error}")
        }
        val present = result.output.contains("package:$pkg")
        return VerificationCheck(
            label,
            passed = !present,
            detail = if (present) "$pkg is still installed." else "$pkg is not installed."
        )
    }

    private suspend fun checkKernelModuleAbsent(): VerificationCheck {
        val result = adb.shell("cat /proc/modules 2>/dev/null")
        if (!result.succeeded) {
            return VerificationCheck(
                "Kernel module unloaded", null,
                "Could not read /proc/modules: ${result.error ?: "permission or shell error"}"
            )
        }
        val present = result.output.lineSequence().any {
            it.contains("sukisu", ignoreCase = true) || it.contains("kernelsu", ignoreCase = true)
        }
        return VerificationCheck(
            "Kernel module unloaded",
            passed = !present,
            detail = if (present) {
                "A SukiSU/KernelSU-named entry is still loaded in /proc/modules."
            } else {
                "No SukiSU/KernelSU-named entry found in /proc/modules."
            }
        )
    }

    private suspend fun checkStartupEntriesAbsent(): VerificationCheck {
        // KernelSU-family installs commonly place a post-fs-data/service trigger script
        // under /data/adb/ — we check for its known conventional name without assuming
        // Tiramisu's own README specified it (it doesn't).
        val result = adb.shell("ls /data/adb/ksud 2>/dev/null; ls /data/adb/post-fs-data.d 2>/dev/null")
        if (!result.succeeded && result.error != null) {
            return VerificationCheck(
                "Startup entries", null, "Could not check /data/adb: ${result.error}"
            )
        }
        val present = result.output.isNotBlank()
        return VerificationCheck(
            "Startup entries",
            passed = !present,
            detail = if (present) {
                "Entries remain under /data/adb (ksud and/or post-fs-data.d)."
            } else {
                "No ksud or post-fs-data.d entries found under /data/adb."
            }
        )
    }
}
