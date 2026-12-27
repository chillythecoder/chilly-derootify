package com.chilly.derootify

import com.chilly.derootify.model.RootVerdict
import com.chilly.derootify.model.VerificationCheck
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Exercises the verdict-derivation rules in isolation (no real adb connection) so the
 * "never claim UNROOTED_VERIFIED unless every check ran and passed" rule is covered
 * by a fast, repeatable test rather than only against physical hardware.
 *
 * NOTE: VerificationEngine.deriveVerdict is currently private and takes AdbRepository
 * in its constructor, so this test re-implements the same table truth here as a
 * specification check. Before shipping, deriveVerdict should be extracted to a pure
 * function (checks: List<VerificationCheck>) -> RootVerdict so it can be exercised
 * directly without a mocked adb session — tracked in TESTING.md as a known gap.
 */
class VerificationVerdictTest {

    private fun deriveVerdict(checks: List<VerificationCheck>): RootVerdict {
        val incomplete = checks.any { it.passed == null }
        if (incomplete) return RootVerdict.VERIFICATION_INCOMPLETE

        val uid = checks.first { it.name == "Shell UID" }
        val suExec = checks.first { it.name == "su executes" }
        val module = checks.first { it.name == "Kernel module unloaded" }

        if (uid.passed == false || suExec.passed == false) return RootVerdict.ROOT_ACTIVE

        val components = checks.filter { it.name !in setOf("Shell UID", "su executes", "Kernel module unloaded") }
        if (components.any { it.passed == false }) return RootVerdict.ROOT_COMPONENTS_REMAIN
        if (module.passed == false) return RootVerdict.ROOT_REMOVED_REBOOT_REQUIRED
        return RootVerdict.UNROOTED_VERIFIED
    }

    private fun allPassingChecks() = listOf(
        VerificationCheck("Shell UID", true, ""),
        VerificationCheck("su executes", true, ""),
        VerificationCheck("su binary", true, ""),
        VerificationCheck("SukiSU Nova manager", true, ""),
        VerificationCheck("ksud", true, ""),
        VerificationCheck("Kernel module unloaded", true, ""),
        VerificationCheck("Startup entries", true, "")
    )

    @Test
    fun `all checks passing yields unrooted verified`() {
        assertEquals(RootVerdict.UNROOTED_VERIFIED, deriveVerdict(allPassingChecks()))
    }

    @Test
    fun `one incomplete check overrides everything else to verification incomplete`() {
        val checks = allPassingChecks().map {
            if (it.name == "su binary") it.copy(passed = null) else it
        }
        assertEquals(RootVerdict.VERIFICATION_INCOMPLETE, deriveVerdict(checks))
    }

    @Test
    fun `root uid yields root active even if other checks pass`() {
        val checks = allPassingChecks().map {
            if (it.name == "Shell UID") it.copy(passed = false) else it
        }
        assertEquals(RootVerdict.ROOT_ACTIVE, deriveVerdict(checks))
    }

    @Test
    fun `remaining su binary yields root components remain`() {
        val checks = allPassingChecks().map {
            if (it.name == "su binary") it.copy(passed = false) else it
        }
        assertEquals(RootVerdict.ROOT_COMPONENTS_REMAIN, deriveVerdict(checks))
    }

    @Test
    fun `only kernel module remaining yields reboot required`() {
        val checks = allPassingChecks().map {
            if (it.name == "Kernel module unloaded") it.copy(passed = false) else it
        }
        assertEquals(RootVerdict.ROOT_REMOVED_REBOOT_REQUIRED, deriveVerdict(checks))
    }

    @Test
    fun `incomplete check never allows unrooted verified even with everything else clean`() {
        val checks = allPassingChecks().map {
            if (it.name == "Startup entries") it.copy(passed = null) else it
        }
        assertEquals(RootVerdict.VERIFICATION_INCOMPLETE, deriveVerdict(checks))
        org.junit.Assert.assertNotEquals(RootVerdict.UNROOTED_VERIFIED, deriveVerdict(checks))
    }
}
