package com.dps.droidpadmacos.ui.screens

import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.dps.droidpadmacos.R
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dps.droidpadmacos.bluetooth.BluetoothHidService.ConnectionState
import com.dps.droidpadmacos.data.ConnectedDevice
import kotlinx.coroutines.delay

private val panel = Color(0xFF10272A)
private val panelText = Color(0xFFF3FAF3)
private val panelMuted = Color(0xFFBDCECA)
private val mint = Color(0xFFA8F0C7)

@Composable
fun ConnectionScreen(
    state: ConnectionState, devices: List<ConnectedDevice>, hasAdapter: Boolean,
    bluetoothOn: Boolean, hasAccess: Boolean, settingsNeeded: Boolean,
    phoneName: String, visibleUntil: Long, feedback: String?,
    onPair: () -> Unit, onReconnect: (String) -> Unit, onExpire: () -> Unit,
    onStopPairing: () -> Unit, onOpenTrackpad: () -> Unit, onDisconnect: () -> Unit, onSettings: () -> Unit
) {
    var remaining by remember(visibleUntil) { mutableIntStateOf(secondsLeft(visibleUntil)) }
    val expire by rememberUpdatedState(onExpire)
    LaunchedEffect(visibleUntil) {
        if (visibleUntil > 0) {
            while (remaining > 0) {
                delay(1000)
                remaining = secondsLeft(visibleUntil)
            }
            expire()
        }
    }
    val connected = state as? ConnectionState.Connected
    val busy = state == ConnectionState.Connecting || state == ConnectionState.Registering
    val waiting = remaining > 0 && connected == null && state !is ConnectionState.Error
    val name = phoneName.takeIf { it.isNotBlank() }
    var showGuide by rememberSaveable { mutableStateOf(false) }

    val recent = devices.firstOrNull()
    val readyOnMac = waiting && state == ConnectionState.Registered
    val canReconnect = recent != null && !waiting && !busy && state !is ConnectionState.Error && connected == null
    val title = when {
        !hasAdapter -> "Bluetooth unavailable"
        connected != null -> "Trackpad ready"
        state == ConnectionState.Connecting -> "Connecting…"
        state is ConnectionState.Error -> "Connection interrupted"
        readyOnMac -> "Choose this phone"
        busy || waiting -> "Starting Bluetooth…"
        settingsNeeded -> "Allow nearby devices"
        canReconnect -> recent?.name?.ifBlank { "Your Mac" } ?: "Your Mac"
        else -> "Pair your Mac"
    }
    val body = when {
        !hasAdapter -> "This phone needs Bluetooth hardware to pair."
        connected != null -> connected.deviceName.ifBlank { "Connected Mac" }
        state is ConnectionState.Error -> state.message
        readyOnMac -> "On your Mac, open System Settings → Bluetooth."
        busy || waiting -> "Keep your Mac nearby."
        settingsNeeded -> "Open Permissions and allow Nearby devices."
        hasAccess && !bluetoothOn -> "Allow Android to turn on Bluetooth."
        canReconnect -> "Last connected Mac"
        else -> "Your phone becomes a wireless trackpad."
    }
    val buttonText = when {
        connected != null -> "Open trackpad"
        settingsNeeded -> "Open app settings"
        canReconnect -> "Reconnect"
        state is ConnectionState.Error -> "Try pairing again"
        else -> "Pair with Mac"
    }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Rounded.TouchApp, null, tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(9.dp).size(22.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("DroidPad", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f))
                    IconButton(onClick = onSettings) { Icon(Icons.Rounded.Settings, "Settings") }
                }
                Spacer(Modifier.height(18.dp))
                Surface(color = panel, shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
                    Column {
                        Image(painterResource(if (readyOnMac) R.drawable.droidpad_mac_connect else R.drawable.pair_mac_illustration),
                            null, modifier = Modifier.fillMaxWidth().aspectRatio(3f), contentScale = ContentScale.Fit)
                        Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 20.dp, bottom = 20.dp)) {
                            Text(title, color = panelText, style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite })
                            Spacer(Modifier.height(5.dp))
                            Text(body, color = panelMuted, style = MaterialTheme.typography.bodyMedium)
                            if (readyOnMac) {
                                Spacer(Modifier.height(14.dp))
                                Surface(color = Color(0xFF244448), shape = RoundedCornerShape(12.dp)) {
                                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Bluetooth, null, tint = mint)
                                        Spacer(Modifier.width(8.dp))
                                        Text(name ?: "Your phone’s Bluetooth name", Modifier.weight(1f),
                                            color = panelText, fontWeight = FontWeight.SemiBold)
                                        Text("Connect", color = mint, style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text("Visible for ${remaining / 60}m ${remaining % 60}s", color = panelMuted,
                                    style = MaterialTheme.typography.labelMedium)
                            }
                            if (hasAdapter && (busy || waiting)) {
                                if (!readyOnMac) {
                                    Spacer(Modifier.height(14.dp))
                                    LinearProgressIndicator(Modifier.fillMaxWidth(), color = mint, trackColor = Color(0xFF345256))
                                }
                                if (waiting) TextButton(onClick = onStopPairing) { Text("End pairing", color = panelMuted) }
                            } else if (hasAdapter) {
                                Spacer(Modifier.height(18.dp))
                                Button(onClick = {
                                    when {
                                        connected != null -> onOpenTrackpad()
                                        canReconnect && recent != null && !settingsNeeded -> onReconnect(recent.address)
                                        else -> onPair()
                                    }
                                }, shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = mint, contentColor = panel),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                                    Icon(if (connected != null) Icons.Rounded.TouchApp else Icons.Rounded.Bluetooth, null,
                                        modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(buttonText, style = MaterialTheme.typography.titleSmall)
                                }
                                if (connected != null) {
                                    TextButton(onClick = onDisconnect, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                                        Text("Disconnect", color = panelMuted)
                                    }
                                } else if (canReconnect && !settingsNeeded) {
                                    TextButton(onClick = onPair, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                                        Text("Pair another Mac", color = panelMuted)
                                    }
                                }
                            }
                        }
                    }
                }
                if (feedback != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(feedback, style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 4.dp).semantics { liveRegion = LiveRegionMode.Polite })
                }
                val otherDevices = if (canReconnect) devices.drop(1) else devices
                if (otherDevices.isNotEmpty()) {
                    Spacer(Modifier.height(24.dp))
                    SectionTitle("Saved Macs")
                    otherDevices.forEach { device ->
                        val active = device.address == connected?.deviceAddress
                        Surface(
                            onClick = { if (active) onOpenTrackpad() else onReconnect(device.address) },
                            enabled = hasAdapter && !busy && !waiting && (connected == null || active),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        ) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.LaptopMac, null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(device.name.ifBlank { "Saved Mac" }, fontWeight = FontWeight.SemiBold)
                                    Text(if (active) "Connected" else "Previously connected", style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Icon(Icons.Rounded.ChevronRight, if (active) "Open trackpad" else "Reconnect")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Surface(
                    onClick = { showGuide = !showGuide }, color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.TouchApp, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Text("Trackpad gestures", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        Icon(if (showGuide) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            if (showGuide) "Collapse guide" else "Expand guide")
                    }
                }
                if (showGuide) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        GestureRow("Slide one finger", "Move the pointer")
                        GestureRow("Hold Left click and slide", "Drag items")
                        GestureRow("Press Right click", "Open the menu")
                        GestureRow("Slide two fingers", "Scroll")
                    }
                }
            }
        }
    }
}

private fun secondsLeft(deadline: Long) =
    ((deadline - SystemClock.elapsedRealtime() + 999L).coerceAtLeast(0L) / 1000L).toInt()

@Composable
private fun SectionTitle(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.semantics { heading() })
}

@Composable
private fun GestureRow(gesture: String, action: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(gesture, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(action, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
