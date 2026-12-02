package com.universalremote.global.feature.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.universalremote.global.core.database.BrandEntity
import com.universalremote.global.core.database.SavedRemoteEntity
import com.universalremote.global.core.discovery.DiscoveredDevice
import com.universalremote.global.core.drivers.RemoteKey
import com.universalremote.global.feature.finder.SmartFinderSession

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    savedRemotes: List<SavedRemoteEntity>,
    hasIrBlaster: Boolean,
    onOpenRemote: (SavedRemoteEntity) -> Unit,
    onToggleFavorite: (SavedRemoteEntity) -> Unit,
    onAddDeviceClick: () -> Unit,
    onWifiDiscoverClick: () -> Unit,
    onOpenGuideClick: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Universal Remote — Global", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = onWifiDiscoverClick) {
                        Icon(Icons.Default.WifiFind, contentDescription = "Wi-Fi Discovery")
                    }
                    IconButton(onClick = onOpenGuideClick) {
                        Icon(Icons.Default.HelpOutline, contentDescription = "Beginner Guide")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddDeviceClick,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("إضافة جهاز / Add Device") }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hardware capability banner
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (hasIrBlaster) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        if (hasIrBlaster) Icons.Default.Sensors else Icons.Default.Wifi,
                        contentDescription = null
                    )
                    Text(
                        text = if (hasIrBlaster)
                            "مستشعر IR متوفر على هاتفك — يمكنك التحكم دون إنترنت، بجانب Wi-Fi وBluetooth."
                        else
                            "هاتفك لا يحتوي على IR Blaster — يمكنك التحكم عبر Wi-Fi للشاشات الذكية ورسيفرات Enigma2، أو عبر Bluetooth HID.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            if (savedRemotes.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "لا توجد أجهزة محفوظة بعد. اضغط على (إضافة جهاز) للبدء.",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(savedRemotes, key = { it.savedRemoteId }) { remote ->
                        ElevatedCard(
                            modifier = Modifier.fillMaxWidth().clickable { onOpenRemote(remote) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(remote.customName, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${remote.brandName} • ${remote.deviceCategory} • ${remote.transportType}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                IconButton(onClick = { onToggleFavorite(remote) }) {
                                    Icon(
                                        if (remote.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                                        contentDescription = "Favorite"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrandSelectionScreen(
    brands: List<BrandEntity>,
    selectedCategory: String,
    onCategoryChange: (String) -> Unit,
    onBrandSelected: (BrandEntity) -> Unit,
    onBack: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(brands, query, selectedCategory) {
        brands.filter { brand ->
            val matchesCat = brand.categoriesCsv.contains(selectedCategory, ignoreCase = true)
            val matchesQuery = query.isBlank() ||
                brand.nameEn.contains(query, ignoreCase = true) ||
                brand.nameAr.contains(query, ignoreCase = true)
            matchesCat && matchesQuery
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("اختر نوع الجهاز والماركة") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedCategory == "TV",
                    onClick = { onCategoryChange("TV") },
                    label = { Text("تلفزيون / TV") }
                )
                FilterChip(
                    selected = selectedCategory == "SATELLITE_RECEIVER",
                    onClick = { onCategoryChange("SATELLITE_RECEIVER") },
                    label = { Text("رسيفر / Receiver") }
                )
                FilterChip(
                    selected = selectedCategory == "ANDROID_TV",
                    onClick = { onCategoryChange("ANDROID_TV") },
                    label = { Text("Android TV") }
                )
            }

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("ابحث بالاسم (عربي أو إنجليزي)...") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Spacer(Modifier.height(10.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filtered, key = { it.brandId }) { brand ->
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth().clickable { onBrandSelected(brand) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(brand.nameEn, fontWeight = FontWeight.Bold)
                            Text(brand.nameAr, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartFinderWizardScreen(
    session: SmartFinderSession?,
    lastTestFeedback: String?,
    onSendTestKey: (RemoteKey) -> Unit,
    onConfirmWorks: (customName: String) -> Unit,
    onTryNext: () -> Unit,
    onBack: () -> Unit
) {
    val candidate = session?.currentCandidate
    var customName by remember(candidate) {
        mutableStateOf(candidate?.profile?.modelNumber ?: "My Device")
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Smart Device Finder — البحث الذكي") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (candidate == null) {
                Text("لم يتم العثور على أكواد مطابقة لهذا الجهاز في القاعدة المحلية. يمكنك تحديث قاعدة الأكواد عبر الإنترنت.")
                return@Column
            }

            Text(
                "الكود ${(session.currentIndex + 1)} من ${session.candidates.size}",
                style = MaterialTheme.typography.labelLarge
            )
            Text(candidate.profile.modelNumber, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "البروتوكول: ${candidate.profile.protocol} | حالة التحقق: ${candidate.profile.verificationLevel}",
                style = MaterialTheme.typography.bodySmall
            )

            if (candidate.isProtocolFallbackSuggestion) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                    Text(
                        "مقترح بديل متوافق مع نفس عائلة البروتوكول (غير مضمون حتى تؤكد استجابة جهازك).",
                        modifier = Modifier.padding(10.dp),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { onSendTestKey(RemoteKey.POWER) }) { Text("اختبار Power") }
                OutlinedButton(onClick = { onSendTestKey(RemoteKey.VOL_UP) }) { Text("اختبار الصوت +") }
                OutlinedButton(onClick = { onSendTestKey(RemoteKey.MUTE) }) { Text("كتم Mute") }
            }

            if (!lastTestFeedback.isNullOrBlank()) {
                Text(lastTestFeedback, style = MaterialTheme.typography.bodySmall)
            }

            OutlinedTextField(
                value = customName,
                onValueChange = { customName = it },
                label = { Text("اسم الجهاز عند الحفظ (مثلاً: تلفزيون الصالة)") },
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = { onConfirmWorks(customName.ifBlank { candidate.profile.modelNumber }) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("نعم، استجاب الجهاز (حفظ)")
                }
                if (session.hasNext) {
                    OutlinedButton(onClick = onTryNext, modifier = Modifier.weight(1f)) {
                        Text("لا، جرّب الكود التالي")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NetworkDiscoveryScreen(
    discoveredDevices: List<DiscoveredDevice>,
    isScanning: Boolean,
    onRescan: () -> Unit,
    onSelectDiscovered: (DiscoveredDevice) -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("اكتشاف أجهزة Wi-Fi على الشبكة") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }
                },
                actions = {
                    IconButton(onClick = onRescan) { Icon(Icons.Default.Refresh, "Rescan") }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            if (isScanning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text("جاري البحث عن شاشات Smart TV على شبكتك المحلية (mDNS / SSDP)...")
            }
            Spacer(Modifier.height(12.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(discoveredDevices, key = { it.id }) { dev ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth().clickable { onSelectDiscovered(dev) }) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(dev.displayName, fontWeight = FontWeight.Bold)
                            Text("${dev.manufacturerHint} • ${dev.hostAddress}:${dev.port} (${dev.detectedProtocolId})")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BeginnerGuideScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("دليل الاستخدام للمبتدئين") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("1. التحكم بالأشعة تحت الحمراء (IR):", fontWeight = FontWeight.Bold)
            Text("وجّه الجزء العلوي من هاتفك مباشرةً نحو التلفزيون أو الرسيفر (يعمل دون إنترنت بشرط وجود IR Blaster في الهاتف).")
            Text("2. البحث الذكي (Smart Device Finder):", fontWeight = FontWeight.Bold)
            Text("اختر نوع الجهاز والماركة، وجرّب زر Power أو الصوت. بمجرد استجابة الجهاز اضغط (حفظ) ليُضاف لشاشة الأجهزة المفضلة.")
            Text("3. التحكم عبر Wi-Fi للشاشات الذكية:", fontWeight = FontWeight.Bold)
            Text("تأكد من اتصال الهاتف والشاشة بنفس شبكة الواي فاي، ثم افتح شاشة الاكتشاف ووافق على طلب الإقران على شاشة التلفزيون.")
        }
    }
}
