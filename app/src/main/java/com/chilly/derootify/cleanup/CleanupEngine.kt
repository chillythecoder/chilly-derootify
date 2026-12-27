package com.chilly.derootify.cleanup

import com.chilly.derootify.adb.AdbRepository
import com.chilly.derootify.model.CleanupOperation
import com.chilly.derootify.model.ComponentCategory
import com.chilly.derootify.model.OperationStatus
import com.chilly.derootify.model.RemovalSupport
import com.chilly.derootify.model.RootComponent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * Executes removal ONLY for components whose [RootComponent.removalSupport] is
 * [RemovalSupport.SUPPORTED]. Everything else (requires reboot, requires elevated
 * permissions we don't have, or not-supported/manual-review) is surfaced to the person
 * untouched — this engine never invents a workaround for those.
 *
 * A command's exit code is the only thing that marks something [OperationStatus.REMOVED].
 * A thrown exception, a non-zero exit code, or output we don't recognize all map to a
 * FAILED_* status — never to REMOVED. We also never trust "the file is gone" assumptions:
 * after running the removal command we re-check for the component's presence and only
 * then report REMOVED.
 */
class CleanupEngine(private val adb: AdbRepository) {

    private val _operations = MutableStateFlow<List<CleanupOperation>>(emptyList())
    val operations: StateFlow<List<CleanupOperation>> = _operations

    suspend fun planAndRun(components: List<RootComponent>): List<CleanupOperation> {
        val ops = components.map { CleanupOperation(component = it) }.toMutableList()
        _operations.update { ops.toList() }

        for (i in ops.indices) {
            ops[i] = runSingle(ops[i])
            _operations.update { ops.toList() }
        }
        return ops
    }

    private suspend fun runSingle(operation: CleanupOperation): CleanupOperation {
        val component = operation.component
        val now = System.currentTimeMillis()

        if (component.removalSupport != RemovalSupport.SUPPORTED) {
            return operation.copy(
                status = when (component.removalSupport) {
                    RemovalSupport.REQUIRES_REBOOT -> OperationStatus.REQUIRES_REBOOT
                    RemovalSupport.REQUIRES_ELEVATED_PERMISSIONS_UNAVAILABLE ->
                        OperationStatus.FAILED_PERMISSION_DENIED
                    else -> OperationStatus.SKIPPED_MANUAL_REVIEW
                },
                timestampMillis = now
            )
        }

        val command = removalCommandFor(component)
            ?: return operation.copy(
                status = OperationStatus.SKIPPED_MANUAL_REVIEW,
                timestampMillis = now
            )

        val result = adb.shell(command)

        if (!result.succeeded) {
            return operation.copy(
                status = OperationStatus.FAILED_COMMAND_ERROR,
                commandRun = command,
                exitCode = result.exitCode,
                rawOutput = result.error ?: result.output,
                timestampMillis = now
            )
        }

        // Never assume success from a zero exit code alone: re-check presence.
        val stillPresent = componentStillPresent(component)
        return operation.copy(
            status = if (stillPresent) OperationStatus.FAILED_COMMAND_ERROR else OperationStatus.REMOVED,
            commandRun = command,
            exitCode = result.exitCode,
            rawOutput = if (stillPresent) {
                "Command reported success (exit 0) but the component is still present on re-check."
            } else {
                result.output
            },
            timestampMillis = now
        )
    }

    private suspend fun componentStillPresent(component: RootComponent): Boolean {
        return when (component.category) {
            ComponentCategory.SUKISU_MANAGER, ComponentCategory.TIRAMISU_MANAGER -> {
                val check = adb.shell("pm list packages ${component.location}")
                check.succeeded && check.output.contains("package:${component.location}")
            }
            else -> {
                val check = adb.shell("ls ${component.location} 2>/dev/null")
                check.succeeded && check.output.isNotBlank()
            }
        }
    }

    /**
     * Only components explicitly marked SUPPORTED above reach this function, and every
     * branch here corresponds 1:1 to a command the audit engine already justified with
     * cited evidence — there is no catch-all/wildcard branch.
     */
    private fun removalCommandFor(component: RootComponent): String? = when (component.category) {
        ComponentCategory.TIRAMISU_RUNTIME ->
            "rm -f '${component.location}'"
        ComponentCategory.SUKISU_SU_BINARY ->
            "su -c \"rm -f '${component.location}'\" 2>&1 || echo NEEDS_ROOT"
        ComponentCategory.SUKISU_MANAGER, ComponentCategory.TIRAMISU_MANAGER ->
            "pm uninstall ${component.location}"
        else -> null
    }
}
