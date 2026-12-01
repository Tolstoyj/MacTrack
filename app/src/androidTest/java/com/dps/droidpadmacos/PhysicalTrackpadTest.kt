package com.dps.droidpadmacos

import android.content.Intent
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewTreeObserver
import android.widget.LinearLayout
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.dps.droidpadmacos.bluetooth.HidConstants
import com.dps.droidpadmacos.ui.PhysicalTrackpad
import com.dps.droidpadmacos.ui.TRACKPAD_INPUT_TAG
import com.dps.droidpadmacos.ui.theme.DroidPadMacOSTheme
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class PhysicalTrackpadTest {
    private data class Contact(val id: Int, val x: Float, val y: Float)

    @Test fun simultaneousButtonsAndPadReceiveIndependentEvents() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val intent = Intent(instrumentation.targetContext, HelpActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val host = instrumentation.startActivitySync(intent) as HelpActivity
        val buttons = mutableListOf<Pair<Byte, Boolean>>()
        val pad = mutableListOf<Pair<Int, Int>>()
        var accessibleClicks = 0
        val layoutReady = CountDownLatch(1)
        try {
            instrumentation.runOnMainSync {
                val decor = host.window.decorView
                decor.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
                    override fun onPreDraw(): Boolean {
                        val deck = decor.findViewWithTag<LinearLayout>(TRACKPAD_INPUT_TAG)
                        if (deck != null && deck.width > 0 && deck.height > 0 && deck.getChildAt(0).height > 0) {
                            decor.viewTreeObserver.removeOnPreDrawListener(this)
                            layoutReady.countDown()
                        }
                        return true
                    }
                })
                host.setContent {
                    DroidPadMacOSTheme {
                        PhysicalTrackpad(
                            Modifier.fillMaxWidth().height(250.dp), 0, 0, null,
                            onPadEvent = { pad.add(it.actionMasked to it.pointerCount) },
                            onButton = { key, held -> buttons.add(key to held) },
                            onGestureButtonsSuppressed = {}, onGestureCancel = {},
                            onAccessibleClick = { accessibleClicks++ }, haptics = false
                        )
                    }
                }
            }
            assertTrue("The real trackpad input view did not reach layout", layoutReady.await(15, TimeUnit.SECONDS))
            instrumentation.runOnMainSync {
                val deck = host.window.decorView.findViewWithTag<LinearLayout>(TRACKPAD_INPUT_TAG)
                val rail = deck.getChildAt(2) as LinearLayout
                fun buttonCentre(child: View, id: Int) = Contact(id, rail.left + child.x + child.width / 2f,
                    rail.top + child.y + child.height / 2f)
                val left = buttonCentre(rail.getChildAt(0), 0)
                val right = buttonCentre(rail.getChildAt(2), 2)
                val finger = Contact(1, deck.width * .4f, deck.getChildAt(0).height * .5f)
                val moved = finger.copy(x = deck.width * .6f)
                var downTime = SystemClock.uptimeMillis()
                var eventTime = downTime
                fun send(action: Int, index: Int, vararg points: Contact) {
                    val properties = Array(points.size) { i -> MotionEvent.PointerProperties().apply {
                        id = points[i].id
                        toolType = MotionEvent.TOOL_TYPE_FINGER
                    } }
                    val coordinates = Array(points.size) { i -> MotionEvent.PointerCoords().apply {
                        x = points[i].x
                        y = points[i].y
                        pressure = 1f
                        size = .2f
                    } }
                    if (action == MotionEvent.ACTION_DOWN) downTime = eventTime
                    val event = MotionEvent.obtain(downTime, eventTime++, action or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                        points.size, properties, coordinates, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0)
                    try { deck.dispatchTouchEvent(event) } finally { event.recycle() }
                }
                send(MotionEvent.ACTION_DOWN, 0, left)
                send(MotionEvent.ACTION_POINTER_DOWN, 1, left, finger)
                send(MotionEvent.ACTION_MOVE, 0, left, moved)
                send(MotionEvent.ACTION_POINTER_DOWN, 2, left, moved, right)
                send(MotionEvent.ACTION_POINTER_UP, 0, left, moved, right)
                send(MotionEvent.ACTION_POINTER_UP, 0, moved, right)
                send(MotionEvent.ACTION_UP, 0, right)
                send(MotionEvent.ACTION_DOWN, 0, right)
                send(MotionEvent.ACTION_CANCEL, 0, right)
            }
            val l = HidConstants.BUTTON_LEFT
            val r = HidConstants.BUTTON_RIGHT
            assertEquals(listOf(l to true, r to true, l to false, r to false, r to true, r to false), buttons)
            assertEquals(0, accessibleClicks)
            assertTrue(pad.isNotEmpty())
            assertEquals(MotionEvent.ACTION_DOWN, pad.first().first)
            assertTrue(pad.any { it.first == MotionEvent.ACTION_MOVE })
            assertEquals(MotionEvent.ACTION_UP, pad.last().first)
            assertTrue(pad.all { it.second == 1 })
        } finally {
            instrumentation.runOnMainSync { host.finish() }
        }
    }
}
