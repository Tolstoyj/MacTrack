package com.dps.droidpadmacos

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.dps.droidpadmacos.bluetooth.BluetoothHidService.ConnectionState
import com.dps.droidpadmacos.ui.screens.ConnectionScreen
import com.dps.droidpadmacos.ui.theme.DroidPadMacOSTheme
import com.dps.droidpadmacos.viewmodel.TrackpadViewModel
import kotlinx.coroutines.launch

@SuppressLint("MissingPermission")
class MainActivity : ComponentActivity() {
    private val viewModel: TrackpadViewModel by viewModels()
    private val adapter: BluetoothAdapter? by lazy { getSystemService(BluetoothManager::class.java)?.adapter }

    // An empty address means a new pairing. A nonempty address means reconnect to that Mac.
    private var pendingAddress: String? = null
    private var waitingForAppSettings = false
    private var openedAddress: String? = null
    private var didTryAutoConnect = false
    private var permissionAsked = false
    private var settingsNeeded by mutableStateOf(false)
    private var bluetoothOn by mutableStateOf(false)
    private var phoneName by mutableStateOf("")
    private var visibleUntil by mutableLongStateOf(0L)
    private var feedback by mutableStateOf<String?>(null)

    private val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) arrayOf(
        Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN,
        Manifest.permission.BLUETOOTH_ADVERTISE
    ) else emptyArray()

    private val permissionRequest = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (hasAccess()) {
            refreshBluetooth()
            continueAction()
        } else {
            val missing = permissions.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
            settingsNeeded = missing.any { !shouldShowRequestPermissionRationale(it) }
            feedback = if (settingsNeeded) "Allow Nearby devices in DroidPad’s app settings to connect."
                else "Allow nearby device access so your Mac can pair with this phone."
            pendingAddress = null
        }
    }

    private val enableRequest = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        refreshBluetooth()
        if (bluetoothOn) continueAction() else {
            pendingAddress = null
            feedback = "Turn on Bluetooth to connect to your Mac."
        }
    }

    private val visibilityRequest = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        pendingAddress = null
        if (result.resultCode > 0 && hasAccess()) {
            refreshBluetooth()
            visibleUntil = SystemClock.elapsedRealtime() + result.resultCode * 1000L
            feedback = null
            viewModel.preparePairing(result.resultCode)
        } else {
            feedback = "Pairing paused. Choose Pair with Mac when you’re ready."
        }
    }

    private val bluetoothChanges = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            refreshBluetooth()
            if (visibleUntil != 0L && (!bluetoothOn ||
                (intent.action == BluetoothAdapter.ACTION_SCAN_MODE_CHANGED &&
                    intent.getIntExtra(BluetoothAdapter.EXTRA_SCAN_MODE, -1) != BluetoothAdapter.SCAN_MODE_CONNECTABLE_DISCOVERABLE))) {
                visibleUntil = 0L
                feedback = "The pairing window ended. You can start it again."
                viewModel.endPairingVisibility()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        permissionsState(savedInstanceState)
        refreshBluetooth()
        val filter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED).apply {
            addAction(BluetoothAdapter.ACTION_SCAN_MODE_CHANGED)
        }
        ContextCompat.registerReceiver(this, bluetoothChanges, filter, ContextCompat.RECEIVER_EXPORTED)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                viewModel.connectionState.collect { state ->
                    if (state is ConnectionState.Connected) {
                        visibleUntil = 0L
                        feedback = null
                        if (openedAddress != state.deviceAddress) {
                            openedAddress = state.deviceAddress
                            ConnectionForegroundService.start(this@MainActivity, state.deviceName, state.deviceAddress)
                            openTrackpad()
                        }
                    } else {
                        openedAddress = null
                    }
                }
            }
        }
        lifecycleScope.launch {
            viewModel.connectionState.collect { state ->
                if (state !is ConnectionState.Connected) ConnectionForegroundService.stop(this@MainActivity)
            }
        }
        setContent {
            DroidPadMacOSTheme {
                val state by viewModel.connectionState.collectAsState()
                val history by viewModel.recentDevices.collectAsState()
                ConnectionScreen(
                    state = state, devices = history, hasAdapter = adapter != null,
                    bluetoothOn = bluetoothOn, hasAccess = hasAccess(), settingsNeeded = settingsNeeded,
                    phoneName = phoneName, visibleUntil = visibleUntil, feedback = feedback,
                    onPair = { beginAction("") }, onReconnect = ::beginAction,
                    onExpire = {
                        visibleUntil = 0L
                        feedback = "The pairing window ended. You can start it again."
                        viewModel.endPairingVisibility()
                    },
                    onStopPairing = {
                        visibleUntil = 0L
                        feedback = "Pairing ended."
                        viewModel.cancelPairing()
                    },
                    onOpenTrackpad = ::openTrackpad,
                    onDisconnect = { viewModel.disconnect() },
                    onSettings = { startActivity(Intent(this, SettingsActivity::class.java)) }
                )
            }
        }
    }

    private fun permissionsState(saved: Bundle?) {
        pendingAddress = saved?.getString("pendingAddress")
        waitingForAppSettings = saved?.getBoolean("waitingForAppSettings") ?: false
        openedAddress = saved?.getString("openedAddress")
        visibleUntil = saved?.getLong("visibleUntil") ?: 0L
        didTryAutoConnect = saved?.getBoolean("didTryAutoConnect") ?: false
        permissionAsked = getSharedPreferences("pairing", MODE_PRIVATE).getBoolean("asked", false)
        settingsNeeded = permissionAsked && permissions.any {
            checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED && !shouldShowRequestPermissionRationale(it)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("pendingAddress", pendingAddress)
        outState.putString("openedAddress", openedAddress)
        outState.putBoolean("waitingForAppSettings", waitingForAppSettings)
        outState.putBoolean("didTryAutoConnect", didTryAutoConnect)
        outState.putLong("visibleUntil", visibleUntil)
    }

    override fun onResume() {
        super.onResume()
        refreshBluetooth()
        if (waitingForAppSettings) {
            waitingForAppSettings = false
            if (hasAccess()) continueAction() else pendingAddress = null
        } else if (!didTryAutoConnect && pendingAddress == null && visibleUntil == 0L && bluetoothOn &&
            viewModel.recentDevices.value.isNotEmpty() &&
            getSharedPreferences("DroidPadSettings", MODE_PRIVATE).getBoolean("auto_reconnect", true)
        ) {
            didTryAutoConnect = true
            viewModel.attemptAutoReconnect()
        }
    }

    override fun onDestroy() {
        unregisterReceiver(bluetoothChanges)
        super.onDestroy()
    }

    private fun hasAccess() = permissions.all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    private fun refreshBluetooth() {
        val granted = hasAccess()
        if (granted) settingsNeeded = false
        bluetoothOn = granted && adapter?.isEnabled == true
        phoneName = if (bluetoothOn) adapter?.name.orEmpty() else ""
    }

    private fun beginAction(address: String) {
        didTryAutoConnect = true
        feedback = null
        pendingAddress = address
        if (hasAccess()) {
            continueAction()
        } else if (settingsNeeded) {
            waitingForAppSettings = true
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
        } else {
            permissionAsked = true
            getSharedPreferences("pairing", MODE_PRIVATE).edit().putBoolean("asked", true).apply()
            permissionRequest.launch(permissions)
        }
    }

    private fun continueAction() {
        val address = pendingAddress ?: return
        try {
            if (address.isEmpty()) {
                visibilityRequest.launch(Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                    putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300)
                })
            } else if (adapter?.isEnabled != true) {
                enableRequest.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            } else {
                pendingAddress = null
                if (!viewModel.connectToDeviceByAddress(address)) {
                    feedback = "Couldn’t reconnect. Check Bluetooth on your Mac or pair again."
                }
            }
        } catch (e: android.content.ActivityNotFoundException) {
            pendingAddress = null
            feedback = "This phone couldn’t open Bluetooth setup. Check Bluetooth in Android Settings."
        } catch (e: SecurityException) {
            pendingAddress = null
            feedback = "Allow nearby device access in DroidPad’s app settings and try again."
            settingsNeeded = !hasAccess()
        }
    }

    private fun openTrackpad() {
        startActivity(Intent(this, FullScreenTrackpadActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP))
    }
}
