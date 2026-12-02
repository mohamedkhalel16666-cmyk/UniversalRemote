package com.universalremote.global

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.lifecycle.lifecycleScope
import com.universalremote.global.core.database.*
import com.universalremote.global.core.discovery.DiscoveredDevice
import com.universalremote.global.core.discovery.LocalNetworkDiscoveryManager
import com.universalremote.global.core.drivers.*
import com.universalremote.global.core.ir.AndroidConsumerIrTransmitter
import com.universalremote.global.feature.finder.SmartDeviceFinderEngine
import com.universalremote.global.feature.finder.SmartDeviceFinderEngine.Companion.toKeyPayload
import com.universalremote.global.feature.finder.SmartFinderSession
import com.universalremote.global.feature.ui.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.UUID

private enum class ScreenRoute { HOME, CATALOG, FINDER, REMOTE, DISCOVERY, GUIDE }

class MainActivity : ComponentActivity() {

    private lateinit var database: UniversalRemoteDatabase
    private lateinit var irTransmitter: AndroidConsumerIrTransmitter
    private lateinit var driverRegistry: DriverRegistry
    private lateinit var finderEngine: SmartDeviceFinderEngine
    private lateinit var discoveryManager: LocalNetworkDiscoveryManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        database = UniversalRemoteDatabase.create(this)
        irTransmitter = AndroidConsumerIrTransmitter(this)
        driverRegistry = DriverRegistry().apply {
            register(IrRemoteDriver(irTransmitter))
            register(SamsungTizenWifiDriver())
            register(LgWebOsWifiDriver())
            register(RokuEcpWifiDriver())
            register(Enigma2OpenWebifDriver())
            register(SonyBraviaIrccDriver())
        }
        finderEngine = SmartDeviceFinderEngine(database.deviceProfileDao(), driverRegistry)
        discoveryManager = LocalNetworkDiscoveryManager(this)

        // Seed bundled verified codepack offline on startup
        lifecycleScope.launch {
            OtaCodepackSyncManager(this@MainActivity, database).importBundledSeed()
        }

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                UniversalRemoteRoot()
            }
        }
    }

    @Composable
    private fun UniversalRemoteRoot() {
        val scope = rememberCoroutineScope()
        var currentScreen by remember { mutableStateOf(ScreenRoute.HOME) }
        var selectedCategory by remember { mutableStateOf("TV") }
        var activeRemote by remember { mutableStateOf<SavedRemoteEntity?>(null) }
        var finderSession by remember { mutableStateOf<SmartFinderSession?>(null) }
        var feedbackMsg by remember { mutableStateOf<String?>(null) }

        val savedRemotes by database.savedRemoteDao().observeSavedRemotes().collectAsState(initial = emptyList())
        val allBrands by database.brandDao().observeAllBrands().collectAsState(initial = emptyList())

        var discovered by remember { mutableStateOf<List<DiscoveredDevice>>(emptyList()) }
        var isScanning by remember { mutableStateOf(false) }
        var scanJob by remember { mutableStateOf<Job?>(null) }

        fun startNetworkScan() {
            scanJob?.cancel()
            discovered = emptyList()
            isScanning = true
            scanJob = scope.launch {
                discoveryManager.discoverSmartDevices().collect { dev ->
                    discovered = (discovered + dev).distinctBy { it.id }
                }
                isScanning = false
            }
        }

        when (currentScreen) {
            ScreenRoute.HOME -> HomeScreen(
                savedRemotes = savedRemotes,
                hasIrBlaster = irTransmitter.hasIrEmitter(),
                onOpenRemote = { remote ->
                    activeRemote = remote
                    feedbackMsg = null
                    currentScreen = ScreenRoute.REMOTE
                },
                onToggleFavorite = { remote ->
                    scope.launch { database.savedRemoteDao().setFavorite(remote.savedRemoteId, !remote.isFavorite) }
                },
                onAddDeviceClick = { currentScreen = ScreenRoute.CATALOG },
                onWifiDiscoverClick = {
                    currentScreen = ScreenRoute.DISCOVERY
                    startNetworkScan()
                },
                onOpenGuideClick = { currentScreen = ScreenRoute.GUIDE }
            )

            ScreenRoute.CATALOG -> BrandSelectionScreen(
                brands = allBrands,
                selectedCategory = selectedCategory,
                onCategoryChange = { selectedCategory = it },
                onBrandSelected = { brand ->
                    scope.launch {
                        finderSession = finderEngine.startSession(brand.brandId, selectedCategory)
                        feedbackMsg = null
                        currentScreen = ScreenRoute.FINDER
                    }
                },
                onBack = { currentScreen = ScreenRoute.HOME }
            )

            ScreenRoute.FINDER -> SmartFinderWizardScreen(
                session = finderSession,
                lastTestFeedback = feedbackMsg,
                onSendTestKey = { key ->
                    val candidate = finderSession?.currentCandidate ?: return@SmartFinderWizardScreen
                    scope.launch {
                        val res = finderEngine.testKeyOnCandidate(candidate, key)
                        feedbackMsg = when (res) {
                            is DriverResult.Success -> "تم إرسال إشارة ${key.name} بنجاح"
                            is DriverResult.HardwareUnavailable -> res.message
                            is DriverResult.PairingRequired -> res.instructions
                            is DriverResult.Error -> "خطأ: ${res.message}"
                        }
                    }
                },
                onConfirmWorks = { customName ->
                    val candidate = finderSession?.currentCandidate ?: return@SmartFinderWizardScreen
                    scope.launch {
                        val now = System.currentTimeMillis()
                        val saved = SavedRemoteEntity(
                            savedRemoteId = UUID.randomUUID().toString(),
                            customName = customName,
                            profileId = candidate.profile.profileId,
                            brandName = candidate.profile.brandId.uppercase(),
                            deviceCategory = candidate.profile.deviceCategory,
                            transportType = candidate.profile.transportType,
                            isFavorite = true,
                            createdAtEpochMs = now,
                            lastUsedAtEpochMs = now
                        )
                        database.savedRemoteDao().saveRemote(saved)
                        activeRemote = saved
                        currentScreen = ScreenRoute.REMOTE
                    }
                },
                onTryNext = {
                    finderSession = finderSession?.let { finderEngine.nextCandidate(it) }
                    feedbackMsg = null
                },
                onBack = { currentScreen = ScreenRoute.CATALOG }
            )

            ScreenRoute.REMOTE -> {
                val remote = activeRemote ?: run {
                    currentScreen = ScreenRoute.HOME
                    return
                }
                val categoryEnum = runCatching { DeviceCategory.valueOf(remote.deviceCategory) }
                    .getOrDefault(DeviceCategory.TV)
                RemoteControlScreen(
                    deviceTitle = remote.customName,
                    category = categoryEnum,
                    transportLabel = "${remote.brandName} • ${remote.transportType}",
                    hasIrBlaster = irTransmitter.hasIrEmitter(),
                    statusMessage = feedbackMsg,
                    onKeyPress = { key ->
                        scope.launch {
                            val transport = runCatching { TransportType.valueOf(remote.transportType) }
                                .getOrDefault(TransportType.IR)
                            val keyEntity = database.deviceProfileDao().getKey(remote.profileId, key.name)
                            val profile = database.deviceProfileDao()
                                .searchByModel("")
                                .firstOrNull { it.profileId == remote.profileId }

                            val protocolId = profile?.protocol ?: remote.profileId
                            val driver = driverRegistry.resolve(transport, protocolId)
                            if (driver == null) {
                                feedbackMsg = "لا يوجد Driver مسجل لهذا البروتوكول ($protocolId)"
                                return@launch
                            }
                            val endpoint = TargetDeviceEndpoint(
                                profileId = remote.profileId,
                                transportType = transport,
                                protocolId = protocolId,
                                hostAddress = remote.hostIp,
                                port = remote.port
                            )
                            val payload = if (keyEntity != null && profile != null) {
                                keyEntity.toKeyPayload(profile, key)
                            } else {
                                KeyPayload(key = key)
                            }
                            val res = driver.sendKey(endpoint, payload)
                            feedbackMsg = when (res) {
                                is DriverResult.Success -> "تم إرسال ${key.name}"
                                is DriverResult.HardwareUnavailable -> res.message
                                is DriverResult.PairingRequired -> res.instructions
                                is DriverResult.Error -> res.message
                            }
                            database.savedRemoteDao().touchLastUsed(remote.savedRemoteId, System.currentTimeMillis())
                        }
                    },
                    onBack = { currentScreen = ScreenRoute.HOME }
                )
            }

            ScreenRoute.DISCOVERY -> NetworkDiscoveryScreen(
                discoveredDevices = discovered,
                isScanning = isScanning,
                onRescan = { startNetworkScan() },
                onSelectDiscovered = { dev ->
                    scope.launch {
                        val now = System.currentTimeMillis()
                        val saved = SavedRemoteEntity(
                            savedRemoteId = UUID.randomUUID().toString(),
                            customName = dev.displayName,
                            profileId = dev.detectedProtocolId,
                            brandName = dev.manufacturerHint,
                            deviceCategory = "TV",
                            transportType = TransportType.WIFI.name,
                            hostIp = dev.hostAddress,
                            port = dev.port,
                            isFavorite = true,
                            createdAtEpochMs = now,
                            lastUsedAtEpochMs = now
                        )
                        database.savedRemoteDao().saveRemote(saved)
                        activeRemote = saved
                        currentScreen = ScreenRoute.REMOTE
                    }
                },
                onBack = {
                    scanJob?.cancel()
                    currentScreen = ScreenRoute.HOME
                }
            )

            ScreenRoute.GUIDE -> BeginnerGuideScreen(onBack = { currentScreen = ScreenRoute.HOME })
        }
    }
}
