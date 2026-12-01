import android.os.Handler
import android.view.MotionEvent
import com.dps.droidpadmacos.touchpad.EnhancedGestureDetector
import com.dps.droidpadmacos.touchpad.TabletMode
import com.dps.droidpadmacos.touchpad.TabletTouchGate
import com.dps.droidpadmacos.touchpad.TabletTouchGate.Action.*
import com.dps.droidpadmacos.touchpad.TabletTouchGate.Point
import com.dps.droidpadmacos.touchpad.TouchAreaHandle
import com.dps.droidpadmacos.touchpad.TouchAreaPreset
import com.dps.droidpadmacos.touchpad.TouchBounds
import kotlin.math.abs

private val pad = TouchBounds(100f, 100f, 900f, 900f)
private val controls = TouchBounds(0f, 0f, 1000f, 60f)

private fun p(id: Int, x: Float = 500f, y: Float = 500f) = Point(id, x, y)

private fun TabletTouchGate.send(action: TabletTouchGate.Action, id: Int, vararg points: Point) =
    evaluate(action, id, points.toList(), pad, controls)

private fun checkDispatch(
    d: TabletTouchGate.Dispatch?,
    a: TabletTouchGate.Action,
    vararg ids: Int,
) {
    check(d?.action == a && d.pointerIds == ids.toList()) { "Expected $a ${ids.toList()}, got $d" }
}

fun main() {
    var count = 0
    fun test(name: String, body: () -> Unit) {
        Handler.clear()
        body()
        count++
        println("PASS $name")
    }
    test("legacy region defaults remain centered for existing settings") {
        val b = TabletMode().bounds(1000f, 800f)
        check(abs(b.left - 175f) < 0.01f && abs(b.top - 140f) < 0.01f)
        check(abs(b.right - 825f) < 0.01f && abs(b.bottom - 660f) < 0.01f)
    }
    test("all sizes and positions stay inside the screen") {
        for (w in listOf(.3f, .65f, 1f)) for (h in listOf(.3f, .65f, 1f)) {
            for (x in listOf(0f, .5f, 1f)) for (y in listOf(0f, .5f, 1f)) {
                val b =
                    TabletMode(width = w, height = h, horizontalPosition = x, verticalPosition = y)
                        .bounds(2000f, 3000f)
                check(b.left >= 0 && b.top >= 0 && b.right <= 2000.01 && b.bottom <= 3000.01)
                check(b.right > b.left && b.bottom > b.top)
            }
        }
    }
    test("invalid settings cannot create an empty active region") {
        val m =
            TabletMode(
                    width = Float.NaN,
                    height = -1f,
                    horizontalPosition = Float.POSITIVE_INFINITY,
                )
                .normalized()
        check(m.width == .65f && m.height == .15f && m.horizontalPosition == .5f)
        check(
            TabletMode(restrictTouch = false).bounds(1000f, 800f) ==
                TouchBounds(0f, 0f, 1000f, 800f)
        )
    }
    test("new small screens use the whole available touch surface") {
        val m = TabletMode.defaultForScreen(360)
        check(!m.restrictTouch && m.bounds(720f, 1100f) == TouchBounds(0f, 0f, 720f, 1100f))
    }
    test("new large screens put a compact region at the visible bottom right") {
        val m = TabletMode.defaultForScreen(1000)
        for ((w, h) in listOf(3200f to 1800f, 2000f to 3000f, 900f to 600f)) {
            val r = m.bounds(w, h)
            check(abs(r.left - w * .6f) < .001f && abs(r.top - h * .55f) < .001f)
            check(abs(r.right - w) < .001f && abs(r.bottom - h) < .001f)
        }
    }
    test("four corner presets attach to the requested visible corner in both orientations") {
        for ((w, h) in listOf(1000f to 600f, 600f to 1000f)) {
            for (preset in
                listOf(
                    TouchAreaPreset.TOP_LEFT,
                    TouchAreaPreset.TOP_RIGHT,
                    TouchAreaPreset.BOTTOM_LEFT,
                    TouchAreaPreset.BOTTOM_RIGHT,
                )) {
                val m = TabletMode(minimumBrightness = false, pinchZoom = false).withPreset(preset)
                val r = m.bounds(w, h)
                check(!m.minimumBrightness && !m.pinchZoom)
                if (preset in listOf(TouchAreaPreset.TOP_LEFT, TouchAreaPreset.BOTTOM_LEFT))
                    check(r.left == 0f)
                else check(abs(r.right - w) < .001f)
                if (preset in listOf(TouchAreaPreset.TOP_LEFT, TouchAreaPreset.TOP_RIGHT))
                    check(r.top == 0f)
                else check(abs(r.bottom - h) < .001f)
            }
        }
    }
    test("moving a region preserves its size and stops at screen edges") {
        val m = TabletMode().withPreset(TouchAreaPreset.BOTTOM_RIGHT)
        val moved = m.adjustArea(TouchAreaHandle.MOVE, -.2f, -.3f)
        val r = moved.bounds(1000f, 1000f)
        check(abs(r.left - 400f) < .001f && abs(r.top - 250f) < .001f)
        check(abs(moved.width - m.width) < .00001f && abs(moved.height - m.height) < .00001f)
        val corner = moved.adjustArea(TouchAreaHandle.MOVE, -10f, 10f).bounds(1000f, 1000f)
        check(corner.left == 0f && abs(corner.bottom - 1000f) < .001f)
    }
    test("resizing any corner keeps the opposite corner fixed") {
        val m =
            TabletMode(width = .4f, height = .4f, horizontalPosition = .5f, verticalPosition = .5f)
        val original = m.bounds(1f, 1f)
        for (handle in TouchAreaHandle.entries.filter { it != TouchAreaHandle.MOVE }) {
            val r = m.adjustArea(handle, .1f, .05f).bounds(1f, 1f)
            if (handle in listOf(TouchAreaHandle.TOP_LEFT, TouchAreaHandle.BOTTOM_LEFT))
                check(abs(r.right - original.right) < .00001f)
            else check(abs(r.left - original.left) < .00001f)
            if (handle in listOf(TouchAreaHandle.TOP_LEFT, TouchAreaHandle.TOP_RIGHT))
                check(abs(r.bottom - original.bottom) < .00001f)
            else check(abs(r.top - original.top) < .00001f)
        }
    }
    test("repeated resize and move cannot invert a region or move it off screen") {
        var m = TabletMode().withPreset(TouchAreaPreset.BOTTOM_RIGHT)
        val random = java.util.Random(7)
        repeat(2000) {
            val handle = TouchAreaHandle.entries[random.nextInt(TouchAreaHandle.entries.size)]
            m = m.adjustArea(handle, random.nextFloat() * 4f - 2f, random.nextFloat() * 4f - 2f)
            val r = m.bounds(1f, 1f)
            check(
                r.left >= -.00001f &&
                    r.top >= -.00001f &&
                    r.right <= 1.00001f &&
                    r.bottom <= 1.00001f
            )
            check(r.right - r.left >= .14999f && r.bottom - r.top >= .14999f)
        }
    }
    test("full width and nonfinite drag deltas keep geometry finite") {
        val m =
            TabletMode(width = 1f, height = 1f)
                .adjustArea(TouchAreaHandle.MOVE, Float.NaN, Float.POSITIVE_INFINITY)
        check(m.bounds(1000f, 600f) == TouchBounds(0f, 0f, 1000f, 600f))
        val resized = m.adjustArea(TouchAreaHandle.TOP_LEFT, .2f, .3f)
        val r = resized.bounds(1000f, 600f)
        check(abs(r.right - 1000f) < .001f && abs(r.bottom - 600f) < .001f)
    }
    test("fullscreen preset preserves the custom rectangle for toggling back") {
        val original =
            TabletMode(width = .3f, height = .5f, horizontalPosition = .8f, verticalPosition = .9f)
        val full = original.withPreset(TouchAreaPreset.FULL_SCREEN)
        check(full.bounds(640f, 360f) == TouchBounds(0f, 0f, 640f, 360f))
        check(full.copy(restrictTouch = true) == original)
    }
    test("outside palm stays ignored even when it later slides inside") {
        val g = TabletTouchGate()
        check(g.send(DOWN, 8, p(8, 50f)) == null)
        check(g.send(MOVE, 8, p(8)) == null)
        check(g.send(UP, 8, p(8)) == null)
    }
    test("finger can start after a palm already rests outside") {
        val g = TabletTouchGate()
        g.send(DOWN, 8, p(8, 50f))
        checkDispatch(g.send(POINTER_DOWN, 3, p(8, 50f), p(3)), DOWN, 3)
        checkDispatch(g.send(MOVE, 8, p(8, 50f), p(3, 600f)), MOVE, 3)
        checkDispatch(g.send(POINTER_UP, 3, p(8, 50f), p(3, 600f)), UP, 3)
        check(g.send(MOVE, 8, p(8, 50f)) == null)
        checkDispatch(g.send(POINTER_DOWN, 7, p(8, 50f), p(7)), DOWN, 7)
        checkDispatch(g.send(POINTER_UP, 7, p(8, 50f), p(7)), UP, 7)
    }
    test("palm arriving after the finger does not become a second gesture finger") {
        val g = TabletTouchGate()
        g.send(DOWN, 2, p(2))
        checkDispatch(g.send(POINTER_DOWN, 31, p(2), p(31, 50f)), MOVE, 2)
        checkDispatch(g.send(MOVE, 2, p(31, 50f), p(2, 650f)), MOVE, 2)
        checkDispatch(g.send(POINTER_UP, 31, p(2, 650f), p(31, 50f)), MOVE, 2)
        checkDispatch(g.send(UP, 2, p(2, 650f)), UP, 2)
        check(g.canceledGestures == 0L && g.filteredEvents == 3L)
    }
    test("pointer identities survive index reorder and middle finger lift") {
        val g = TabletTouchGate()
        g.send(DOWN, 31, p(31, 50f))
        g.send(POINTER_DOWN, 9, p(31, 50f), p(9))
        val d = g.send(POINTER_DOWN, 2, p(31, 50f), p(2, 600f), p(9))
        checkDispatch(d, POINTER_DOWN, 9, 2)
        check(d!!.actionPointerId == 2)
        checkDispatch(g.send(POINTER_UP, 9, p(2, 600f), p(31, 50f), p(9)), POINTER_UP, 9, 2)
        checkDispatch(g.send(MOVE, 2, p(31, 50f), p(2, 620f)), MOVE, 2)
    }
    test("four intentional fingers remain available with a fifth outside contact") {
        val g = TabletTouchGate()
        val points = mutableListOf(p(31, 50f))
        g.send(DOWN, 31, *points.toTypedArray())
        for (id in 1..4) {
            points += p(id, 300f + id * 60f)
            checkDispatch(
                g.send(POINTER_DOWN, id, *points.toTypedArray()),
                if (id == 1) DOWN else POINTER_DOWN,
                *(1..id).toList().toIntArray(),
            )
        }
        checkDispatch(g.send(MOVE, 31, *points.toTypedArray()), MOVE, 1, 2, 3, 4)
    }
    test("selected finger crossing the boundary cancels once and cannot reenter") {
        val g = TabletTouchGate()
        g.send(DOWN, 7, p(7))
        checkDispatch(g.send(MOVE, 7, p(7, 950f)), CANCEL, 7)
        check(g.send(MOVE, 7, p(7)) == null)
        check(g.send(UP, 7, p(7)) == null)
        check(g.canceledGestures == 1L)
    }
    test("lifting outside at the boundary cannot cause an accidental tap") {
        val g = TabletTouchGate()
        g.send(DOWN, 2, p(2))
        checkDispatch(g.send(UP, 2, p(2, 950f)), CANCEL, 2)
    }
    test("palm may stay down while a new finger restarts after cancellation") {
        val g = TabletTouchGate()
        g.send(DOWN, 8, p(8, 50f))
        g.send(POINTER_DOWN, 4, p(8, 50f), p(4))
        checkDispatch(g.send(MOVE, 8, p(8, 50f), p(4, 950f)), CANCEL, 4)
        check(g.send(POINTER_UP, 4, p(8, 50f), p(4, 950f)) == null)
        checkDispatch(g.send(POINTER_DOWN, 1, p(8, 50f), p(1)), DOWN, 1)
    }
    test("controls work while a palm rests outside and cannot leak into pad") {
        val g = TabletTouchGate()
        g.send(DOWN, 8, p(8, 50f))
        checkDispatch(g.send(POINTER_DOWN, 2, p(8, 50f), p(2, 800f, 30f)), DOWN, 2)
        checkDispatch(g.send(POINTER_UP, 2, p(8, 50f), p(2, 800f, 30f)), UP, 2)
        g.send(POINTER_DOWN, 2, p(8, 50f), p(2, 800f, 30f))
        checkDispatch(g.send(MOVE, 8, p(8, 50f), p(2, 800f, 500f)), CANCEL, 2)
    }
    test("lost contact or system cancel ends the selected gesture") {
        val g = TabletTouchGate()
        g.send(DOWN, 1, p(1))
        checkDispatch(g.send(CANCEL, 1, p(1)), CANCEL, 1)
        check(g.send(MOVE, 1, p(1)) == null)
        g.send(DOWN, 1, p(1))
        checkDispatch(g.send(MOVE, 2, p(2, 50f)), CANCEL, 2)
    }
    test("reset cannot resume an old held contact") {
        val g = TabletTouchGate()
        g.send(DOWN, 1, p(1))
        g.reset()
        check(g.send(MOVE, 1, p(1)) == null)
        check(!TouchBounds.EMPTY.contains(0f, 0f))
    }
    test("brightness override remains restricted to focused foreground trackpad") {
        val m = TabletMode()
        check(m.brightnessOverride(true, true, false) == 0f)
        for (resumed in listOf(false, true)) for (focus in listOf(false, true)) for (editing in
            listOf(false, true)) {
            if (!resumed || !focus || editing)
                check(m.brightnessOverride(resumed, focus, editing) == -1f)
        }
        check(m.copy(minimumBrightness = false).brightnessOverride(true, true, false) == -1f)
    }
    test("filtered palm plus moving finger produces mouse movement, not scroll or pinch") {
        val g = TabletTouchGate()
        val movement = mutableListOf<Pair<Int, Int>>()
        val actions = mutableListOf<String>()
        val detector =
            EnhancedGestureDetector(
                onMove = { x, y -> movement += x to y },
                onLeftClick = { actions += "left" },
                onRightClick = { actions += "right" },
                onMiddleClick = {},
                onScroll = { actions += "scroll" },
                onThreeFingerSwipeUp = {},
                onThreeFingerSwipeDown = {},
                onThreeFingerSwipeLeft = {},
                onThreeFingerSwipeRight = {},
                onFourFingerSwipeLeft = {},
                onFourFingerSwipeRight = {},
                onPinchZoom = { actions += "pinch" },
                onDragStart = { actions += "drag-start" },
                onDragEnd = { actions += "drag-end" },
            )
        fun send(a: TabletTouchGate.Action, id: Int, vararg points: Point) {
            val d = g.send(a, id, *points) ?: return
            val kind =
                when (d.action) {
                    DOWN -> 0
                    UP -> 1
                    MOVE -> 2
                    CANCEL -> 3
                    POINTER_DOWN -> 5
                    POINTER_UP -> 6
                }
            val selected =
                d.pointerIds.map { n -> points.first { it.id == n }.let { it.x to it.y } }
            detector.handleTouchEvent(
                MotionEvent(kind, selected, d.pointerIds.indexOf(d.actionPointerId))
            )
        }
        send(DOWN, 31, p(31, 50f))
        send(POINTER_DOWN, 7, p(31, 50f), p(7))
        send(MOVE, 31, p(31, 50f), p(7, 530f))
        send(POINTER_UP, 7, p(31, 50f), p(7, 530f))
        check(movement.sumOf { it.first } == 75 && actions.isEmpty())
        send(POINTER_DOWN, 3, p(31, 50f), p(3))
        Handler.advance(250)
        send(MOVE, 31, p(31, 50f), p(3, 950f))
        check(actions == listOf("drag-start", "drag-end"))
        detector.reset()
    }
    println("$count tablet checks passed")
}
