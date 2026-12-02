package com.universalremote.global.core.discovery

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import com.universalremote.global.core.drivers.TransportType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.merge
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

/**
 * Discovers Smart TVs and Enigma2 receivers on the local Wi-Fi network using:
 * 1. Android NSD (mDNS) for Android TV / Google TV / Samsung services.
 * 2. UDP Multicast SSDP (UPnP M-SEARCH) for Roku, LG webOS, Samsung Tizen, Sony Bravia.
 */
class LocalNetworkDiscoveryManager(private val context: Context) {

    fun discoverSmartDevices(ssdpTimeoutMs: Int = 3500): Flow<DiscoveredDevice> {
        return merge(
            discoverViaMdns("_androidtvremote2._tcp.", "ANDROID_TV_V2", "Android TV / Google TV"),
            discoverViaMdns("_googlecast._tcp.", "ANDROID_TV_V2", "Google TV / Chromecast"),
            discoverViaSsdp(ssdpTimeoutMs)
        )
    }

    private fun discoverViaMdns(
        serviceType: String,
        protocolId: String,
        manufacturerHint: String
    ): Flow<DiscoveredDevice> = callbackFlow {
        val nsdManager = context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
        if (nsdManager == null) {
            close()
            return@callbackFlow
        }

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) = Unit
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                @Suppress("DEPRECATION")
                nsdManager.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = Unit
                    override fun onServiceResolved(resolved: NsdServiceInfo) {
                        @Suppress("DEPRECATION")
                        val host = resolved.host?.hostAddress ?: return
                        trySend(
                            DiscoveredDevice(
                                id = "mdns_${host}_${resolved.port}",
                                displayName = resolved.serviceName,
                                hostAddress = host,
                                port = resolved.port,
                                transportType = TransportType.WIFI,
                                detectedProtocolId = protocolId,
                                manufacturerHint = manufacturerHint,
                                discoverySource = "mDNS"
                            )
                        )
                    }
                })
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                close()
            }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
        }

        runCatching {
            nsdManager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener)
        }

        awaitClose {
            runCatching { nsdManager.stopServiceDiscovery(listener) }
        }
    }

    private fun discoverViaSsdp(timeoutMs: Int): Flow<DiscoveredDevice> = flow {
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val multicastLock = wifiManager?.createMulticastLock("universal_remote_ssdp")?.apply {
            setReferenceCounted(true)
            acquire()
        }

        val seenIps = HashSet<String>()
val mSearchQuery = buildString {
         append("M-SEARCH * HTTP/1.1\r\n")
         append("HOST: 239.255.255.250:1900\r\n")
         append("MAN: \"ssdp:discover\"\r\n")
         append("MX: 2\r\n")
         append("ST: ssdp:all\r\n\r\n")
     }.toByteArray(Charsets.UTF_8)
        append("M-SEARCH * HTTP/1.1
")
            append("HOST: 239.255.255.250:1900
")
            append("MAN: "ssdp:discover"
")
            append("MX: 2
")
            append("ST: ssdp:all

")
        }.toByteArray(Charsets.UTF_8)

        var socket: DatagramSocket? = null
        try {
            socket = DatagramSocket().apply {
                soTimeout = 800
                reuseAddress = true
            }
            val group = InetAddress.getByName("239.255.255.250")
            socket.send(DatagramPacket(mSearchQuery, mSearchQuery.size, group, 1900))

            val endTime = System.currentTimeMillis() + timeoutMs
            val buffer = ByteArray(2048)

            while (System.currentTimeMillis() < endTime) {
                try {
                    val packet = DatagramPacket(buffer, buffer.size)
                    socket.receive(packet)
                    val ip = packet.address.hostAddress ?: continue
                    val response = String(packet.data, 0, packet.length, Charsets.UTF_8)
                    val classified = classifySsdpResponse(ip, response) ?: continue
                    if (seenIps.add("${classified.hostAddress}_${classified.detectedProtocolId}")) {
                        emit(classified)
                    }
                } catch (_: SocketTimeoutException) {
                    // Continue until total discovery window expires
                }
            }
        } catch (_: Exception) {
            // Local network unavailable or blocked
        } finally {
            runCatching { socket?.close() }
            runCatching { if (multicastLock?.isHeld == true) multicastLock.release() }
        }
    }.flowOn(Dispatchers.IO)

    private fun classifySsdpResponse(ip: String, raw: String): DiscoveredDevice? {
        val upper = raw.uppercase()
        return when {
            upper.contains("ROKU:ECP") || upper.contains("ROKU") -> DiscoveredDevice(
                id = "ssdp_roku_$ip",
                displayName = "Roku / Smart TV ($ip)",
                hostAddress = ip,
                port = 8060,
                transportType = TransportType.WIFI,
                detectedProtocolId = "ROKU_ECP",
                manufacturerHint = "Roku / TCL / Hisense",
                discoverySource = "SSDP"
            )
            upper.contains("WEBOS") || upper.contains("LGE") -> DiscoveredDevice(
                id = "ssdp_lg_$ip",
                displayName = "LG webOS Smart TV ($ip)",
                hostAddress = ip,
                port = 3000,
                transportType = TransportType.WIFI,
                detectedProtocolId = "LG_WEBOS_SSAP",
                manufacturerHint = "LG",
                discoverySource = "SSDP"
            )
            upper.contains("SAMSUNG") -> DiscoveredDevice(
                id = "ssdp_samsung_$ip",
                displayName = "Samsung Smart TV ($ip)",
                hostAddress = ip,
                port = 8002,
                transportType = TransportType.WIFI,
                detectedProtocolId = "SAMSUNG_TIZEN_WS",
                manufacturerHint = "Samsung",
                discoverySource = "SSDP"
            )
            upper.contains("BRAVIA") || upper.contains("SONY") -> DiscoveredDevice(
                id = "ssdp_sony_$ip",
                displayName = "Sony Bravia TV ($ip)",
                hostAddress = ip,
                port = 80,
                transportType = TransportType.WIFI,
                detectedProtocolId = "SONY_BRAVIA_IRCC",
                manufacturerHint = "Sony",
                discoverySource = "SSDP"
            )
            else -> null
        }
    }
}
