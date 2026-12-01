import android.os.Handler
import android.view.MotionEvent
import com.dps.droidpadmacos.touchpad.EnhancedGestureDetector
import kotlin.math.abs

private class Probe(navigationEnabled: Boolean = true, density: Float = 1f) {
    val movement = mutableListOf<Pair<Int, Int>>()
    val actions = mutableListOf<String>()
    val zoomScales = mutableListOf<Float>()
    val detector =
        EnhancedGestureDetector(
            onMove = { x, y -> movement += x to y },
            onLeftClick = { actions += "left" },
            onRightClick = { actions += "right" },
            onMiddleClick = { actions += "middle" },
            onScroll = { actions += "scroll:$it" },
            onThreeFingerSwipeUp = { actions += "three-up" },
            onThreeFingerSwipeDown = { actions += "three-down" },
            onThreeFingerSwipeLeft = { actions += "three-left" },
            onThreeFingerSwipeRight = { actions += "three-right" },
            onFourFingerSwipeLeft = { actions += "four-left" },
            onFourFingerSwipeRight = { actions += "four-right" },
            onPinchZoom = {
                actions += "pinch"
                zoomScales += it
            },
            onDragStart = { actions += "drag-start" },
            onDragEnd = { actions += "drag-end" },
            onTwoFingerSwipeRight = { actions += "back" },
            onTwoFingerSwipeLeft = { actions += "forward" },
            twoFingerNavigationEnabled = navigationEnabled,
            touchDensity = density,
        )

    fun event(action: Int, vararg points: Pair<Float, Float>) {
        detector.handleTouchEvent(MotionEvent(action, points.toList()))
    }

    fun move(x: Float, y: Float = 0f) = event(MotionEvent.ACTION_MOVE, x to y)

    fun xTotal() = movement.sumOf { it.first }

    fun startPair() {
        event(MotionEvent.ACTION_DOWN, 0f to 0f)
        event(MotionEvent.ACTION_POINTER_DOWN, 0f to 0f, 100f to 0f)
    }

    fun pairMove(x: Float, y: Float = 0f) = event(MotionEvent.ACTION_MOVE, x to y, x + 100f to y)

    fun endPair(x: Float, y: Float = 0f) {
        event(MotionEvent.ACTION_POINTER_UP, x to y, x + 100f to y)
        event(MotionEvent.ACTION_UP, x + 100f to y)
    }
}

fun main() {
    var checks = 0
    fun checkCase(
        name: String,
        navigationEnabled: Boolean = true,
        density: Float = 1f,
        body: (Probe) -> Unit,
    ) {
        Handler.clear()
        val p = Probe(navigationEnabled, density)
        body(p)
        p.detector.reset()
        println("PASS $name")
        checks++
    }
    checkCase("pointer starts before the old 15-pixel threshold") { p ->
        p.event(MotionEvent.ACTION_DOWN, 0f to 0f)
        p.move(7f)
        check(p.xTotal() in 17..18) { "No pointer response at 7 pixels: ${p.movement}" }
        p.move(8f)
        check(p.xTotal() == 20) { "Initial movement was lost: ${p.movement}" }
        p.event(MotionEvent.ACTION_UP, 8f to 0f)
        check("left" !in p.actions)
    }
    checkCase("slow unbuffered movement retains fractional pixels") { p ->
        p.event(MotionEvent.ACTION_DOWN, 0f to 0f)
        p.move(8f)
        val before = p.xTotal()
        for (i in 1..100) p.move(8f + i * 0.08f)
        check(abs(p.xTotal() - before - 20) <= 1) { "Small deltas lost: ${p.xTotal() - before}" }
    }
    checkCase("negative and reversing motion conserve distance") { p ->
        p.event(MotionEvent.ACTION_DOWN, 0f to 0f)
        p.move(-8f)
        for (i in 1..100) p.move(-8f + i * 0.08f)
        check(abs(p.xTotal()) <= 1) { "Reversal drift: ${p.xTotal()}" }
    }
    checkCase("tap jitter remains a click") { p ->
        p.event(MotionEvent.ACTION_DOWN, 0f to 0f)
        p.move(3f, 2f)
        p.event(MotionEvent.ACTION_UP, 3f to 2f)
        check(p.actions == listOf("left") && p.movement.isEmpty())
    }
    checkCase("hold-to-drag still presses and releases") { p ->
        p.event(MotionEvent.ACTION_DOWN, 0f to 0f)
        Handler.advance(250)
        p.move(1f)
        p.event(MotionEvent.ACTION_UP, 1f to 0f)
        check(p.actions == listOf("drag-start", "drag-end"))
        check(p.movement.isNotEmpty())
    }
    checkCase("two-finger tap and scroll still work") { p ->
        p.event(MotionEvent.ACTION_DOWN, 0f to 0f)
        p.event(MotionEvent.ACTION_POINTER_DOWN, 0f to 0f, 50f to 0f)
        p.event(MotionEvent.ACTION_POINTER_UP, 0f to 0f, 50f to 0f)
        p.event(MotionEvent.ACTION_UP, 50f to 0f)
        check(p.actions == listOf("right"))
        p.actions.clear()
        p.event(MotionEvent.ACTION_DOWN, 0f to 0f)
        p.event(MotionEvent.ACTION_POINTER_DOWN, 0f to 0f, 50f to 0f)
        p.event(MotionEvent.ACTION_MOVE, 0f to 20f, 50f to 20f)
        check(p.actions == listOf("scroll:-2"))
    }
    checkCase("three- and four-finger swipe callbacks unchanged") { p ->
        p.event(MotionEvent.ACTION_DOWN, 0f to 200f)
        p.event(MotionEvent.ACTION_POINTER_DOWN, 0f to 200f, 50f to 200f, 100f to 200f)
        p.event(MotionEvent.ACTION_MOVE, 0f to 0f, 50f to 0f, 100f to 0f)
        check(p.actions == listOf("three-up"))
        p.detector.reset()
        p.actions.clear()
        p.event(MotionEvent.ACTION_DOWN, 200f to 0f)
        p.event(MotionEvent.ACTION_POINTER_DOWN, 200f to 0f, 250f to 0f, 300f to 0f, 350f to 0f)
        p.event(MotionEvent.ACTION_MOVE, 0f to 0f, 50f to 0f, 100f to 0f, 150f to 0f)
        check(p.actions == listOf("four-left"))
    }
    checkCase("cancel clears pending drag timer") { p ->
        p.event(MotionEvent.ACTION_DOWN, 0f to 0f)
        p.event(MotionEvent.ACTION_CANCEL, 0f to 0f)
        Handler.advance(300)
        check(p.actions.isEmpty())
    }
    checkCase("leaving the touch region releases an active drag") { p ->
        p.event(MotionEvent.ACTION_DOWN, 0f to 0f)
        Handler.advance(250)
        p.event(MotionEvent.ACTION_CANCEL, 0f to 0f)
        check(p.actions == listOf("drag-start", "drag-end"))
        p.detector.reset()
        check(p.actions.count { it == "drag-end" } == 1)
    }
    checkCase(
        "two-finger right swipe commits back once on release at tablet density",
        density = 2f,
    ) { p ->
        p.startPair()
        for (i in 1..12) p.pairMove(i * 20f, i.toFloat())
        check(p.actions.isEmpty()) { "Navigation fired before release: ${p.actions}" }
        p.endPair(240f, 12f)
        check(p.actions == listOf("back") && p.movement.isEmpty())
    }
    checkCase("two-finger left swipe commits forward without a right click", density = 2f) { p ->
        p.startPair()
        p.pairMove(-200f)
        p.endPair(-200f)
        check(p.actions == listOf("forward"))
    }
    checkCase("short horizontal movement is neither navigation nor a tap", density = 2f) { p ->
        p.startPair()
        p.pairMove(80f)
        p.endPair(80f)
        check(p.actions.isEmpty())
    }
    checkCase("reversing the swipe before release cancels navigation", density = 2f) { p ->
        p.startPair()
        p.pairMove(240f)
        p.pairMove(30f)
        p.endPair(30f)
        check(p.actions.isEmpty())
    }
    checkCase("vertical scrolling cannot turn into page navigation") { p ->
        p.startPair()
        p.pairMove(0f, 30f)
        p.pairMove(300f, 40f)
        p.endPair(300f, 40f)
        check(p.actions.any { it.startsWith("scroll:") })
        check(p.actions.none { it in listOf("back", "forward", "right") })
    }
    checkCase("pinch followed by horizontal drift never navigates or clicks") { p ->
        p.startPair()
        p.event(MotionEvent.ACTION_MOVE, -50f to 0f, 150f to 0f)
        p.event(MotionEvent.ACTION_MOVE, 150f to 0f, 350f to 0f)
        p.event(MotionEvent.ACTION_POINTER_UP, 150f to 0f, 350f to 0f)
        p.event(MotionEvent.ACTION_UP, 350f to 0f)
        check(p.actions == listOf("pinch"))
    }
    checkCase("an anchored contact and a moving finger are not a two-finger swipe") { p ->
        p.event(MotionEvent.ACTION_DOWN, 0f to 0f)
        p.event(MotionEvent.ACTION_POINTER_DOWN, 0f to 0f, 0f to 600f)
        p.event(MotionEvent.ACTION_MOVE, 0f to 0f, 300f to 600f)
        p.event(MotionEvent.ACTION_POINTER_UP, 0f to 0f, 300f to 600f)
        p.event(MotionEvent.ACTION_UP, 300f to 600f)
        check(p.actions.isEmpty())
    }
    checkCase("adding a third finger cancels the pending two-finger navigation") { p ->
        p.startPair()
        p.pairMove(200f)
        p.event(MotionEvent.ACTION_POINTER_DOWN, 200f to 0f, 300f to 0f, 400f to 0f)
        p.event(MotionEvent.ACTION_POINTER_UP, 200f to 0f, 300f to 0f, 400f to 0f)
        p.endPair(200f)
        check(p.actions.none { it == "back" || it == "forward" })
    }
    checkCase("cancel or leaving the region discards pending navigation") { p ->
        p.startPair()
        p.pairMove(200f)
        p.event(MotionEvent.ACTION_CANCEL, 200f to 0f, 300f to 0f)
        check(p.actions.isEmpty())
        p.startPair()
        p.endPair(0f)
        check(p.actions == listOf("right"))
    }
    checkCase(
        "turning navigation off suppresses swipes while retaining scroll",
        navigationEnabled = false,
    ) { p ->
        p.startPair()
        p.pairMove(200f)
        p.endPair(200f)
        check(p.actions.isEmpty())
        p.startPair()
        p.pairMove(0f, 30f)
        p.endPair(0f, 30f)
        check(p.actions == listOf("scroll:-3"))
    }
    checkCase("next contact pair can navigate again after both fingers lift") { p ->
        p.startPair()
        p.pairMove(200f)
        p.endPair(200f)
        p.startPair()
        p.pairMove(-200f)
        p.endPair(-200f)
        check(p.actions == listOf("back", "forward"))
    }
    checkCase("opening fingers zooms in by discrete steps without navigation") { p ->
        p.startPair()
        for (i in 1..50) p.event(MotionEvent.ACTION_MOVE, -i.toFloat() to 0f, 100f + i to 0f)
        p.event(MotionEvent.ACTION_POINTER_UP, -50f to 0f, 150f to 0f)
        p.event(MotionEvent.ACTION_UP, 150f to 0f)
        check(p.zoomScales.size in 2..4 && p.zoomScales.all { it > 1f })
        check(p.actions.all { it == "pinch" })
    }
    checkCase("closing fingers zooms out without scrolling or a right click") { p ->
        p.startPair()
        for (i in 1..25) p.event(MotionEvent.ACTION_MOVE, i.toFloat() to 0f, 100f - i to 0f)
        p.event(MotionEvent.ACTION_POINTER_UP, 25f to 0f, 75f to 0f)
        p.event(MotionEvent.ACTION_UP, 75f to 0f)
        check(p.zoomScales.size in 1..3 && p.zoomScales.all { it < 1f })
        check(p.actions.all { it == "pinch" })
    }
    checkCase("stationary pinch and small spacing jitter do not repeat zoom") { p ->
        p.startPair()
        p.event(MotionEvent.ACTION_MOVE, -30f to 0f, 130f to 0f)
        repeat(30) { p.event(MotionEvent.ACTION_MOVE, -31f to 0f, 131f to 0f) }
        check(p.zoomScales.size == 1)
    }
    checkCase("a stationary palm and one moving finger never zoom") { p ->
        p.startPair()
        p.event(MotionEvent.ACTION_MOVE, 0f to 0f, 120f to 0f)
        p.event(MotionEvent.ACTION_MOVE, 0f to 0f, 160f to 0f)
        p.event(MotionEvent.ACTION_POINTER_UP, 0f to 0f, 160f to 0f)
        p.event(MotionEvent.ACTION_UP, 160f to 0f)
        check(p.zoomScales.isEmpty() && p.actions.isEmpty())
    }
    checkCase("reversing a pinch changes zoom direction without navigation") { p ->
        p.startPair()
        p.event(MotionEvent.ACTION_MOVE, -40f to 0f, 140f to 0f)
        p.event(MotionEvent.ACTION_MOVE, 0f to 0f, 100f to 0f)
        p.endPair(0f)
        check(p.zoomScales.size == 2 && p.zoomScales[0] > 1f && p.zoomScales[1] < 1f)
        check(p.actions == listOf("pinch", "pinch"))
    }
    checkCase("slight palm drift plus a large finger movement never zooms", density = 2f) { p ->
        p.startPair()
        for (i in 1..30) p.event(MotionEvent.ACTION_MOVE, -i / 3f to 0f, 100f + i * 10f to 0f)
        p.event(MotionEvent.ACTION_POINTER_UP, -10f to 0f, 400f to 0f)
        p.event(MotionEvent.ACTION_UP, 400f to 0f)
        check(p.actions.isEmpty())
    }
    checkCase(
        "uneven hand drift is rejected even above absolute travel thresholds",
        density = 2f,
    ) { p ->
        p.startPair()
        p.event(MotionEvent.ACTION_MOVE, -30f to 0f, 400f to 0f)
        p.event(MotionEvent.ACTION_POINTER_UP, -30f to 0f, 400f to 0f)
        p.event(MotionEvent.ACTION_UP, 400f to 0f)
        check(p.actions.isEmpty())
    }
    checkCase("small symmetric spacing changes do not begin zoom", density = 2f) { p ->
        p.startPair()
        p.event(MotionEvent.ACTION_MOVE, -25f to 0f, 125f to 0f)
        p.event(MotionEvent.ACTION_POINTER_UP, -25f to 0f, 125f to 0f)
        p.event(MotionEvent.ACTION_UP, 125f to 0f)
        check(p.actions.isEmpty())
    }
    checkCase("intentional pinch at tablet density still zooms both ways", density = 2f) { p ->
        p.event(MotionEvent.ACTION_DOWN, 0f to 0f)
        p.event(MotionEvent.ACTION_POINTER_DOWN, 0f to 0f, 200f to 0f)
        for (i in 1..20) p.event(MotionEvent.ACTION_MOVE, -i * 5f to 0f, 200f + i * 5f to 0f)
        check(p.zoomScales.size == 3 && p.zoomScales.all { it > 1f })
        for (i in 1..20) p.event(MotionEvent.ACTION_MOVE, -100f + i * 5f to 0f, 300f - i * 5f to 0f)
        check(p.zoomScales.any { it < 1f } && p.actions.all { it == "pinch" })
    }
    checkCase("after pinch starts one stopped finger cannot keep zooming", density = 2f) { p ->
        p.startPair()
        p.event(MotionEvent.ACTION_MOVE, -40f to 0f, 140f to 0f)
        check(p.zoomScales.size == 1)
        for (i in 1..20) p.event(MotionEvent.ACTION_MOVE, -40f to 0f, 140f + i * 10f to 0f)
        check(p.zoomScales.size == 1)
    }
    checkCase("vertical stationary palm is not a pinch", density = 2f) { p ->
        p.event(MotionEvent.ACTION_DOWN, 0f to 0f)
        p.event(MotionEvent.ACTION_POINTER_DOWN, 0f to 0f, 0f to 200f)
        for (i in 1..20) p.event(MotionEvent.ACTION_MOVE, 0f to 0f, 0f to 200f + i * 10f)
        check(p.zoomScales.isEmpty())
    }
    checkCase("intentional vertical pinch remains available", density = 2f) { p ->
        p.event(MotionEvent.ACTION_DOWN, 0f to 0f)
        p.event(MotionEvent.ACTION_POINTER_DOWN, 0f to 0f, 0f to 200f)
        for (i in 1..20) p.event(MotionEvent.ACTION_MOVE, 0f to -i * 5f, 0f to 200f + i * 5f)
        check(p.zoomScales.size == 3 && p.actions.all { it == "pinch" })
    }
    println(
        "$checks gesture checks passed (host Android event/timer substitutes; device dispatch checked separately)."
    )
}
