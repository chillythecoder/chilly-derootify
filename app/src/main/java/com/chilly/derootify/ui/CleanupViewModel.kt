package com.chilly.derootify.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chilly.derootify.adb.AdbRepository
import com.chilly.derootify.audit.RootAuditEngine
import com.chilly.derootify.cleanup.CleanupEngine
import com.chilly.derootify.model.CleanupPhase
import com.chilly.derootify.model.CleanupSession
import com.chilly.derootify.model.ConnectionState
import com.chilly.derootify.model.DeviceInfo
import com.chilly.derootify.model.RootComponent
import com.chilly.derootify.model.VerificationReport
import com.chilly.derootify.session.SessionManager
import com.chilly.derootify.verification.VerificationEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

class CleanupViewModel(application: Application) : AndroidViewModel(application) {

    val adb = AdbRepository(application)
    private val auditEngine = RootAuditEngine(adb)
    private val cleanupEngine = CleanupEngine(adb)
    private val verificationEngine = VerificationEngine(adb)
    private val sessionManager = SessionManager(application)

    val connectionState: StateFlow<ConnectionState> = adb.connectionState
    val cleanupOperations = cleanupEngine.operations

    private val _session = MutableStateFlow<CleanupSession?>(null)
    val session: StateFlow<CleanupSession?> = _session.asStateFlow()

    private val _uiError = MutableStateFlow<String?>(null)
    val uiError: StateFlow<String?> = _uiError.asStateFlow()

    init {
        viewModelScope.launch {
            // Resume a saved session if one exists (e.g. after a headset reboot).
            sessionManager.load()?.let { _session.value = it }
        }
    }

    fun clearError() {
        _uiError.value = null
    }

    fun pairAndConnect(
        pairHost: String, pairPort: Int, pairingCode: String,
        connectHost: String, connectPort: Int
    ) {
        viewModelScope.launch {
            val pairResult = adb.pair(pairHost, pairPort, pairingCode)
            if (pairResult.isFailure) {
                _uiError.value = adb.lastError
                return@launch
            }
            val connectResult = adb.connect(connectHost, connectPort)
            if (connectResult.isFailure) {
                _uiError.value = adb.lastError
            }
        }
    }

    fun connectOnly(host: String, port: Int) {
        viewModelScope.launch {
            val result = adb.connect(host, port)
            if (result.isFailure) _uiError.value = adb.lastError
        }
    }

    fun startAuditAndBuildSession() {
        viewModelScope.launch {
            val deviceInfo: DeviceInfo = auditEngine.readDeviceInfo()
            val components: List<RootComponent> = auditEngine.runFullAudit()

            val newSession = CleanupSession(
                sessionId = UUID.randomUUID().toString(),
                startedAtMillis = System.currentTimeMillis(),
                currentPhase = CleanupPhase.CLEANUP_PLAN,
                deviceInfo = deviceInfo,
                initialInventory = components
            )
            _session.value = newSession
            sessionManager.save(newSession)
        }
    }

    fun runCleanup() {
        val current = _session.value ?: return
        viewModelScope.launch {
            current.currentPhase = CleanupPhase.REMOVAL
            _session.value = current.copy(currentPhase = CleanupPhase.REMOVAL)
            sessionManager.save(current)

            val ops = cleanupEngine.planAndRun(current.initialInventory)
            val anyRequiresReboot = ops.any {
                it.status.name == "REQUIRES_REBOOT"
            }
            val updated = current.copy(
                operations = ops,
                rebootRequested = anyRequiresReboot,
                currentPhase = if (anyRequiresReboot) {
                    CleanupPhase.AWAITING_REBOOT
                } else {
                    CleanupPhase.FINAL_REPORT
                }
            )
            _session.value = updated
            sessionManager.save(updated)

            if (!anyRequiresReboot) {
                runVerification(isPostReboot = false)
            }
        }
    }

    fun runVerification(isPostReboot: Boolean) {
        val current = _session.value ?: return
        viewModelScope.launch {
            val report: VerificationReport = verificationEngine.runVerification()
            val updated = if (isPostReboot) {
                current.copy(
                    postRebootVerification = report,
                    currentPhase = CleanupPhase.FINAL_REPORT
                )
            } else {
                current.copy(
                    preRebootVerification = report,
                    currentPhase = CleanupPhase.FINAL_REPORT
                )
            }
            _session.value = updated
            sessionManager.save(updated)
        }
    }

    /** Issues a NORMAL reboot only — never a factory reset, never a wipe. */
    fun rebootNormally() {
        viewModelScope.launch {
            adb.shell("reboot")
        }
    }

    fun clearSession() {
        viewModelScope.launch {
            sessionManager.clear()
            _session.value = null
        }
    }
}
