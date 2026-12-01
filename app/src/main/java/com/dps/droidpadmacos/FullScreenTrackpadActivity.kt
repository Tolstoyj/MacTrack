package com.dps.droidpadmacos

import android.content.Context
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.dps.droidpadmacos.bluetooth.BluetoothHidService.ConnectionState
import com.dps.droidpadmacos.bluetooth.HidConstants
import com.dps.droidpadmacos.sensor.AirMouseSensor
import com.dps.droidpadmacos.sensor.DeskMouseSensor
import com.dps.droidpadmacos.settings.KeyboardLayout
import com.dps.droidpadmacos.settings.KeyboardTheme
import com.dps.droidpadmacos.touchpad.EnhancedGestureDetector
import com.dps.droidpadmacos.ui.*
import com.dps.droidpadmacos.ui.theme.DroidPadMacOSTheme
import com.dps.droidpadmacos.viewmodel.TrackpadViewModel
import kotlin.math.roundToInt

class FullScreenTrackpadActivity : ComponentActivity() {

    private val viewModel: TrackpadViewModel by viewModels()
    private var airMouseSensor: AirMouseSensor? = null
    private var deskMouseSensor: DeskMouseSensor? = null

    // Hardware button state for Air Mouse mode
    private var isAirMouseEnabled = false
    private var isDeskMouseEnabled = false
    private var volumeDownPressTime = 0L
    private var isDragging = false
    private var isLongPressHandled = false
    private val LONG_PRESS_THRESHOLD = 500L // ms

    // State management
    private val prefs by lazy {
        getSharedPreferences("DroidPadSettings", Context.MODE_PRIVATE)
    }

    companion object {
        private const val PREF_BACKGROUND_MODE = "background_mode"
        private const val PREF_AIR_MOUSE_ENABLED = "air_mouse_enabled"
        private const val PREF_DESK_MOUSE_ENABLED = "desk_mouse_enabled"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Make full screen and keep screen on using modern WindowInsets APIs
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        if (prefs.getBoolean("keep_screen_on", true)) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Initialize air mouse sensor
        airMouseSensor = AirMouseSensor(this) { deltaX, deltaY ->
            viewModel.sendMouseMovement(deltaX, deltaY)
        }

        // Initialize desk mouse sensor
        deskMouseSensor = DeskMouseSensor(this) { deltaX, deltaY ->
            viewModel.sendMouseMovement(deltaX, deltaY)
        }

        airMouseSensor?.setSensitivity(prefs.getFloat("air_mouse_sensitivity", 1.5f) * 6f)
        deskMouseSensor?.setSensitivity(prefs.getFloat("desk_mouse_sensitivity", 2500f))
        setContent {
            DroidPadMacOSTheme(darkTheme = true) {
                FullScreenTrackpad(
                    viewModel = viewModel,
                    airMouseSensor = airMouseSensor,
                    deskMouseSensor = deskMouseSensor,
                    onBackPress = { finish() },
                    onAirMouseToggle = { enabled -> isAirMouseEnabled = enabled; if (!enabled) releaseDrag() },
                    onDeskMouseToggle = { enabled -> isDeskMouseEnabled = enabled; if (!enabled) releaseDrag() },
                    initialBackgroundMode = prefs.getInt(PREF_BACKGROUND_MODE, 0),
                    initialAirMouseEnabled = prefs.getBoolean(PREF_AIR_MOUSE_ENABLED, false),
                    initialDeskMouseEnabled = prefs.getBoolean(PREF_DESK_MOUSE_ENABLED, false),
                    onBackgroundModeChanged = { mode ->
                        prefs.edit().putInt(PREF_BACKGROUND_MODE, mode).apply()
                    },
                    onAirMouseEnabledChanged = { enabled ->
                        prefs.edit().putBoolean(PREF_AIR_MOUSE_ENABLED, enabled).apply()
                    },
                    onDeskMouseEnabledChanged = { enabled ->
                        prefs.edit().putBoolean(PREF_DESK_MOUSE_ENABLED, enabled).apply()
                    }
                )
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        // Only handle volume buttons when Air Mouse or Desk Mouse is enabled
        if (!isAirMouseEnabled && !isDeskMouseEnabled) {
            return super.onKeyDown(keyCode, event)
        }

        when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_DOWN -> {
                if (event?.repeatCount == 0) {
                    volumeDownPressTime = System.currentTimeMillis()
                    isLongPressHandled = false
                }

                // Check for long press (drag mode toggle)
                if (!isLongPressHandled && (System.currentTimeMillis() - volumeDownPressTime) >= LONG_PRESS_THRESHOLD) {
                    isDragging = !isDragging
                    isLongPressHandled = true

                    // Toggle mouse button state for dragging
                    if (isDragging) {
                        viewModel.sendMouseButtonPress(HidConstants.BUTTON_LEFT)
                        android.util.Log.d("FullScreenTrackpad", "Drag mode: ON (button pressed)")
                    } else {
                        viewModel.sendMouseButtonRelease()
                        android.util.Log.d("FullScreenTrackpad", "Drag mode: OFF (button released)")
                    }
                    return true
                }
                return true
            }
            KeyEvent.KEYCODE_VOLUME_UP -> {
                // Right click on volume up press
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        // Only handle volume buttons when Air Mouse or Desk Mouse is enabled
        if (!isAirMouseEnabled && !isDeskMouseEnabled) {
            return super.onKeyUp(keyCode, event)
        }

        when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_DOWN -> {
                if (!isLongPressHandled) viewModel.sendLeftClick()
                return true
            }
            KeyEvent.KEYCODE_VOLUME_UP -> {
                // Right click on volume up release
                android.util.Log.d("FullScreenTrackpad", "Right click")
                viewModel.sendRightClick()
                return true
            }
        }
        return super.onKeyUp(keyCode, event)
    }

    private fun releaseDrag() {
        if (isDragging) {
            isDragging = false
            viewModel.sendMouseButtonRelease()
        }
    }

    override fun onPause() {
        releaseDrag()
        super.onPause()
        // Stop sensors when going to background
        airMouseSensor?.stop()
        deskMouseSensor?.stop()
    }

    override fun onResume() {
        super.onResume()
        // Restart sensors if they were enabled
        if (isAirMouseEnabled) {
            airMouseSensor?.start()
        }
        if (isDeskMouseEnabled) {
            deskMouseSensor?.start()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        airMouseSensor?.stop()
        deskMouseSensor?.stop()
        airMouseSensor = null
        deskMouseSensor = null
    }
}

private enum class PointerMode(val label: String) { TOUCH("Trackpad"), AIR("Air mouse"), DESK("Desk mouse") }
private enum class ToolPane { PAD, KEYS, MAC }

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun FullScreenTrackpad(
    viewModel: TrackpadViewModel,
    airMouseSensor: AirMouseSensor?,
    deskMouseSensor: DeskMouseSensor?,
    onBackPress: () -> Unit,
    onAirMouseToggle: (Boolean) -> Unit,
    onDeskMouseToggle: (Boolean) -> Unit,
    initialBackgroundMode: Int,
    initialAirMouseEnabled: Boolean,
    initialDeskMouseEnabled: Boolean,
    onBackgroundModeChanged: (Int) -> Unit,
    onAirMouseEnabledChanged: (Boolean) -> Unit,
    onDeskMouseEnabledChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val prefs = remember { context.getSharedPreferences("DroidPadSettings", Context.MODE_PRIVATE) }
    val state by viewModel.connectionState.collectAsState()
    val connected = state as? ConnectionState.Connected
    var pane by rememberSaveable { mutableStateOf(ToolPane.PAD) }
    var mode by rememberSaveable { mutableStateOf(when {
        initialAirMouseEnabled && airMouseSensor?.isAvailable() == true -> PointerMode.AIR
        initialDeskMouseEnabled && deskMouseSensor?.isAvailable() == true -> PointerMode.DESK
        else -> PointerMode.TOUCH
    }) }
    var modeMenu by remember { mutableStateOf(false) }
    var layoutMenu by remember { mutableStateOf(false) }
    var showHint by rememberSaveable { mutableStateOf(true) }
    var background by rememberSaveable { mutableIntStateOf(initialBackgroundMode) }
    var layout by rememberSaveable {
        mutableStateOf(KeyboardLayout.values().find { it.name == prefs.getString("keyboard_layout", null) && it != KeyboardLayout.CUSTOM }
            ?: KeyboardLayout.COMPACT)
    }
    val keyboardTheme = remember { KeyboardTheme.values().find { it.name == prefs.getString("keyboard_theme", null) } ?: KeyboardTheme.DARK }
    val scale = remember { prefs.getFloat("keyboard_scale", 1f).coerceIn(.5f, 1.5f) }
    val showControls = !prefs.getBoolean("hide_ui_overlay", false)
    val showGestures = prefs.getBoolean("show_gesture_guide", true) && !prefs.getBoolean("minimalist_mode", false)
    val showConnection = prefs.getBoolean("show_connection_status", true)
    val opacity = prefs.getFloat("ui_opacity", .95f).coerceIn(.5f, 1f)
    val effect = if (prefs.getBoolean("touch_fx_enabled", true)) prefs.getInt("touch_fx_style", 1) else 0
    var usedPhysicalButton by remember { mutableStateOf(false) }

    DisposableEffect(mode, connected != null) {
        val air = connected != null && mode == PointerMode.AIR
        val desk = connected != null && mode == PointerMode.DESK
        onAirMouseToggle(air)
        onDeskMouseToggle(desk)
        if (air) airMouseSensor?.start()
        if (desk) deskMouseSensor?.start()
        onDispose {
            airMouseSensor?.stop()
            deskMouseSensor?.stop()
            onAirMouseToggle(false)
            onDeskMouseToggle(false)
        }
    }

    val gesture = remember(viewModel, prefs) {
        val speed = prefs.getFloat("trackpad_sensitivity", 1f)
        val wheelDirection = if (prefs.getBoolean("natural_scrolling", true)) 1 else -1
        val tapToClick = prefs.getBoolean("tap_to_click", true)
        val twoFingerClick = prefs.getBoolean("two_finger_right_click", true)
        val three = prefs.getBoolean("three_finger_gestures", true)
        val four = prefs.getBoolean("four_finger_gestures", true)
        val zoom = prefs.getBoolean("pinch_zoom", true)
        val haptics = prefs.getBoolean("haptic_feedback", true)
        val sound = prefs.getBoolean("sound_feedback", false)
        val intensity = prefs.getString("haptic_intensity", "MEDIUM")
        fun clickFeedback() {
            if (haptics && intensity != "OFF") {
                val style = when (intensity) {
                    "LIGHT" -> android.view.HapticFeedbackConstants.CLOCK_TICK
                    "STRONG" -> android.view.HapticFeedbackConstants.LONG_PRESS
                    else -> android.view.HapticFeedbackConstants.KEYBOARD_TAP
                }
                view.performHapticFeedback(style)
            }
            if (sound) view.playSoundEffect(android.view.SoundEffectConstants.CLICK)
        }
        EnhancedGestureDetector(
            onMove = { x, y -> viewModel.sendMouseMovement((x*speed).roundToInt(), (y*speed).roundToInt()) },
            onLeftClick = { if (tapToClick && !usedPhysicalButton) { clickFeedback(); viewModel.sendLeftClick() } },
            onRightClick = { if (twoFingerClick && !usedPhysicalButton) { clickFeedback(); viewModel.sendRightClick() } },
            onMiddleClick = {},
            onScroll = { viewModel.sendScroll(it * wheelDirection) },
            onThreeFingerSwipeUp = { if (three) viewModel.sendMissionControl() },
            onThreeFingerSwipeDown = { if (three) viewModel.sendShowDesktop() },
            onThreeFingerSwipeLeft = { if (three) viewModel.sendSwitchToPreviousDesktop() },
            onThreeFingerSwipeRight = { if (three) viewModel.sendSwitchToNextDesktop() },
            onFourFingerSwipeLeft = { if (four) viewModel.sendSwitchToPreviousDesktop() },
            onFourFingerSwipeRight = { if (four) viewModel.sendSwitchToNextDesktop() },
            onPinchZoom = { ratio -> if (zoom) viewModel.sendKeyPress(HidConstants.MOD_LEFT_GUI,
                if (ratio > 1f) HidConstants.KEY_EQUAL else HidConstants.KEY_MINUS) },
            onDragStart = { if (!usedPhysicalButton) viewModel.sendMouseButtonPress(HidConstants.BUTTON_LEFT) },
            onDragEnd = { viewModel.sendMouseButtonRelease() }
        ).apply { setScrollSensitivity(prefs.getFloat("scroll_speed", 1f)) }
    }
    DisposableEffect(gesture, pane, connected != null) {
        onDispose {
            gesture.reset()
            viewModel.sendMouseButtonRelease()
            viewModel.setPhysicalButton(HidConstants.BUTTON_LEFT, false)
            viewModel.setPhysicalButton(HidConstants.BUTTON_RIGHT, false)
        }
    }
    BackHandler(pane != ToolPane.PAD) { pane = ToolPane.PAD }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        if (connected == null) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(Icons.Rounded.Bluetooth, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(8.dp))
                Text("Mac disconnected", style = MaterialTheme.typography.headlineSmall)
                Text("Your trackpad will resume when the Mac reconnects.", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onBackPress) { Text("Back to connections") }
            }
            return@Surface
        }
        Column(Modifier.fillMaxSize().displayCutoutPadding().padding(if (showControls) 8.dp else 0.dp)) {
            if (showControls) {
                Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface.copy(alpha=opacity),
                    RoundedCornerShape(15.dp)), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBackPress) { Icon(Icons.Rounded.ArrowBack, "Back to connections") }
                    Column(Modifier.weight(1f)) {
                        Text(if (showConnection) connected.deviceName.ifBlank { "Connected Mac" } else mode.label,
                            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (showConnection) Text(when (pane) { ToolPane.KEYS -> "Keyboard"; ToolPane.MAC -> "Mac controls"; else -> mode.label },
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (pane == ToolPane.KEYS) {
                        Box {
                            TextButton(onClick = { layoutMenu = true }) { Text(layout.label()) }
                            DropdownMenu(expanded = layoutMenu, onDismissRequest = { layoutMenu = false }) {
                                KeyboardLayout.values().filter { it != KeyboardLayout.CUSTOM }.forEach { option ->
                                    DropdownMenuItem(text = { Text(option.label()) }, onClick = {
                                        layout = option
                                        prefs.edit().putString("keyboard_layout", option.name).apply()
                                        layoutMenu = false
                                    })
                                }
                            }
                        }
                    }
                    IconToggleButton(checked = pane == ToolPane.KEYS, onCheckedChange = {
                        pane = if (it) ToolPane.KEYS else ToolPane.PAD
                    }) { Icon(Icons.Rounded.Keyboard, "Keyboard") }
                    IconToggleButton(checked = pane == ToolPane.MAC, onCheckedChange = {
                        pane = if (it) ToolPane.MAC else ToolPane.PAD
                    }) { Icon(Icons.Rounded.Tune, "Mac controls") }
                    Box {
                        IconButton(onClick = { modeMenu = true }) { Icon(Icons.Rounded.MoreVert, "Pointer mode and surface") }
                        DropdownMenu(expanded = modeMenu, onDismissRequest = { modeMenu = false }) {
                            PointerMode.values().forEach { option ->
                                val supported = when (option) {
                                    PointerMode.AIR -> airMouseSensor?.isAvailable() == true
                                    PointerMode.DESK -> deskMouseSensor?.isAvailable() == true
                                    PointerMode.TOUCH -> true
                                }
                                if (supported) DropdownMenuItem(text = { Text(option.label) },
                                    trailingIcon = { if (option == mode) Icon(Icons.Rounded.Check, "Selected") },
                                    onClick = {
                                        mode = option
                                        onAirMouseEnabledChanged(mode == PointerMode.AIR)
                                        onDeskMouseEnabledChanged(mode == PointerMode.DESK)
                                        pane = ToolPane.PAD
                                        showHint = true
                                        modeMenu = false
                                    })
                            }
                            HorizontalDivider()
                            DropdownMenuItem(text = { Text("Change surface style") }, onClick = {
                                background = (background + 1) % 3
                                onBackgroundModeChanged(background)
                                modeMenu = false
                            })
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
            when (pane) {
                ToolPane.PAD -> PhysicalTrackpad(
                    modifier = Modifier.fillMaxSize(), surfaceStyle = background, touchEffect = effect,
                    hint = if (!showHint || !showGestures || !showControls) null else when (mode) {
                        PointerMode.TOUCH -> "Slide to move"
                        PointerMode.AIR -> "Tilt to move"
                        PointerMode.DESK -> "Move your phone across the desk"
                    },
                    onPadEvent = { event ->
                        if (event.actionMasked == MotionEvent.ACTION_DOWN) showHint = false
                        gesture.handleTouchEvent(event)
                    },
                    onButton = viewModel::setPhysicalButton,
                    onGestureButtonsSuppressed = { physicalUsed ->
                        if (physicalUsed && !usedPhysicalButton) viewModel.sendMouseButtonRelease()
                        usedPhysicalButton = physicalUsed
                    },
                    onGestureCancel = { gesture.reset(); viewModel.sendMouseButtonRelease() },
                    onAccessibleClick = { mask ->
                        if (mask == HidConstants.BUTTON_LEFT) viewModel.sendLeftClick() else viewModel.sendRightClick()
                    },
                    haptics = prefs.getBoolean("haptic_feedback", true) && prefs.getString("haptic_intensity", "") != "OFF"
                )
                ToolPane.KEYS -> BoxWithConstraints(Modifier.fillMaxSize()) {
                    val availableWidth = maxWidth
                    val bodyWidth = if (layout == KeyboardLayout.FULL_QWERTY) maxOf(availableWidth, (560*scale).dp) else availableWidth
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState()).width(bodyWidth),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        when (layout) {
                            KeyboardLayout.FULL_QWERTY -> FullQwertyKeyboard(viewModel, keyboardTheme, scale) {}
                            KeyboardLayout.NUMERIC -> NumericKeypad(viewModel, keyboardTheme, scale) {}
                            KeyboardLayout.FUNCTION_KEYS -> FunctionKeysLayout(viewModel, keyboardTheme, scale) {}
                            KeyboardLayout.ARROWS -> ArrowKeysLayout(viewModel, keyboardTheme, scale) {}
                            else -> CompactShortcuts(viewModel)
                        }
                    }
                }
                ToolPane.MAC -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ControlRow("Volume", viewModel::sendVolumeDown, viewModel::sendVolumeUp)
                    ControlRow("Brightness", viewModel::sendBrightnessDown, viewModel::sendBrightnessUp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(onClick = viewModel::sendPreviousTrack) { Icon(Icons.Rounded.SkipPrevious, "Previous track") }
                        IconButton(onClick = viewModel::sendPlayPause) { Icon(Icons.Rounded.PlayArrow, "Play or pause") }
                        IconButton(onClick = viewModel::sendNextTrack) { Icon(Icons.Rounded.SkipNext, "Next track") }
                        IconButton(onClick = viewModel::sendMute) { Icon(Icons.Rounded.VolumeOff, "Mute or unmute") }
                    }
                }
            }
        }
    }
}

private fun KeyboardLayout.label() = when (this) {
    KeyboardLayout.COMPACT -> "Shortcuts"
    KeyboardLayout.FULL_QWERTY -> "QWERTY"
    KeyboardLayout.NUMERIC -> "Number pad"
    KeyboardLayout.FUNCTION_KEYS -> "Function keys"
    KeyboardLayout.ARROWS -> "Navigation"
    KeyboardLayout.CUSTOM -> "Custom"
}

@Composable
private fun CompactShortcuts(vm: TrackpadViewModel) {
    val shortcuts: List<Pair<String, () -> Unit>> = listOf(
        "Copy" to vm::sendCopy, "Paste" to vm::sendPaste, "Cut" to vm::sendCut, "Undo" to vm::sendUndo,
        "Select all" to vm::sendSelectAll, "New tab" to vm::sendNewTab, "Close window" to vm::sendCloseWindow,
        "Quit app" to vm::sendQuitApp, "Escape" to { vm.sendKeyPress(HidConstants.KEY_ESCAPE) },
        "Delete" to { vm.sendKeyPress(HidConstants.KEY_BACKSPACE) }, "Return" to { vm.sendKeyPress(HidConstants.KEY_ENTER) },
        "Spotlight" to vm::sendSpotlight, "Mission Control" to vm::sendMissionControl,
        "App switcher" to vm::sendAppSwitcher, "Show desktop" to vm::sendShowDesktop
    )
    BoxWithConstraints(Modifier.fillMaxWidth().padding(8.dp)) {
        val count = if (maxWidth < 500.dp) 3 else 5
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            shortcuts.chunked(count).forEach { items ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items.forEach { (label, action) ->
                        FilledTonalButton(onClick = action, modifier = Modifier.weight(1f).heightIn(min=48.dp),
                            contentPadding = PaddingValues(horizontal=3.dp), shape = RoundedCornerShape(10.dp)) {
                            Text(label, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    repeat(count - items.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun ControlRow(label: String, decrease: () -> Unit, increase: () -> Unit) {
    Row(Modifier.widthIn(max = 360.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        IconButton(onClick = decrease) { Icon(Icons.Rounded.Remove, "Decrease $label") }
        IconButton(onClick = increase) { Icon(Icons.Rounded.Add, "Increase $label") }
    }
}
