package com.dps.droidpadmacos.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.BluetoothLeAdvertiser
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid

/** Optional discovery for the Mac companion. Pointer input uses the classic HID profile. */
@SuppressLint("MissingPermission")
internal class NearbyAnnouncement(private val adapter: BluetoothAdapter?) {
    private val handler = Handler(Looper.getMainLooper())
    private val expire = Runnable { stop() }
    private var current: Pair<BluetoothLeAdvertiser, AdvertiseCallback>? = null

    fun start(remainingMillis: Long) {
        stop()
        if (remainingMillis < 1) return
        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_POWER)
            .setConnectable(false)
            .build()
        val data = AdvertiseData.Builder().addServiceUuid(SERVICE_UUID).build()
        try {
            val advertiser = adapter?.bluetoothLeAdvertiser ?: return
            val callback = object : AdvertiseCallback() {}
            current = advertiser to callback
            advertiser.startAdvertising(settings, data, callback)
            // Android’s built-in advertiser timeout tops out at three minutes.
            handler.postDelayed(expire, remainingMillis.coerceAtMost(300_000L))
        } catch (_: SecurityException) {
            current = null
        } catch (_: IllegalStateException) {
            current = null
        }
    }

    fun stop() {
        handler.removeCallbacks(expire)
        val (advertiser, callback) = current ?: return
        current = null
        try {
            advertiser.stopAdvertising(callback)
        } catch (_: SecurityException) {
            // Nearby permission was revoked.
        } catch (_: IllegalStateException) {
            // Bluetooth was turned off.
        }
    }

    private companion object {
        val SERVICE_UUID: ParcelUuid = ParcelUuid.fromString("1ed90097-e538-4799-99a5-dc9f5282a6a8")
    }
}
