package com.universalremote.global.core.drivers

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * 1. Samsung Tizen Smart TV (2016+) Driver via Local WebSocket (Port 8001/8002).
 * Official JSON key payload format: ms.remote.control.
 */
class SamsungTizenWifiDriver(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()
) : RemoteDriver {

    override val driverId: String = "driver_wifi_samsung_tizen"
    override val transportType: TransportType = TransportType.WIFI
    override val supportedProtocolIds: Set<String> = setOf("SAMSUNG_TIZEN_WS")

    private val activeSockets = ConcurrentHashMap<String, WebSocket>()

    override fun isAvailableOnDevice(): Boolean = true

    override suspend fun connect(endpoint: TargetDeviceEndpoint): DriverResult = withContext(Dispatchers.IO) {
        val host = endpoint.hostAddress ?: return@withContext DriverResult.Error("Missing Samsung TV IP address.")
        val port = endpoint.port ?: 8001
        val scheme = if (port == 8002) "wss" else "ws"
        val appNameB64 = Base64.encodeToString("UniversalRemoteGlobal".toByteArray(), Base64.NO_WRAP)
        val tokenParam = endpoint.authToken?.let { "&token=$it" }.orEmpty()
        val url = "$scheme://$host:$port/api/v2/channels/samsung.remote.control?name=$appNameB64$tokenParam"

        val request = Request.Builder().url(url).build()
        val ws = httpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                activeSockets.remove(host)
            }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                activeSockets.remove(host)
            }
        })
        activeSockets[host] = ws
        DriverResult.Success
    }

    override suspend fun disconnect(endpoint: TargetDeviceEndpoint) {
        endpoint.hostAddress?.let { host ->
            activeSockets.remove(host)?.close(1000, "User disconnected")
        }
    }

    override suspend fun sendKey(endpoint: TargetDeviceEndpoint, payload: KeyPayload): DriverResult {
        val host = endpoint.hostAddress ?: return DriverResult.Error("Missing Samsung TV IP address.")
        val ws = activeSockets[host] ?: run {
            val conn = connect(endpoint)
            if (conn !is DriverResult.Success) return conn
            activeSockets[host] ?: return DriverResult.Error("Unable to open Samsung WebSocket.")
        }
        val keyCode = payload.networkCommand ?: mapSamsungKey(payload.key)
            ?: return DriverResult.Error("Unsupported Samsung Wi-Fi key: ${payload.key}")

        val json = """
            {"method":"ms.remote.control","params":{"Cmd":"Click","DataOfCmd":"$keyCode","Option":"false","TypeOfRemote":"SendRemoteKey"}}
        """.trimIndent()
        return if (ws.send(json)) DriverResult.Success else DriverResult.Error("Failed sending key to Samsung TV.")
    }

    private fun mapSamsungKey(key: RemoteKey): String? = when (key) {
        RemoteKey.POWER -> "KEY_POWER"
        RemoteKey.VOL_UP -> "KEY_VOLUP"
        RemoteKey.VOL_DOWN -> "KEY_VOLDOWN"
        RemoteKey.MUTE -> "KEY_MUTE"
        RemoteKey.CH_UP -> "KEY_CHUP"
        RemoteKey.CH_DOWN -> "KEY_CHDOWN"
        RemoteKey.DPAD_UP -> "KEY_UP"
        RemoteKey.DPAD_DOWN -> "KEY_DOWN"
        RemoteKey.DPAD_LEFT -> "KEY_LEFT"
        RemoteKey.DPAD_RIGHT -> "KEY_RIGHT"
        RemoteKey.OK -> "KEY_ENTER"
        RemoteKey.MENU -> "KEY_MENU"
        RemoteKey.HOME -> "KEY_HOME"
        RemoteKey.BACK -> "KEY_RETURN"
        RemoteKey.EXIT -> "KEY_EXIT"
        RemoteKey.INPUT_SOURCE -> "KEY_SOURCE"
        RemoteKey.PLAY -> "KEY_PLAY"
        RemoteKey.PAUSE -> "KEY_PAUSE"
        RemoteKey.STOP -> "KEY_STOP"
        RemoteKey.REWIND -> "KEY_REWIND"
        RemoteKey.FAST_FORWARD -> "KEY_FF"
        RemoteKey.INFO -> "KEY_INFO"
        RemoteKey.NUM_0 -> "KEY_0"
        RemoteKey.NUM_1 -> "KEY_1"
        RemoteKey.NUM_2 -> "KEY_2"
        RemoteKey.NUM_3 -> "KEY_3"
        RemoteKey.NUM_4 -> "KEY_4"
        RemoteKey.NUM_5 -> "KEY_5"
        RemoteKey.NUM_6 -> "KEY_6"
        RemoteKey.NUM_7 -> "KEY_7"
        RemoteKey.NUM_8 -> "KEY_8"
        RemoteKey.NUM_9 -> "KEY_9"
        else -> null
    }
}

/**
 * 2. LG webOS Smart TV Driver via SSAP WebSocket (Port 3000/3001).
 */
class LgWebOsWifiDriver(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .build()
) : RemoteDriver {

    override val driverId: String = "driver_wifi_lg_webos"
    override val transportType: TransportType = TransportType.WIFI
    override val supportedProtocolIds: Set<String> = setOf("LG_WEBOS_SSAP")

    private val sockets = ConcurrentHashMap<String, WebSocket>()

    override fun isAvailableOnDevice(): Boolean = true

    override suspend fun connect(endpoint: TargetDeviceEndpoint): DriverResult = withContext(Dispatchers.IO) {
        val host = endpoint.hostAddress ?: return@withContext DriverResult.Error("Missing LG TV IP address.")
        val port = endpoint.port ?: 3000
        val url = "ws://$host:$port"
        val ws = httpClient.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val clientKeyField = endpoint.authToken?.let { "\"client-key\":\"$it\"," }.orEmpty()
                val registerMsg = """
                    {"id":"register_0","type":"register","payload":{$clientKeyField"pairingType":"PROMPT","manifest":{"manifestVersion":1,"permissions":["CONTROL_AUDIO","CONTROL_POWER","CONTROL_INPUT_TV","CONTROL_INPUT_MEDIA_PLAYBACK"]}}}
                """.trimIndent()
                webSocket.send(registerMsg)
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                sockets.remove(host)
            }
        })
        sockets[host] = ws
        DriverResult.Success
    }

    override suspend fun disconnect(endpoint: TargetDeviceEndpoint) {
        endpoint.hostAddress?.let { sockets.remove(it)?.close(1000, "Closed") }
    }

    override suspend fun sendKey(endpoint: TargetDeviceEndpoint, payload: KeyPayload): DriverResult {
        val host = endpoint.hostAddress ?: return DriverResult.Error("Missing LG TV IP.")
        val ws = sockets[host] ?: run {
            connect(endpoint)
            sockets[host] ?: return DriverResult.Error("Not connected to LG TV.")
        }
        val uri = when (payload.key) {
            RemoteKey.POWER, RemoteKey.POWER_OFF -> "ssap://system/turnOff"
            RemoteKey.VOL_UP -> "ssap://audio/volumeUp"
            RemoteKey.VOL_DOWN -> "ssap://audio/volumeDown"
            RemoteKey.MUTE -> "ssap://audio/setMute"
            RemoteKey.CH_UP -> "ssap://tv/channelUp"
            RemoteKey.CH_DOWN -> "ssap://tv/channelDown"
            RemoteKey.PLAY -> "ssap://media.controls/play"
            RemoteKey.PAUSE -> "ssap://media.controls/pause"
            RemoteKey.STOP -> "ssap://media.controls/stop"
            RemoteKey.REWIND -> "ssap://media.controls/rewind"
            RemoteKey.FAST_FORWARD -> "ssap://media.controls/fastForward"
            else -> return DriverResult.Error("Key ${payload.key} requires LG pointer socket or IR fallback.")
        }
        val msg = """{"id":"cmd_${System.currentTimeMillis()}","type":"request","uri":"$uri"}"""
        return if (ws.send(msg)) DriverResult.Success else DriverResult.Error("Failed sending SSAP command.")
    }
}

/**
 * 3. Roku / TCL / Hisense Roku TV Driver via Official External Control Protocol (ECP HTTP :8060).
 */
class RokuEcpWifiDriver(
    private val httpClient: OkHttpClient = OkHttpClient.Builder().connectTimeout(3, TimeUnit.SECONDS).build()
) : RemoteDriver {

    override val driverId: String = "driver_wifi_roku_ecp"
    override val transportType: TransportType = TransportType.WIFI
    override val supportedProtocolIds: Set<String> = setOf("ROKU_ECP")

    override fun isAvailableOnDevice(): Boolean = true
    override suspend fun connect(endpoint: TargetDeviceEndpoint): DriverResult = DriverResult.Success
    override suspend fun disconnect(endpoint: TargetDeviceEndpoint) = Unit

    override suspend fun sendKey(endpoint: TargetDeviceEndpoint, payload: KeyPayload): DriverResult =
        withContext(Dispatchers.IO) {
            val host = endpoint.hostAddress ?: return@withContext DriverResult.Error("Missing Roku TV IP.")
            val port = endpoint.port ?: 8060
            val rokuKey = payload.networkCommand ?: mapRokuKey(payload.key)
                ?: return@withContext DriverResult.Error("Unsupported Roku ECP key: ${payload.key}")

            val request = Request.Builder()
                .url("http://$host:$port/keypress/$rokuKey")
                .post("".toRequestBody(null))
                .build()
            try {
                httpClient.newCall(request).execute().use { resp ->
                    if (resp.isSuccessful) DriverResult.Success
                    else DriverResult.Error("Roku ECP returned HTTP ${resp.code}")
                }
            } catch (e: Exception) {
                DriverResult.Error("Roku TV unreachable: ${e.message}", e)
            }
        }

    private fun mapRokuKey(key: RemoteKey): String? = when (key) {
        RemoteKey.POWER -> "PowerOff"
        RemoteKey.VOL_UP -> "VolumeUp"
        RemoteKey.VOL_DOWN -> "VolumeDown"
        RemoteKey.MUTE -> "VolumeMute"
        RemoteKey.CH_UP -> "ChannelUp"
        RemoteKey.CH_DOWN -> "ChannelDown"
        RemoteKey.DPAD_UP -> "Up"
        RemoteKey.DPAD_DOWN -> "Down"
        RemoteKey.DPAD_LEFT -> "Left"
        RemoteKey.DPAD_RIGHT -> "Right"
        RemoteKey.OK -> "Select"
        RemoteKey.HOME -> "Home"
        RemoteKey.BACK -> "Back"
        RemoteKey.INFO -> "Info"
        RemoteKey.PLAY, RemoteKey.PAUSE, RemoteKey.PLAY_PAUSE -> "Play"
        RemoteKey.REWIND -> "Rev"
        RemoteKey.FAST_FORWARD -> "Fwd"
        else -> null
    }
}

/**
 * 4. Enigma2 Linux Satellite Receivers (Dreambox, Vu+, Octagon, Zgemma) via OpenWebif HTTP API.
 */
class Enigma2OpenWebifDriver(
    private val httpClient: OkHttpClient = OkHttpClient.Builder().connectTimeout(3, TimeUnit.SECONDS).build()
) : RemoteDriver {

    override val driverId: String = "driver_wifi_enigma2_openwebif"
    override val transportType: TransportType = TransportType.WIFI
    override val supportedProtocolIds: Set<String> = setOf("ENIGMA2_OPENWEBIF")

    override fun isAvailableOnDevice(): Boolean = true
    override suspend fun connect(endpoint: TargetDeviceEndpoint): DriverResult = DriverResult.Success
    override suspend fun disconnect(endpoint: TargetDeviceEndpoint) = Unit

    override suspend fun sendKey(endpoint: TargetDeviceEndpoint, payload: KeyPayload): DriverResult =
        withContext(Dispatchers.IO) {
            val host = endpoint.hostAddress ?: return@withContext DriverResult.Error("Missing Enigma2 Receiver IP.")
            val port = endpoint.port ?: 80
            val code = payload.networkCommand
                ?: return@withContext DriverResult.Error("No Enigma2 command code for ${payload.key}")

            val request = Request.Builder()
                .url("http://$host:$port/web/remotecontrol?command=$code")
                .get()
                .build()
            try {
                httpClient.newCall(request).execute().use { resp ->
                    if (resp.isSuccessful) DriverResult.Success
                    else DriverResult.Error("OpenWebif HTTP ${resp.code}")
                }
            } catch (e: Exception) {
                DriverResult.Error("Enigma2 receiver unreachable: ${e.message}", e)
            }
        }
}

/**
 * 5. Sony Bravia Smart TV Driver via Official IRCC-IP SOAP endpoint (/sony/IRCC).
 */
class SonyBraviaIrccDriver(
    private val httpClient: OkHttpClient = OkHttpClient.Builder().connectTimeout(3, TimeUnit.SECONDS).build()
) : RemoteDriver {

    override val driverId: String = "driver_wifi_sony_bravia"
    override val transportType: TransportType = TransportType.WIFI
    override val supportedProtocolIds: Set<String> = setOf("SONY_BRAVIA_IRCC")

    override fun isAvailableOnDevice(): Boolean = true
    override suspend fun connect(endpoint: TargetDeviceEndpoint): DriverResult {
        return if (endpoint.authToken.isNullOrBlank()) {
            DriverResult.PairingRequired("Enable IP Control (Pre-Shared Key) in Sony Bravia Network Settings and enter PSK.")
        } else {
            DriverResult.Success
        }
    }
    override suspend fun disconnect(endpoint: TargetDeviceEndpoint) = Unit

    override suspend fun sendKey(endpoint: TargetDeviceEndpoint, payload: KeyPayload): DriverResult =
        withContext(Dispatchers.IO) {
            val host = endpoint.hostAddress ?: return@withContext DriverResult.Error("Missing Sony Bravia IP.")
            val psk = endpoint.authToken ?: return@withContext DriverResult.PairingRequired("Pre-Shared Key (PSK) required.")
            val irccCode = payload.networkCommand
                ?: return@withContext DriverResult.Error("No Sony IRCC code for ${payload.key}")

            val soapBody = """
                <?xml version="1.0"?>
                <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
                  <s:Body><u:X_SendIRCC xmlns:u="urn:schemas-sony-com:service:IRCC:1"><IRCCCode>$irccCode</IRCCCode></u:X_SendIRCC></s:Body>
                </s:Envelope>
            """.trimIndent()

            val request = Request.Builder()
                .url("http://$host/sony/IRCC")
                .addHeader("X-Auth-PSK", psk)
                .addHeader("SOAPACTION", "\"urn:schemas-sony-com:service:IRCC:1#X_SendIRCC\"")
                .post(soapBody.toRequestBody("text/xml; charset=utf-8".toMediaType()))
                .build()
            try {
                httpClient.newCall(request).execute().use { resp ->
                    if (resp.isSuccessful) DriverResult.Success
                    else DriverResult.Error("Sony Bravia IRCC HTTP ${resp.code}")
                }
            } catch (e: Exception) {
                DriverResult.Error("Sony Bravia unreachable: ${e.message}", e)
            }
        }
}
