package com.chilly.derootify.model

/**
 * Known Quest codenames, pulled directly from the Tiramisu README's compatibility table
 * (https://github.com/justbytee/tiramisu). Anything outside this map is "unrecognized" —
 * we do not guess kernel offsets or assume an unknown build is supported.
 */
enum class QuestCodename(val label: String, val codename: String) {
    QUEST_2("Meta Quest 2", "hollywood"),
    QUEST_3("Meta Quest 3", "eureka"),
    QUEST_3S("Meta Quest 3S", "panther"),
    QUEST_PRO("Meta Quest Pro", "seacliff");

    companion object {
        fun fromCodename(codename: String?): QuestCodename? =
            entries.firstOrNull { it.codename.equals(codename, ignoreCase = true) }
    }
}

data class DeviceInfo(
    val manufacturer: String,
    val model: String,
    val codename: QuestCodename?,
    val rawDeviceProp: String,
    val androidRelease: String,
    val sdkInt: Int,
    val buildFingerprint: String,
    val kernelRelease: String,
    val securityPatch: String,
    val shellUid: Int,
    val isShellRoot: Boolean
) {
    /** True only when the device matches one of Tiramisu's documented, supported targets. */
    val isKnownSupportedTarget: Boolean get() = codename != null
}

enum class ConnectionState {
    DISCONNECTED,
    DISCOVERING,
    PAIRING,
    PAIRED_NOT_CONNECTED,
    CONNECTING,
    CONNECTED,
    CONNECTION_LOST,
    ERROR
}

/** How confident we are that a file/process/entry actually belongs to Tiramisu/SukiSU. */
enum class EvidenceLevel {
    /** Matches a path, package name, or binary signature from the documented architecture. */
    CONFIRMED,
    /** Matches a generic KernelSU-family convention also used by SukiSU Nova forks. */
    LIKELY,
    /** Present but ambiguous — never auto-removed; surfaced for manual review only. */
    UNCERTAIN
}

enum class RemovalSupport {
    SUPPORTED,
    REQUIRES_REBOOT,
    REQUIRES_ELEVATED_PERMISSIONS_UNAVAILABLE,
    NOT_SUPPORTED_MANUAL_REVIEW
}

enum class ComponentCategory {
    TIRAMISU_MANAGER,
    TIRAMISU_RUNTIME,
    SUKISU_MANAGER,
    SUKISU_KSUD,
    SUKISU_SU_BINARY,
    SUKISU_KERNEL_MODULE,
    SUKISU_MODULE_FILES,
    SUKISU_MOUNT,
    OTHER_ROOT_ARTIFACT
}

data class RootComponent(
    val id: String,
    val category: ComponentCategory,
    val displayName: String,
    val location: String,
    val evidence: EvidenceLevel,
    val reasonIdentified: String,
    val removalSupport: RemovalSupport,
    val requiresElevatedPermission: Boolean,
    val riskNotes: String
)

enum class OperationStatus {
    PENDING,
    RUNNING,
    REMOVED,
    ALREADY_ABSENT,
    REQUIRES_REBOOT,
    FAILED_PERMISSION_DENIED,
    FAILED_COMMAND_ERROR,
    SKIPPED_MANUAL_REVIEW
}

data class CleanupOperation(
    val component: RootComponent,
    var status: OperationStatus = OperationStatus.PENDING,
    var commandRun: String? = null,
    var exitCode: Int? = null,
    var rawOutput: String? = null,
    var timestampMillis: Long? = null
)

enum class RootVerdict {
    ROOT_ACTIVE,
    ROOT_COMPONENTS_REMAIN,
    ROOT_REMOVED_REBOOT_REQUIRED,
    CLEANUP_INCOMPLETE,
    VERIFICATION_INCOMPLETE,
    UNROOTED_VERIFIED
}

data class VerificationCheck(
    val name: String,
    val passed: Boolean?, // null = could not be performed
    val detail: String
)

data class VerificationReport(
    val verdict: RootVerdict,
    val checks: List<VerificationCheck>,
    val timestampMillis: Long
) {
    val anyCheckIncomplete: Boolean get() = checks.any { it.passed == null }
}

enum class CleanupPhase {
    CONNECTION,
    ROOT_AUDIT,
    CLEANUP_PLAN,
    REMOVAL,
    AWAITING_REBOOT,
    POST_REBOOT_VERIFICATION,
    FINAL_REPORT
}

data class CleanupSession(
    val sessionId: String,
    val startedAtMillis: Long,
    var currentPhase: CleanupPhase,
    var deviceInfo: DeviceInfo?,
    var initialInventory: List<RootComponent> = emptyList(),
    var operations: List<CleanupOperation> = emptyList(),
    var rebootRequested: Boolean = false,
    var preRebootVerification: VerificationReport? = null,
    var postRebootVerification: VerificationReport? = null
)
