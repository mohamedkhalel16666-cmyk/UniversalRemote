package com.universalremote.global.feature.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.universalremote.global.core.drivers.DeviceCategory
import com.universalremote.global.core.drivers.RemoteKey

/**
 * Ergonomic realistic remote control UI supporting both TV/Display mode
 * and Satellite Receiver mode (SAT, EPG, INFO, FAV, Recall, Audio, Sub, Color buttons).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteControlScreen(
    deviceTitle: String,
    category: DeviceCategory,
    transportLabel: String,
    hasIrBlaster: Boolean,
    statusMessage: String?,
    onKeyPress: (RemoteKey) -> Unit,
    onBack: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var showKeypad by remember { mutableStateOf(false) }

    fun press(key: RemoteKey) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onKeyPress(key)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(deviceTitle, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(transportLabel, style = MaterialTheme.typography.labelSmall)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!hasIrBlaster && transportLabel.contains("IR", ignoreCase = true)) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Text(
                        text = "تنبيه: هاتفك لا يحتوي على مستشعر الأشعة تحت الحمراء (IR Blaster). يمكنك استخدام وضع Wi-Fi أو Bluetooth مع الأجهزة المدعومة.",
                        modifier = Modifier.padding(12.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                AssistChip(onClick = {}, label = { Text(statusMessage) })
            }

            // Top Row: Power, Source, Mute
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                FilledIconButton(
                    onClick = { press(RemoteKey.POWER) },
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFFD32F2F)),
                    modifier = Modifier.size(60.dp)
                ) {
                    Icon(Icons.Default.PowerSettingsNew, contentDescription = "Power", tint = Color.White)
                }
                FilledTonalButton(onClick = { press(RemoteKey.INPUT_SOURCE) }) {
                    Text("SOURCE")
                }
                FilledTonalIconButton(
                    onClick = { press(RemoteKey.MUTE) },
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = "Mute")
                }
            }

            // Volume & Channel Rockers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                RockerControl(
                    label = "VOL",
                    onUp = { press(RemoteKey.VOL_UP) },
                    onDown = { press(RemoteKey.VOL_DOWN) }
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(onClick = { press(RemoteKey.HOME) }) { Text("HOME") }
                    FilledTonalButton(onClick = { press(RemoteKey.MENU) }) { Text("MENU") }
                    OutlinedButton(onClick = { showKeypad = !showKeypad }) {
                        Text(if (showKeypad) "D-PAD" else "123")
                    }
                }

                RockerControl(
                    label = "CH",
                    onUp = { press(RemoteKey.CH_UP) },
                    onDown = { press(RemoteKey.CH_DOWN) }
                )
            }

            // Toggle between D-Pad and 0-9 Numeric Keypad
            if (showKeypad) {
                NumericKeypad(onDigit = { press(it) })
            } else {
                DpadControl(
                    onUp = { press(RemoteKey.DPAD_UP) },
                    onDown = { press(RemoteKey.DPAD_DOWN) },
                    onLeft = { press(RemoteKey.DPAD_LEFT) },
                    onRight = { press(RemoteKey.DPAD_RIGHT) },
                    onOk = { press(RemoteKey.OK) }
                )
            }

            // Back / Exit / Info Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                OutlinedButton(onClick = { press(RemoteKey.BACK) }) { Text("BACK") }
                OutlinedButton(onClick = { press(RemoteKey.INFO) }) { Text("INFO") }
                OutlinedButton(onClick = { press(RemoteKey.EXIT) }) { Text("EXIT") }
            }

            // Media Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                IconButton(onClick = { press(RemoteKey.REWIND) }) { Icon(Icons.Default.FastRewind, "Rewind") }
                IconButton(onClick = { press(RemoteKey.PLAY) }) { Icon(Icons.Default.PlayArrow, "Play") }
                IconButton(onClick = { press(RemoteKey.PAUSE) }) { Icon(Icons.Default.Pause, "Pause") }
                IconButton(onClick = { press(RemoteKey.STOP) }) { Icon(Icons.Default.Stop, "Stop") }
                IconButton(onClick = { press(RemoteKey.FAST_FORWARD) }) { Icon(Icons.Default.FastForward, "FF") }
            }

            // Satellite Receiver Dedicated Section
            if (category == DeviceCategory.SATELLITE_RECEIVER || category == DeviceCategory.IPTV_BOX) {
                HorizontalDivider()
                Text("أزرار الرسيفر / Receiver Controls", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    SmallRemoteChip("SAT") { press(RemoteKey.SAT) }
                    SmallRemoteChip("EPG") { press(RemoteKey.EPG) }
                    SmallRemoteChip("FAV") { press(RemoteKey.FAV) }
                    SmallRemoteChip("RECALL") { press(RemoteKey.RECALL) }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    SmallRemoteChip("AUDIO") { press(RemoteKey.AUDIO) }
                    SmallRemoteChip("SUB") { press(RemoteKey.SUBTITLE) }
                    SmallRemoteChip("TV/RAD") { press(RemoteKey.TV_RADIO) }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ColorDotButton(Color(0xFFE53935)) { press(RemoteKey.RED) }
                    ColorDotButton(Color(0xFF43A047)) { press(RemoteKey.GREEN) }
                    ColorDotButton(Color(0xFFFDD835)) { press(RemoteKey.YELLOW) }
                    ColorDotButton(Color(0xFF1E88E5)) { press(RemoteKey.BLUE) }
                }
            }
        }
    }
}

@Composable
private fun RockerControl(label: String, onUp: () -> Unit, onDown: () -> Unit) {
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(28.dp))
            .padding(vertical = 8.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        IconButton(onClick = onUp) { Icon(Icons.Default.KeyboardArrowUp, contentDescription = "$label Up") }
        Text(label, fontWeight = FontWeight.Bold)
        IconButton(onClick = onDown) { Icon(Icons.Default.KeyboardArrowDown, contentDescription = "$label Down") }
    }
}

@Composable
private fun DpadControl(
    onUp: () -> Unit,
    onDown: () -> Unit,
    onLeft: () -> Unit,
    onRight: () -> Unit,
    onOk: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FilledTonalIconButton(onClick = onUp, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Up")
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FilledTonalIconButton(onClick = onLeft, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Left")
            }
            Button(onClick = onOk, shape = CircleShape, modifier = Modifier.size(72.dp)) {
                Text("OK", fontWeight = FontWeight.Bold)
            }
            FilledTonalIconButton(onClick = onRight, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Right")
            }
        }
        FilledTonalIconButton(onClick = onDown, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Down")
        }
    }
}

@Composable
private fun NumericKeypad(onDigit: (RemoteKey) -> Unit) {
    val rows = listOf(
        listOf(RemoteKey.NUM_1 to "1", RemoteKey.NUM_2 to "2", RemoteKey.NUM_3 to "3"),
        listOf(RemoteKey.NUM_4 to "4", RemoteKey.NUM_5 to "5", RemoteKey.NUM_6 to "6"),
        listOf(RemoteKey.NUM_7 to "7", RemoteKey.NUM_8 to "8", RemoteKey.NUM_9 to "9"),
        listOf(RemoteKey.NUM_0 to "0")
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { (key, label) ->
                    FilledTonalButton(onClick = { onDigit(key) }, modifier = Modifier.width(76.dp)) {
                        Text(label, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallRemoteChip(text: String, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
        Text(text, fontSize = 12.sp)
    }
}

@Composable
private fun ColorDotButton(color: Color, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = color),
        shape = CircleShape,
        modifier = Modifier.size(width = 52.dp, height = 30.dp),
        contentPadding = PaddingValues(0.dp)
    ) {}
}
