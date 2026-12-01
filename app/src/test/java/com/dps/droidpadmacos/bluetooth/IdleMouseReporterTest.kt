package com.dps.droidpadmacos.bluetooth

import org.junit.Test

private class Link {
    var now = 0L
    var success = true
    val packets = mutableListOf<List<Int>>()
    val sender =
        IdleMouseReporter({ now }) { buttons, x, y, wheel ->
            packets.add(listOf(buttons.toInt(), x.toInt(), y.toInt(), wheel.toInt()))
            success
        }
}

class IdleMouseReporterTest {
    @Test
    fun `disconnected link has no traffic`() {
        Link().apply {
            check(!sender.sendIfIdle())
            check(!sender.send(1, 5, 3, 0))
            check(packets.isEmpty())
        }
    }

    @Test
    fun `idle traffic is neutral and bounded`() {
        Link().apply {
            sender.setConnected(true)
            check(sender.sendIfIdle())
            repeat(49) {
                now++
                check(!sender.sendIfIdle())
            }
            now++
            check(sender.sendIfIdle())
            check(packets == listOf(List(4) { 0 }, List(4) { 0 }))
        }
    }

    @Test
    fun `continuous motion suppresses idle traffic without losing real reports`() {
        Link().apply {
            sender.setConnected(true)
            repeat(200) {
                now += 8
                check(sender.send(0, 3, -2, 0))
                check(!sender.sendIfIdle())
            }
            check(packets.size == 200)
            check(packets.all { it == listOf(0, 3, -2, 0) })
        }
    }

    @Test
    fun `idle packets never replay movement or wheel`() {
        Link().apply {
            sender.setConnected(true)
            sender.send(0, 127, -127, 3)
            now += 50
            sender.sendIfIdle()
            check(packets.last() == List(4) { 0 })
        }
    }

    @Test
    fun `a stationary drag stays pressed and releases exactly when requested`() {
        Link().apply {
            sender.setConnected(true)
            sender.send(1, 0, 0, 0)
            repeat(10) {
                now += 50
                sender.sendIfIdle()
            }
            check(packets.all { it == listOf(1, 0, 0, 0) })
            sender.send(0, 0, 0, 0)
            now += 50
            sender.sendIfIdle()
            check(packets.takeLast(2).all { it == List(4) { 0 } })
        }
    }

    @Test
    fun `failed release cannot reassert a pressed button`() {
        Link().apply {
            sender.setConnected(true)
            sender.send(1, 0, 0, 0)
            success = false
            check(!sender.send(0, 0, 0, 0))
            success = true
            now += 50
            sender.sendIfIdle()
            check(packets.last() == List(4) { 0 })
        }
    }

    @Test
    fun `failed transmissions are retried at bounded frequency`() {
        Link().apply {
            sender.setConnected(true)
            success = false
            repeat(100) {
                sender.sendIfIdle()
                now++
            }
            check(packets.size == 2)
            check("idleSent=0/2" in sender.diagnostics())
        }
    }

    @Test
    fun `disconnect stops traffic and reconnect clears held buttons`() {
        Link().apply {
            sender.setConnected(true)
            sender.send(1, 0, 0, 0)
            sender.setConnected(false)
            now += 5000
            check(!sender.sendIfIdle())
            check(packets.size == 1)
            sender.setConnected(true)
            sender.sendIfIdle()
            check(packets.last() == List(4) { 0 })
        }
    }
}
