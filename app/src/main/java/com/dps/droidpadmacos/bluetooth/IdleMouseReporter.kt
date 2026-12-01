package com.dps.droidpadmacos.bluetooth

/**
 * Serializes mouse state with idle traffic so an idle packet cannot release a drag or repeat its
 * relative movement. The caller owns the foreground-only timer.
 */
class IdleMouseReporter(
    private val clockMillis: () -> Long,
    private val transmit: (Byte, Byte, Byte, Byte) -> Boolean,
) {
    private var connected = false
    private var buttons: Byte = 0
    private var lastAttemptMillis: Long? = null
    private var lastSuccessMillis: Long? = null
    private var idleAttempts = 0L
    private var idleSent = 0L

    @Synchronized
    fun setConnected(value: Boolean) {
        connected = value
        buttons = 0
        lastAttemptMillis = null
        lastSuccessMillis = null
    }

    @Synchronized
    fun send(buttons: Byte, x: Byte, y: Byte, wheel: Byte): Boolean {
        if (!connected) return false
        // Remember the latest intended state even on failure: a failed release
        // must never cause a later idle packet to reassert the pressed button.
        this.buttons = buttons
        return transmitCurrent(x, y, wheel)
    }

    @Synchronized
    fun sendIfIdle(): Boolean {
        if (!connected) return false
        val last = lastAttemptMillis
        if (last != null && clockMillis() - last < INTERVAL_MS) return false
        idleAttempts++
        return transmitCurrent(0, 0, 0).also { if (it) idleSent++ }
    }

    private fun transmitCurrent(x: Byte, y: Byte, wheel: Byte): Boolean {
        lastAttemptMillis = clockMillis()
        return transmit(buttons, x, y, wheel).also { if (it) lastSuccessMillis = clockMillis() }
    }

    @Synchronized
    fun diagnostics(): String =
        "connected=$connected idleSent=$idleSent/$idleAttempts " +
            "lastSuccessAgeMs=${lastSuccessMillis?.let { clockMillis() - it } ?: -1} buttons=$buttons"

    companion object {
        // Below the Mac link's observed 100 ms SSR idle timeout. Real traffic
        // suppresses idle reports; no extra reports are needed while moving.
        const val INTERVAL_MS = 50L
    }
}
