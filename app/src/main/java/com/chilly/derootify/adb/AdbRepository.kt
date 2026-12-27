package com.chilly.derootify.adb

import android.content.Context
import com.chilly.derootify.model.ConnectionState
import com.flyfishxu.kadb.Kadb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Thin wrapper around Kadb (https://github.com/flyfishxu/Kadb), a pure Kotlin
 * implementation of the adb wire protocol, including the Android 11+ wireless
 * "pair device with pairing code" handshake (ADB-over-TLS). This lets the app talk
 * to the headset's own adbd directly over Wi-Fi, with no desktop, no USB cable,
 * and no bundled adb binary or Shizuku dependency.
 *
 * IMPORTANT, and this matters for every caller of this class: a successful
 * connection here means we have an authenticated **adb shell** session — the same
 * access level as `adb shell` from a PC. It does NOT mean UID 0. Whether the shell
 * can reach root is answered separately by [RootAuditEngine], by actually checking
 * the shell's UID and whether an existing, already-authorized root interface
 * (e.g. SukiSU's su) grants access — never by assuming pairing implies root, and
 * never by requesting or exploiting anything to obtain root ourselves.
 */
class AdbRepository(private val context: Context) {

    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState

    private var kadb: Kadb? = null

    /** Last error, surfaced to the UI verbatim rather than replaced with a generic message. */
    var lastError: String? = null
        private set

    /**
     * Attempts mDNS discovery of the headset's `_adb-tls-pairing._tcp` and
     * `_adb-tls-connect._tcp` service records on the local network.
     *
     * Discovery can legitimately fail even on a correctly configured network
     * (some routers block multicast between clients on the same AP, "AP isolation").
     * When it does, the caller MUST fall back to asking the user for the IP address
     * directly — the ADB wireless protocol itself always requires a host and port,
     * mDNS is only a convenience for finding them automatically.
     */
    suspend fun discoverPairingEndpoint(): DiscoveredEndpoint? = withContext(Dispatchers.IO) {
        return@withContext try {
            MdnsDiscovery(context).discoverPairingService()
        } catch (e: Exception) {
            lastError = "mDNS discovery unavailable: ${e.message}"
            null
        }
    }

    suspend fun discoverConnectEndpoint(): DiscoveredEndpoint? = withContext(Dispatchers.IO) {
        return@withContext try {
            MdnsDiscovery(context).discoverConnectService()
        } catch (e: Exception) {
            lastError = "mDNS discovery unavailable: ${e.message}"
            null
        }
    }

    /**
     * Performs the wireless-debugging pairing handshake using the six-digit code
     * shown on the headset under Developer options > Wireless debugging > Pair
     * device with pairing code.
     *
     * This only establishes trust (exchanges and stores a key pair the headset will
     * recognize). A separate [connect] call is still required afterward, against the
     * headset's *connect* port (shown on the main Wireless debugging screen), which is
     * normally different from the pairing port.
     */
    suspend fun pair(host: String, port: Int, pairingCode: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            _connectionState.update { ConnectionState.PAIRING }
            try {
                Kadb.pair(host, port, pairingCode)
                _connectionState.update { ConnectionState.PAIRED_NOT_CONNECTED }
                Result.success(Unit)
            } catch (e: Exception) {
                lastError = describePairingFailure(e)
                _connectionState.update { ConnectionState.ERROR }
                Result.failure(e)
            }
        }

    suspend fun connect(host: String, port: Int): Result<Unit> = withContext(Dispatchers.IO) {
        _connectionState.update { ConnectionState.CONNECTING }
        try {
            kadb = Kadb.create(host, port)
            _connectionState.update { ConnectionState.CONNECTED }
            Result.success(Unit)
        } catch (e: Exception) {
            lastError = "Could not connect to $host:$port — ${e.message}. " +
                "Confirm Wireless debugging is still enabled and the headset " +
                "hasn't changed its connect port (it can change on Wi-Fi reconnect)."
            _connectionState.update { ConnectionState.CONNECTION_LOST }
            Result.failure(e)
        }
    }

    /**
     * Runs a shell command and returns (exitCode, combinedOutput). Never throws on a
     * non-zero exit code — callers MUST check [ShellResult.exitCode] themselves. A
     * non-zero exit code is treated as failure everywhere in this app; we do not
     * infer success from the absence of an exception.
     */
    suspend fun shell(command: String): ShellResult = withContext(Dispatchers.IO) {
        val session = kadb ?: return@withContext ShellResult(
            exitCode = -1,
            output = "",
            error = "Not connected to a device."
        )
        try {
            val response = session.shell(command)
            ShellResult(exitCode = response.exitCode, output = response.output, error = null)
        } catch (e: IOException) {
            _connectionState.update { ConnectionState.CONNECTION_LOST }
            ShellResult(exitCode = -1, output = "", error = "Connection lost: ${e.message}")
        }
    }

    fun disconnect() {
        try {
            kadb?.close()
        } catch (_: Exception) {
            // Best-effort close; nothing actionable for the user here.
        } finally {
            kadb = null
            _connectionState.update { ConnectionState.DISCONNECTED }
        }
    }

    private fun describePairingFailure(e: Exception): String = when {
        e.message?.contains("auth", ignoreCase = true) == true ->
            "Pairing rejected. Double-check the six-digit code — it refreshes " +
                "every time the headset's pairing dialog is reopened."
        e.message?.contains("timed out", ignoreCase = true) == true ||
            e.message?.contains("timeout", ignoreCase = true) == true ->
            "Pairing timed out. Confirm the headset and this device are on the " +
                "same Wi-Fi network and that the pairing port is still correct " +
                "(it changes each time the pairing dialog is opened)."
        else -> "Pairing failed: ${e.message ?: e.javaClass.simpleName}"
    }
}

data class ShellResult(val exitCode: Int, val output: String, val error: String?) {
    val succeeded: Boolean get() = error == null && exitCode == 0
}

data class DiscoveredEndpoint(val host: String, val port: Int)
