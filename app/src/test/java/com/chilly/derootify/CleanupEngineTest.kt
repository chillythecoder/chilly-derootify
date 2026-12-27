package com.chilly.derootify

import com.chilly.derootify.adb.AdbRepository
import com.chilly.derootify.adb.ShellResult
import com.chilly.derootify.cleanup.CleanupEngine
import com.chilly.derootify.model.ComponentCategory
import com.chilly.derootify.model.EvidenceLevel
import com.chilly.derootify.model.OperationStatus
import com.chilly.derootify.model.RemovalSupport
import com.chilly.derootify.model.RootComponent
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Tests the cleanup engine against a mocked adb shell (per the spec requirement: "Test
 * the application against a safe mock ADB environment before real device cleanup").
 * No test here ever talks to a real device.
 */
class CleanupEngineTest {

    private fun component(
        removal: RemovalSupport,
        category: ComponentCategory = ComponentCategory.TIRAMISU_RUNTIME,
        location: String = "/data/local/tmp/tiramisu"
    ) = RootComponent(
        id = "test",
        category = category,
        displayName = "Test component",
        location = location,
        evidence = EvidenceLevel.CONFIRMED,
        reasonIdentified = "test",
        removalSupport = removal,
        requiresElevatedPermission = false,
        riskNotes = "test"
    )

    @Test
    fun `component requiring reboot is never executed, only flagged`() = runTest {
        val adb = mockk<AdbRepository>()
        val engine = CleanupEngine(adb)
        val result = engine.planAndRun(listOf(component(RemovalSupport.REQUIRES_REBOOT)))
        assertEquals(OperationStatus.REQUIRES_REBOOT, result.first().status)
    }

    @Test
    fun `successful removal with confirmed absence is marked REMOVED`() = runTest {
        val adb = mockk<AdbRepository>()
        coEvery { adb.shell(match { it.startsWith("rm -f") }) } returns
            ShellResult(exitCode = 0, output = "", error = null)
        coEvery { adb.shell(match { it.startsWith("ls") }) } returns
            ShellResult(exitCode = 1, output = "", error = null) // gone after removal

        val engine = CleanupEngine(adb)
        val result = engine.planAndRun(listOf(component(RemovalSupport.SUPPORTED)))
        assertEquals(OperationStatus.REMOVED, result.first().status)
    }

    @Test
    fun `exit code zero but file still present is NOT marked removed`() = runTest {
        val adb = mockk<AdbRepository>()
        coEvery { adb.shell(match { it.startsWith("rm -f") }) } returns
            ShellResult(exitCode = 0, output = "", error = null)
        coEvery { adb.shell(match { it.startsWith("ls") }) } returns
            ShellResult(exitCode = 0, output = "-rwxr-xr-x still-here", error = null)

        val engine = CleanupEngine(adb)
        val result = engine.planAndRun(listOf(component(RemovalSupport.SUPPORTED)))
        assertEquals(OperationStatus.FAILED_COMMAND_ERROR, result.first().status)
    }

    @Test
    fun `non-zero exit code is never treated as success`() = runTest {
        val adb = mockk<AdbRepository>()
        coEvery { adb.shell(any()) } returns
            ShellResult(exitCode = 1, output = "", error = "Permission denied")

        val engine = CleanupEngine(adb)
        val result = engine.planAndRun(listOf(component(RemovalSupport.SUPPORTED)))
        assertEquals(OperationStatus.FAILED_COMMAND_ERROR, result.first().status)
    }

    @Test
    fun `manual review components are skipped, never given an invented command`() = runTest {
        val adb = mockk<AdbRepository>()
        val engine = CleanupEngine(adb)
        val result = engine.planAndRun(
            listOf(component(RemovalSupport.NOT_SUPPORTED_MANUAL_REVIEW, category = ComponentCategory.SUKISU_MODULE_FILES))
        )
        assertEquals(OperationStatus.SKIPPED_MANUAL_REVIEW, result.first().status)
    }
}
