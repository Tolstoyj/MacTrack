package com.dps.droidpadmacos.viewmodel

import android.app.Application
import android.os.SystemClock
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dps.droidpadmacos.bluetooth.BluetoothHidService
import com.dps.droidpadmacos.bluetooth.HidConstants
import com.dps.droidpadmacos.data.DeviceHistoryManager
import com.dps.droidpadmacos.util.RetryManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class TrackpadViewModel(application: Application) : AndroidViewModel(application) {

    private val bluetoothService = BluetoothHidService.getInstance(application)
    private val deviceHistoryManager = DeviceHistoryManager(application)
    private val bluetoothManager = application.getSystemService(BluetoothManager::class.java)
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter

    val connectionState: StateFlow<BluetoothHidService.ConnectionState> = bluetoothService.connectionState
    val isRegistered: StateFlow<Boolean> = bluetoothService.isRegistered
    val isProfileReady: StateFlow<Boolean> = bluetoothService.isProfileReady
    val recentDevices: StateFlow<List<com.dps.droidpadmacos.data.ConnectedDevice>> = deviceHistoryManager.recentDevices

    // Separate sources so ending a gesture cannot release a held physical button.
    private var gestureButtons = 0
    private var physicalButtons = 0
    private val clickReports = Mutex()
    private var tapButtons = 0
    private val buttonState: Byte get() = (gestureButtons or physicalButtons or tapButtons).toByte()

    // Connection retry management
    private val retryManager = RetryManager()
    private var autoReconnectJob: Job? = null
    private var actionJob: Job? = null
    private var pairingDeadline = 0L
    private var managesConnection = false
    private var reconnectOnLoss = false

    init {
        viewModelScope.launch {
            var previous: BluetoothHidService.ConnectionState? = null
            connectionState.collect { state ->
                if (managesConnection && state is BluetoothHidService.ConnectionState.Connected) {
                    reconnectOnLoss = true
                    stopAutoReconnect()
                    if (state.deviceAddress.isNotEmpty()) deviceHistoryManager.addDevice(state.deviceName, state.deviceAddress)
                } else if (previous is BluetoothHidService.ConnectionState.Connected && reconnectOnLoss && autoReconnectEnabled()) {
                    startAutoReconnect()
                }
                previous = state
            }
        }
    }

    private fun autoReconnectEnabled() = getApplication<Application>()
        .getSharedPreferences("DroidPadSettings", android.content.Context.MODE_PRIVATE)
        .getBoolean("auto_reconnect", true)

    private fun stopPendingAction() {
        actionJob?.cancel()
        endPairingVisibility()
        reconnectOnLoss = false
        stopAutoReconnect()
    }

    private suspend fun ensureRegistered(): Boolean {
        if (!bluetoothService.initialize()) return false
        if (withTimeoutOrNull(8_000) { isProfileReady.first { it } } != true) {
            bluetoothService.profileTimedOut()
            bluetoothService.reportError("Bluetooth input is unavailable. Turn Bluetooth on and try pairing again.")
            return false
        }
        if (isRegistered.value) return true
        if (!bluetoothService.registerHidDevice()) return false
        if (withTimeoutOrNull(8_000) { isRegistered.first { it } } == true) return true
        bluetoothService.reportError("The phone could not start trackpad mode. Try pairing again.")
        return false
    }

    fun preparePairing(visibleForSeconds: Int) {
        stopPendingAction()
        if (visibleForSeconds <= 0) return
        managesConnection = true
        pairingDeadline = SystemClock.elapsedRealtime() + visibleForSeconds.coerceAtMost(300) * 1000L
        actionJob = viewModelScope.launch {
            if (ensureRegistered()) bluetoothService.announceNearby(pairingDeadline - SystemClock.elapsedRealtime())
        }
    }

    fun endPairingVisibility() {
        pairingDeadline = 0L
        bluetoothService.stopAnnouncement()
    }

    fun cancelPairing() {
        stopPendingAction()
        if (connectionState.value !is BluetoothHidService.ConnectionState.Connected) {
            bluetoothService.unregisterHidDevice()
        }
    }

    fun registerDevice() {
        managesConnection = true
        actionJob?.cancel()
        actionJob = viewModelScope.launch { ensureRegistered() }
    }

    fun unregisterDevice() = cancelPairing()

    fun disconnect() {
        stopPendingAction()
        bluetoothService.disconnect()
    }

    fun sendMouseMovement(deltaX: Int, deltaY: Int) {
        var remainingX = deltaX
        var remainingY = deltaY
        while (remainingX != 0 || remainingY != 0) {
            val x = remainingX.coerceIn(-127, 127)
            val y = remainingY.coerceIn(-127, 127)
            if (!bluetoothService.sendMouseReport(buttonState, x.toByte(), y.toByte(), 0)) return
            remainingX -= x
            remainingY -= y
        }
    }

    fun sendLeftClick() = click(HidConstants.BUTTON_LEFT)

    fun sendRightClick() = click(HidConstants.BUTTON_RIGHT)

    private fun click(button: Byte) {
        viewModelScope.launch {
            clickReports.withLock {
                tapButtons = button.toInt()
                try {
                    if (bluetoothService.sendMouseReport(buttonState, 0, 0, 0)) delay(45)
                } finally {
                    tapButtons = 0
                    bluetoothService.sendMouseReport(buttonState, 0, 0, 0)
                }
            }
        }
    }

    fun sendScroll(deltaY: Int) {
        if (deltaY != 0) {
            val scrollAmount = deltaY.coerceIn(-127, 127).toByte()
            bluetoothService.sendMouseReport(
                buttonState,
                0,
                0,
                scrollAmount
            )
        }
    }

    fun sendMissionControl() {
        viewModelScope.launch {
            bluetoothService.sendMissionControl()
        }
    }

    fun sendShowDesktop() {
        viewModelScope.launch {
            bluetoothService.sendShowDesktop()
        }
    }

    fun sendAppSwitcher() {
        viewModelScope.launch {
            bluetoothService.sendAppSwitcher()
        }
    }

    fun sendSwitchToPreviousDesktop() {
        viewModelScope.launch {
            bluetoothService.sendSwitchToPreviousDesktop()
        }
    }

    fun sendSwitchToNextDesktop() {
        viewModelScope.launch {
            bluetoothService.sendSwitchToNextDesktop()
        }
    }

    fun sendSpotlight() {
        viewModelScope.launch {
            // Cmd + Space for Spotlight
            bluetoothService.sendKeyPress(HidConstants.MOD_LEFT_GUI, HidConstants.KEY_SPACE)
        }
    }

    fun sendKeyPress(keyCode: Byte) {
        // Convenience overload for keys without modifiers
        sendKeyPress(HidConstants.MOD_NONE, keyCode)
    }

    fun sendKeyPress(modifiers: Byte, keyCode: Byte) {
        viewModelScope.launch {
            bluetoothService.sendKeyPress(modifiers, keyCode)
        }
    }

    fun setPhysicalButton(button: Byte, pressed: Boolean) {
        physicalButtons = if (pressed) physicalButtons or button.toInt() else physicalButtons and button.toInt().inv()
        bluetoothService.sendMouseReport(buttonState, 0, 0, 0)
    }

    fun sendMouseButtonPress(button: Byte) {
        gestureButtons = gestureButtons or button.toInt()
        bluetoothService.sendMouseReport(buttonState, 0, 0, 0)
    }

    fun sendMouseButtonRelease() {
        gestureButtons = 0
        bluetoothService.sendMouseReport(buttonState, 0, 0, 0)
    }

    // Common macOS keyboard shortcuts
    fun sendCopy() {
        viewModelScope.launch {
            bluetoothService.sendKeyPress(HidConstants.MOD_LEFT_GUI, HidConstants.KEY_C)
        }
    }

    fun sendPaste() {
        viewModelScope.launch {
            bluetoothService.sendKeyPress(HidConstants.MOD_LEFT_GUI, HidConstants.KEY_V)
        }
    }

    fun sendCut() {
        viewModelScope.launch {
            bluetoothService.sendKeyPress(HidConstants.MOD_LEFT_GUI, HidConstants.KEY_X)
        }
    }

    fun sendUndo() {
        viewModelScope.launch {
            bluetoothService.sendKeyPress(HidConstants.MOD_LEFT_GUI, HidConstants.KEY_Z)
        }
    }

    fun sendSelectAll() {
        viewModelScope.launch {
            bluetoothService.sendKeyPress(HidConstants.MOD_LEFT_GUI, HidConstants.KEY_A)
        }
    }

    fun sendCloseWindow() {
        viewModelScope.launch {
            bluetoothService.sendKeyPress(HidConstants.MOD_LEFT_GUI, HidConstants.KEY_W)
        }
    }

    fun sendQuitApp() {
        viewModelScope.launch {
            bluetoothService.sendKeyPress(HidConstants.MOD_LEFT_GUI, HidConstants.KEY_Q)
        }
    }

    fun sendNewTab() {
        viewModelScope.launch {
            bluetoothService.sendKeyPress(HidConstants.MOD_LEFT_GUI, HidConstants.KEY_T)
        }
    }

    // Mac Volume Controls (Consumer Control HID)
    fun sendVolumeUp() {
        viewModelScope.launch {
            bluetoothService.sendVolumeUp()
        }
    }

    fun sendVolumeDown() {
        viewModelScope.launch {
            bluetoothService.sendVolumeDown()
        }
    }

    fun sendMute() {
        viewModelScope.launch {
            bluetoothService.sendMute()
        }
    }

    fun sendPlayPause() {
        viewModelScope.launch {
            bluetoothService.sendPlayPause()
        }
    }

    fun sendNextTrack() {
        viewModelScope.launch {
            bluetoothService.sendNextTrack()
        }
    }

    fun sendPreviousTrack() {
        viewModelScope.launch {
            bluetoothService.sendPreviousTrack()
        }
    }

    // Mac Brightness Controls (Apple Vendor HID)
    fun sendBrightnessUp() {
        viewModelScope.launch {
            bluetoothService.sendBrightnessUp()
        }
    }

    fun sendBrightnessDown() {
        viewModelScope.launch {
            bluetoothService.sendBrightnessDown()
        }
    }

    fun connectToDeviceByAddress(address: String): Boolean {
        if (!BluetoothAdapter.checkBluetoothAddress(address) || bluetoothAdapter == null) return false
        stopPendingAction()
        managesConnection = true
        actionJob = viewModelScope.launch { reconnect(address) }
        return true
    }

    private suspend fun reconnect(address: String) {
        if (!ensureRegistered()) return
        val remote = bluetoothAdapter?.getRemoteDevice(address) ?: return
        if (!bluetoothService.connect(remote)) return
        val outcome = withTimeoutOrNull(12_000) {
            connectionState.first { it !is BluetoothHidService.ConnectionState.Connecting }
        }
        if (outcome !is BluetoothHidService.ConnectionState.Connected && outcome !is BluetoothHidService.ConnectionState.Error) {
            bluetoothService.reportError("Couldn’t reconnect to your Mac. Open its Bluetooth settings and try again.")
        }
    }

    fun clearDeviceHistory() = deviceHistoryManager.clearHistory()

    fun resetAllConnections() {
        stopPendingAction()
        bluetoothService.resetAndClearConnections()
        deviceHistoryManager.clearHistory()
    }

    fun attemptAutoReconnect() {
        if (!autoReconnectEnabled() || connectionState.value is BluetoothHidService.ConnectionState.Connected) return
        deviceHistoryManager.getLastConnectedDeviceAddress()?.let(::connectToDeviceByAddress)
    }

    private fun startAutoReconnect() {
        val address = deviceHistoryManager.getLastConnectedDeviceAddress() ?: return
        if (autoReconnectJob?.isActive == true) return
        autoReconnectJob = viewModelScope.launch {
            retryManager.reset()
            while (reconnectOnLoss && autoReconnectEnabled() && retryManager.waitForRetry()) {
                reconnect(address)
                if (connectionState.value is BluetoothHidService.ConnectionState.Connected) break
            }
        }
    }

    private fun stopAutoReconnect() {
        autoReconnectJob?.cancel()
        autoReconnectJob = null
        retryManager.reset()
    }
}
