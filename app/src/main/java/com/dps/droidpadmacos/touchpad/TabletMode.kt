package com.dps.droidpadmacos.touchpad

data class TouchBounds(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    fun contains(x: Float, y: Float): Boolean =
        right > left && bottom > top && x >= left && x < right && y >= top && y < bottom

    companion object {
        val EMPTY = TouchBounds(0f, 0f, 0f, 0f)
    }
}

enum class TouchAreaPreset {
    FULL_SCREEN,
    TOP_LEFT,
    TOP_RIGHT,
    CENTER,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
}

enum class TouchAreaHandle {
    MOVE,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
}

data class TabletMode(
    val restrictTouch: Boolean = true,
    val width: Float = 0.65f,
    val height: Float = 0.65f,
    val horizontalPosition: Float = 0.5f,
    val verticalPosition: Float = 0.5f,
    val minimumBrightness: Boolean = true,
    val twoFingerNavigation: Boolean = true,
    val pinchZoom: Boolean = true,
    val idleLatencyProtection: Boolean = false,
) {
    fun normalized() =
        copy(
            width = width.finiteOr(0.65f).coerceIn(MIN_AREA_FRACTION, 1f),
            height = height.finiteOr(0.65f).coerceIn(MIN_AREA_FRACTION, 1f),
            horizontalPosition = horizontalPosition.finiteOr(0.5f).coerceIn(0f, 1f),
            verticalPosition = verticalPosition.finiteOr(0.5f).coerceIn(0f, 1f),
        )

    fun withPreset(preset: TouchAreaPreset): TabletMode =
        when (preset) {
            TouchAreaPreset.FULL_SCREEN -> copy(restrictTouch = false)
            TouchAreaPreset.CENTER ->
                copy(
                    restrictTouch = true,
                    width = .65f,
                    height = .65f,
                    horizontalPosition = .5f,
                    verticalPosition = .5f,
                )
            else ->
                copy(
                    restrictTouch = true,
                    width = .4f,
                    height = .45f,
                    horizontalPosition =
                        if (
                            preset == TouchAreaPreset.TOP_LEFT ||
                                preset == TouchAreaPreset.BOTTOM_LEFT
                        )
                            0f
                        else 1f,
                    verticalPosition =
                        if (
                            preset == TouchAreaPreset.TOP_LEFT ||
                                preset == TouchAreaPreset.TOP_RIGHT
                        )
                            0f
                        else 1f,
                )
        }

    /** Deltas and bounds use fractions of the current usable view, in its current orientation. */
    fun adjustArea(handle: TouchAreaHandle, deltaX: Float, deltaY: Float): TabletMode {
        val s = normalized()
        val r = s.copy(restrictTouch = true).bounds(1f, 1f)
        val dx = deltaX.finiteOr(0f)
        val dy = deltaY.finiteOr(0f)
        var left = r.left
        var right = r.right
        var top = r.top
        var bottom = r.bottom
        when (handle) {
            TouchAreaHandle.MOVE -> {
                left = (left + dx).coerceIn(0f, 1f - s.width)
                top = (top + dy).coerceIn(0f, 1f - s.height)
                right = left + s.width
                bottom = top + s.height
            }
            else -> {
                if (handle == TouchAreaHandle.TOP_LEFT || handle == TouchAreaHandle.BOTTOM_LEFT)
                    left = (left + dx).coerceIn(0f, right - MIN_AREA_FRACTION)
                else right = (right + dx).coerceIn(left + MIN_AREA_FRACTION, 1f)
                if (handle == TouchAreaHandle.TOP_LEFT || handle == TouchAreaHandle.TOP_RIGHT)
                    top = (top + dy).coerceIn(0f, bottom - MIN_AREA_FRACTION)
                else bottom = (bottom + dy).coerceIn(top + MIN_AREA_FRACTION, 1f)
            }
        }
        val w = (right - left).coerceIn(MIN_AREA_FRACTION, 1f)
        val h = (bottom - top).coerceIn(MIN_AREA_FRACTION, 1f)
        return s.copy(
                restrictTouch = true,
                width = w,
                height = h,
                horizontalPosition = if (w < 1f) left / (1f - w) else s.horizontalPosition,
                verticalPosition = if (h < 1f) top / (1f - h) else s.verticalPosition,
            )
            .normalized()
    }

    fun bounds(availableWidth: Float, availableHeight: Float): TouchBounds {
        val s = normalized()
        val w = availableWidth.coerceAtLeast(0f)
        val h = availableHeight.coerceAtLeast(0f)
        if (!s.restrictTouch) return TouchBounds(0f, 0f, w, h)
        val left = w * (1f - s.width) * s.horizontalPosition
        val top = h * (1f - s.height) * s.verticalPosition
        return TouchBounds(left, top, left + w * s.width, top + h * s.height)
    }

    fun brightnessOverride(resumed: Boolean, focused: Boolean, editing: Boolean): Float =
        if (minimumBrightness && resumed && focused && !editing) 0f else -1f

    private fun Float.finiteOr(fallback: Float) = if (isFinite()) this else fallback

    companion object {
        const val MIN_AREA_FRACTION = .15f

        fun defaultForScreen(smallestWidthDp: Int): TabletMode =
            TabletMode()
                .withPreset(
                    if (smallestWidthDp >= 600) TouchAreaPreset.BOTTOM_RIGHT
                    else TouchAreaPreset.FULL_SCREEN
                )
    }
}

/** Select contacts by where each one starts, so a resting palm outside cannot join the pad. */
class TabletTouchGate {
    enum class Action {
        DOWN,
        MOVE,
        POINTER_DOWN,
        POINTER_UP,
        UP,
        CANCEL,
    }

    data class Point(val id: Int, val x: Float, val y: Float)

    data class Dispatch(val action: Action, val pointerIds: List<Int>, val actionPointerId: Int)

    private enum class Route {
        NONE,
        PAD,
        CONTROLS,
    }

    private var route = Route.NONE
    private val selected = linkedSetOf<Int>()
    var forwardedEvents = 0L
        private set

    var ignoredEvents = 0L
        private set

    var canceledGestures = 0L
        private set

    var filteredEvents = 0L
        private set

    var lastRawPointerCount = 0
        private set

    var lastDispatchedPointerCount = 0
        private set

    fun evaluate(
        action: Action,
        actionPointerId: Int,
        points: List<Point>,
        pad: TouchBounds,
        controls: TouchBounds,
    ): Dispatch? {
        lastRawPointerCount = points.size
        if (action == Action.DOWN) reset()
        val output = select(action, actionPointerId, points, pad, controls)
        when {
            output == null -> ignoredEvents++
            output.action == Action.CANCEL -> canceledGestures++
            else -> forwardedEvents++
        }
        if (output != null) {
            lastDispatchedPointerCount = output.pointerIds.size
            if (output.pointerIds.size < points.size) filteredEvents++
        }
        if (action == Action.UP || action == Action.CANCEL) reset()
        return output
    }

    private fun select(
        action: Action,
        actionPointerId: Int,
        points: List<Point>,
        pad: TouchBounds,
        controls: TouchBounds,
    ): Dispatch? {
        if (action == Action.CANCEL) return cancel(points)

        // A selected finger leaving the region cancels its gesture, including a held drag.
        // Existing ignored contacts never become active just by sliding into the region.
        val bounds = if (route == Route.CONTROLS) controls else pad
        if (selected.any { id -> points.none { it.id == id && bounds.contains(it.x, it.y) } }) {
            return cancel(points)
        }

        if (action == Action.DOWN || action == Action.POINTER_DOWN) {
            val added = points.firstOrNull { it.id == actionPointerId }
            if (added != null) {
                if (route == Route.NONE) {
                    route =
                        when {
                            controls.contains(added.x, added.y) -> Route.CONTROLS
                            pad.contains(added.x, added.y) -> Route.PAD
                            else -> Route.NONE
                        }
                    if (route != Route.NONE) {
                        selected.add(added.id)
                        return Dispatch(Action.DOWN, selected.toList(), added.id)
                    }
                } else if (route == Route.PAD && pad.contains(added.x, added.y)) {
                    selected.add(added.id)
                    return Dispatch(Action.POINTER_DOWN, selected.toList(), added.id)
                }
            }
        }

        if (selected.isEmpty()) return null
        if ((action == Action.UP || action == Action.POINTER_UP) && actionPointerId in selected) {
            val ids = selected.toList()
            val outputAction = if (ids.size == 1) Action.UP else Action.POINTER_UP
            selected.remove(actionPointerId)
            if (selected.isEmpty()) route = Route.NONE
            return Dispatch(outputAction, ids, actionPointerId)
        }
        // Birth/death of an ignored contact must never change the gesture's finger count.
        return Dispatch(Action.MOVE, selected.toList(), selected.first())
    }

    private fun cancel(points: List<Point>): Dispatch? {
        if (selected.isEmpty()) {
            reset()
            return null
        }
        val ids =
            selected
                .filter { id -> points.any { it.id == id } }
                .ifEmpty { points.take(1).map { it.id } }
        reset()
        return if (ids.isEmpty()) null else Dispatch(Action.CANCEL, ids, ids.first())
    }

    fun reset() {
        route = Route.NONE
        selected.clear()
    }
}
