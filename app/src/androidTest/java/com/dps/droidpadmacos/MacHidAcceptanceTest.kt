package com.dps.droidpadmacos

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Intent
import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry
import com.dps.droidpadmacos.bluetooth.BluetoothHidService
import com.dps.droidpadmacos.bluetooth.HidConstants
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Opt-in hardware check. Focus an empty Mac test window before the countdown ends. */
class MacHidAcceptanceTest {
    @Test fun exercisePairedMac() {
        val args = InstrumentationRegistry.getArguments()
        val expectedHost = args.getString("droidpadTestMac")?.let(android.net.Uri::decode)
        assumeTrue("Supply the exact paired Mac name to enable the live test", !expectedHost.isNullOrBlank())
        val runner = InstrumentationRegistry.getInstrumentation()
        val context = runner.targetContext
        val service = BluetoothHidService.getInstance(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_ADVERTISE)
                .forEach { runner.uiAutomation.grantRuntimePermission(context.packageName, it) }
        }
        fun normalise(name: String?) = name?.replace('’', '\'')?.trim()
        val adapter = requireNotNull(context.getSystemService(BluetoothManager::class.java)?.adapter)
        val paired = requireNotNull(adapter.bondedDevices.singleOrNull { normalise(it.name) == normalise(expectedHost) }) {
            "The specified Mac must already be paired in Android Bluetooth settings."
        }
        runner.startActivitySync(Intent(context, HelpActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        runBlocking {
            runner.runOnMainSync { assertTrue("HID profile request", service.initialize()) }
            withTimeout(10_000) { service.isProfileReady.first { it } }
            runner.runOnMainSync { assertTrue("HID registration request", service.registerHidDevice()) }
            withTimeout(10_000) { service.isRegistered.first { it } }
            if (service.connectionState.value !is BluetoothHidService.ConnectionState.Connected) {
                runner.runOnMainSync { assertTrue("Connection to the named paired Mac", service.connect(paired)) }
            }
            withTimeout(20_000) {
                service.connectionState.first { it is BluetoothHidService.ConnectionState.Connected && it.deviceAddress == paired.address }
            }
            // Allows the operator to focus a safe Mac surface. Never type a printable character.
            delay(25_000)
            fun mouse(button: Byte, x: Byte = 0) {
                val host = service.connectionState.value as? BluetoothHidService.ConnectionState.Connected
                check(host?.deviceAddress == paired.address)
                assertTrue("Mac must accept mouse report", service.sendMouseReport(button, x, 0, 0))
            }
            mouse(HidConstants.BUTTON_NONE, 10)
            delay(300)
            mouse(HidConstants.BUTTON_LEFT)
            try {
                delay(200)
                repeat(4) { mouse(HidConstants.BUTTON_LEFT, 8); delay(100) }
            } finally {
                mouse(HidConstants.BUTTON_NONE)
            }
            delay(300)
            mouse(HidConstants.BUTTON_RIGHT)
            delay(150)
            mouse(HidConstants.BUTTON_NONE)
            delay(800)
            service.sendKeyPress(HidConstants.MOD_NONE, HidConstants.KEY_ESCAPE)
            delay(400)
            mouse(HidConstants.BUTTON_NONE, -12)
            service.sendKeyPress(HidConstants.MOD_NONE, HidConstants.KEY_ESCAPE)
        }
    }
}
