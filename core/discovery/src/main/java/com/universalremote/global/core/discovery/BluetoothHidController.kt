package com.universalremote.global.core.discovery

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import java.util.concurrent.Executors

/**
 * Manages Bluetooth HID Device profile (Android 9 / API 28+) so the phone can act
 * as a standard Bluetooth Remote / Keyboard for Android TV, Google TV, and compatible Smart TVs.
 */
class BluetoothHidController(private val context: Context) {

    private val bluetoothManager: BluetoothManager? =
        context.applicationContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private var hidDevice: BluetoothHidDevice? = null
    private var connectedHost: BluetoothDevice? = null

    fun isSupportedOnAndroidVersion(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && adapter != null

    fun isBluetoothEnabled(): Boolean = adapter?.isEnabled == true

    @SuppressLint("MissingPermission")
    fun getBondedDevices(): List<BluetoothDevice> =
        runCatching { adapter?.bondedDevices?.toList().orEmpty() }.getOrDefault(emptyList())

    @RequiresApi(Build.VERSION_CODES.P)
    @SuppressLint("MissingPermission")
    fun registerHidProfile(onReady: (Boolean) -> Unit) {
        val btAdapter = adapter ?: run {
            onReady(false)
            return
        }
        btAdapter.getProfileProxy(context.applicationContext, object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                if (profile != BluetoothProfile.HID_DEVICE) return
                val device = proxy as BluetoothHidDevice
                hidDevice = device
                val sdp = BluetoothHidDeviceAppSdpSettings(
                    "Universal Remote Global",
                    "Bluetooth Remote Control",
                    "UniversalRemote",
                    BluetoothHidDevice.SUBCLASS1_COMBO,
                    CONSUMER_AND_KEYBOARD_DESCRIPTOR
                )
                device.registerApp(sdp, null, null, Executors.newSingleThreadExecutor(), object : BluetoothHidDevice.Callback() {
                    override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
                        onReady(registered)
                    }

                    override fun onConnectionStateChanged(btDevice: BluetoothDevice?, state: Int) {
                        connectedHost = if (state == BluetoothProfile.STATE_CONNECTED) btDevice else null
                    }
                })
            }

            override fun onServiceDisconnected(profile: Int) {
                hidDevice = null
                connectedHost = null
            }
        }, BluetoothProfile.HID_DEVICE)
    }

    @RequiresApi(Build.VERSION_CODES.P)
    @SuppressLint("MissingPermission")
    fun connectToHost(macAddress: String): Boolean {
        val device = adapter?.getRemoteDevice(macAddress) ?: return false
        return hidDevice?.connect(device) == true
    }

    @RequiresApi(Build.VERSION_CODES.P)
    @SuppressLint("MissingPermission")
    fun sendKeyboardKey(hidUsageCode: Byte): Boolean {
        val host = connectedHost ?: return false
        val proxy = hidDevice ?: return false
        val keyDown = byteArrayOf(0x00, 0x00, hidUsageCode, 0x00, 0x00, 0x00, 0x00, 0x00)
        val keyUp = ByteArray(8)
        val sentDown = proxy.sendReport(host, REPORT_ID_KEYBOARD, keyDown)
        val sentUp = proxy.sendReport(host, REPORT_ID_KEYBOARD, keyUp)
        return sentDown && sentUp
    }

    companion object {
        private const val REPORT_ID_KEYBOARD = 1

        // Standard USB HID Keyboard descriptor (Report ID 1)
        val CONSUMER_AND_KEYBOARD_DESCRIPTOR = byteArrayOf(
            0x05, 0x01,       // Usage Page (Generic Desktop)
            0x09, 0x06,       // Usage (Keyboard)
            0xA1.toByte(), 0x01, // Collection (Application)
            0x85.toByte(), REPORT_ID_KEYBOARD.toByte(),
            0x05, 0x07,       // Usage Page (Key Codes)
            0x19, 0xE0.toByte(), 0x29, 0xE7.toByte(),
            0x15, 0x00, 0x25, 0x01,
            0x75, 0x01, 0x95.toByte(), 0x08, 0x81.toByte(), 0x02,
            0x95.toByte(), 0x01, 0x75, 0x08, 0x81.toByte(), 0x01,
            0x95.toByte(), 0x06, 0x75, 0x08,
            0x15, 0x00, 0x25, 0x65,
            0x05, 0x07, 0x19, 0x00, 0x29, 0x65, 0x81.toByte(), 0x00,
            0xC0.toByte()
        )
    }
}
