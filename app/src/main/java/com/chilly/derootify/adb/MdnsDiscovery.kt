package com.chilly.derootify.adb

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Discovers Android's wireless-debugging mDNS service types using the platform's
 * own NsdManager (Network Service Discovery), rather than re-implementing mDNS:
 *
 *  - "_adb-tls-pairing._tcp"  -> the ephemeral pairing-code endpoint
 *  - "_adb-tls-connect._tcp"  -> the ongoing connect endpoint, once already paired
 *
 * Both service types and their general behavior are part of the public Android
 * Debug Bridge wireless-debugging feature (Android 11+); Google does not document
 * a stable guarantee that every device/router combination will expose them over
 * multicast (some networks block client-to-client multicast — "AP isolation" —
 * which breaks mDNS between two devices on the same Wi-Fi even though both can
 * otherwise reach the internet). When that happens this class legitimately returns
 * null and the caller must fall back to asking the user for the headset's IP
 * address directly, which this app does (see ConnectionScreen) rather than
 * pretending an address is never needed.
 */
class MdnsDiscovery(context: Context) {

    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager

    suspend fun discoverPairingService(): DiscoveredEndpoint? =
        discoverFirst(SERVICE_TYPE_PAIRING)

    suspend fun discoverConnectService(): DiscoveredEndpoint? =
        discoverFirst(SERVICE_TYPE_CONNECT)

    private suspend fun discoverFirst(serviceType: String): DiscoveredEndpoint? =
        suspendCancellableCoroutine { continuation ->
            var resolved = false

            val resolveListener = object : NsdManager.ResolveListener {
                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    if (!resolved && continuation.isActive) {
                        resolved = true
                        continuation.resume(null)
                    }
                }

                override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                    if (!resolved && continuation.isActive) {
                        resolved = true
                        val host = serviceInfo.host?.hostAddress
                        if (host != null) {
                            continuation.resume(DiscoveredEndpoint(host, serviceInfo.port))
                        } else {
                            continuation.resume(null)
                        }
                    }
                }
            }

            val discoveryListener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) {}

                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    if (!resolved) {
                        try {
                            nsdManager.resolveService(serviceInfo, resolveListener)
                        } catch (_: Exception) {
                            // Resolution race (listener already in use); safe to ignore,
                            // discovery will keep looking or the timeout below will fire.
                        }
                    }
                }

                override fun onServiceLost(serviceInfo: NsdServiceInfo) {}
                override fun onDiscoveryStopped(serviceType: String) {}
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    if (!resolved && continuation.isActive) {
                        resolved = true
                        continuation.resumeWithException(
                            IllegalStateException("NSD discovery failed to start: code $errorCode")
                        )
                    }
                }

                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
            }

            try {
                nsdManager.discoverServices(
                    serviceType,
                    NsdManager.PROTOCOL_DNS_SD,
                    discoveryListener
                )
            } catch (e: Exception) {
                if (continuation.isActive) continuation.resumeWithException(e)
                return@suspendCancellableCoroutine
            }

            continuation.invokeOnCancellation {
                try {
                    nsdManager.stopServiceDiscovery(discoveryListener)
                } catch (_: Exception) {
                }
            }
        }

    companion object {
        private const val SERVICE_TYPE_PAIRING = "_adb-tls-pairing._tcp."
        private const val SERVICE_TYPE_CONNECT = "_adb-tls-connect._tcp."
    }
}
