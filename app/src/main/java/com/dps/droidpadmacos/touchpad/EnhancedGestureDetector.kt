package com.dps.droidpadmacos.touchpad

import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

class EnhancedGestureDetector(
    private val onMove: (deltaX: Int, deltaY: Int) -> Unit,
    private val onLeftClick: () -> Unit,
    private val onRightClick: () -> Unit,
    private val onMiddleClick: () -> Unit,
    private val onScroll: (deltaY: Int) -> Unit,
    private val onThreeFingerSwipeUp: () -> Unit,
    private val onThreeFingerSwipeDown: () -> Unit,
    private val onThreeFingerSwipeLeft: () -> Unit,
    private val onThreeFingerSwipeRight: () -> Unit,
    private val onFourFingerSwipeLeft: () -> Unit,
    private val onFourFingerSwipeRight: () -> Unit,
    private val onPinchZoom: (scale: Float) -> Unit,
    private val onDragStart: () -> Unit = {},  // Called when drag begins (press button)
    private val onDragEnd: () -> Unit = {},    // Called when drag ends (release button)
    private val onTwoFingerSwipeLeft: () -> Unit = {},
    private val onTwoFingerSwipeRight: () -> Unit = {},
    private val twoFingerNavigationEnabled: Boolean = true,
    touchDensity: Float = 1f
) {

    private var lastX = 0f
    private var lastY = 0f
    private var touchStartX = 0f
    private var touchStartY = 0f
    private var isMoving = false
    private var touchStartTime = 0L
    private var initialPointerCount = 0
    private var isScrolling = false
    private var lastScrollY = 0f
    private var isGesturing = false
    private var isDragging = false  // Track if we're in drag mode
    private var pendingMoveX = 0f
    private var pendingMoveY = 0f

    private enum class TwoFingerGesture { PENDING, SCROLL, PINCH, HORIZONTAL }
    private var twoFingerGesture = TwoFingerGesture.PENDING
    private var twoFingerMoved = false
    private var twoFingerEnded = false
    private var twoFingerStartX = 0f
    private var twoFingerStartY = 0f
    private var firstFingerStartX = 0f
    private var secondFingerStartX = 0f
    private val twoFingerSlop = 8f * touchDensity.coerceAtLeast(1f)
    private val navigationThreshold = 64f * touchDensity.coerceAtLeast(1f)
    private val horizontalDominance = 1.5f
    private val pinchStartDistance = 32f * touchDensity.coerceAtLeast(1f)
    private val pinchStartFingerTravel = 12f * touchDensity.coerceAtLeast(1f)
    private val pinchStepFingerTravel = 8f * touchDensity.coerceAtLeast(1f)

    // For three/four finger gestures
    private var gestureStartX = 0f
    private var gestureStartY = 0f

    // For pinch zoom
    private var initialDistance = 0f
    private var pinchFirstX = 0f
    private var pinchFirstY = 0f
    private var pinchSecondX = 0f
    private var pinchSecondY = 0f

    // Handler for drag timer
    private val handler = Handler(Looper.getMainLooper())
    private val dragTimer = Runnable {
        // Timer fired - start drag if finger is still down and hasn't moved much
        if (!isMoving && !isDragging) {
            isDragging = true
            onDragStart()
        }
    }

    // Sensitivity settings
    private var movementSensitivity = 2.5f
    private var scrollSensitivity = 1.0f

    // Thresholds
    private val tapTimeThreshold = 200L
    private val tapMovementThreshold = 6f  // Start pointer movement sooner; ignore small tap jitter.
    private val dragTimeThreshold = 250L    // Hold for 250ms to start dragging
    private val gestureThreshold = 100f

    fun handleTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                handleActionDown(event)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                handlePointerDown(event)
            }
            MotionEvent.ACTION_MOVE -> {
                handleActionMove(event)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                handleActionUp(event)
            }
            MotionEvent.ACTION_CANCEL -> {
                reset()
            }
        }
        return true
    }

    private fun handleActionDown(event: MotionEvent) {
        lastX = event.x
        lastY = event.y
        touchStartX = event.x
        touchStartY = event.y
        touchStartTime = System.currentTimeMillis()
        initialPointerCount = 1
        isMoving = false
        isScrolling = false
        isGesturing = false
        isDragging = false
        pendingMoveX = 0f
        pendingMoveY = 0f
        twoFingerMoved = false
        twoFingerEnded = false
        twoFingerGesture = TwoFingerGesture.PENDING

        // Start drag timer - will trigger after dragTimeThreshold if finger stays down
        handler.postDelayed(dragTimer, dragTimeThreshold)
    }

    private fun handlePointerDown(event: MotionEvent) {
        // Cancel drag timer when second finger goes down
        handler.removeCallbacks(dragTimer)
        if (isDragging) {
            onDragEnd()
            isDragging = false
        }
        if (event.pointerCount > 2) twoFingerEnded = true

        when (event.pointerCount) {
            2 -> {
                initialPointerCount = 2
                isScrolling = false
                twoFingerMoved = false
                twoFingerEnded = false
                twoFingerGesture = TwoFingerGesture.PENDING
                twoFingerStartX = calculateAverageX(event)
                twoFingerStartY = calculateAverageY(event)
                firstFingerStartX = event.getX(0)
                secondFingerStartX = event.getX(1)
                lastScrollY = calculateAverageY(event)
                touchStartTime = System.currentTimeMillis()
                rememberPinchPositions(event)
            }
            3 -> {
                initialPointerCount = 3
                isGesturing = false
                gestureStartX = calculateAverageX(event)
                gestureStartY = calculateAverageY(event)
                touchStartTime = System.currentTimeMillis()
            }
            4 -> {
                initialPointerCount = 4
                isGesturing = false
                gestureStartX = calculateAverageX(event)
                touchStartTime = System.currentTimeMillis()
            }
        }
    }

    private fun handleActionMove(event: MotionEvent) {
        when (event.pointerCount) {
            1 -> handleSingleFingerMove(event)
            2 -> handleTwoFingerMove(event)
            3 -> handleThreeFingerMove(event)
            4 -> handleFourFingerMove(event)
        }
    }

    private fun handleSingleFingerMove(event: MotionEvent) {
        if (initialPointerCount != 1) return

        val currentX = event.x
        val currentY = event.y

        // Check total movement from start to determine if this is a tap or movement
        val totalDeltaX = abs(currentX - touchStartX)
        val totalDeltaY = abs(currentY - touchStartY)
        val totalMovement = sqrt(totalDeltaX * totalDeltaX + totalDeltaY * totalDeltaY)

        // If user moves beyond threshold before drag timer fires, cancel drag and just move cursor
        if (!isDragging && !isMoving && totalMovement > tapMovementThreshold) {
            // Cancel drag timer - user is moving cursor, not dragging
            handler.removeCallbacks(dragTimer)
            isMoving = true
            // Include the movement used to cross the activation threshold.
            lastX = touchStartX
            lastY = touchStartY
        }

        // If already dragging, mark as moving to prevent click on release
        if (isDragging) {
            isMoving = true
        }

        // Send movement if we're moving or dragging
        val deltaX = (currentX - lastX) * movementSensitivity
        val deltaY = (currentY - lastY) * movementSensitivity

        if (isMoving || isDragging) {
            // Unbuffered input can contain many subpixel deltas. Keep the remainder
            // instead of dropping slow motion whenever a sample rounds to zero.
            pendingMoveX += deltaX
            pendingMoveY += deltaY
            val sendX = pendingMoveX.roundToInt()
            val sendY = pendingMoveY.roundToInt()
            if (sendX != 0 || sendY != 0) {
                pendingMoveX -= sendX
                pendingMoveY -= sendY
                onMove(sendX, sendY)
            }
        }

        lastX = currentX
        lastY = currentY
    }

    private fun handleTwoFingerMove(event: MotionEvent) {
        if (initialPointerCount != 2 || event.pointerCount < 2 || twoFingerEnded) return

        val deltaX = calculateAverageX(event) - twoFingerStartX
        val deltaY = calculateAverageY(event) - twoFingerStartY
        val firstDeltaX = event.getX(0) - firstFingerStartX
        val secondDeltaX = event.getX(1) - secondFingerStartX
        val currentDistance = calculateDistance(event)
        val distanceDelta = currentDistance - initialDistance
        if (abs(deltaX) > twoFingerSlop || abs(deltaY) > twoFingerSlop || abs(distanceDelta) > 20f) {
            twoFingerMoved = true
        }

        // Lock intent for this contact pair. Scrolling or pinching must never
        // turn into page navigation when the fingers drift sideways later.
        if (twoFingerGesture == TwoFingerGesture.PENDING) {
            twoFingerGesture = when {
                abs(distanceDelta) >= maxOf(pinchStartDistance, initialDistance * .2f) &&
                    abs(distanceDelta) > maxOf(abs(deltaX), abs(deltaY)) &&
                    bothFingersPinching(event, pinchStartFingerTravel) ->
                    TwoFingerGesture.PINCH
                abs(deltaX) > twoFingerSlop && abs(deltaX) > abs(deltaY) * horizontalDominance &&
                    firstDeltaX * deltaX > 0f && secondDeltaX * deltaX > 0f &&
                    minOf(abs(firstDeltaX), abs(secondDeltaX)) > twoFingerSlop / 2f ->
                    TwoFingerGesture.HORIZONTAL
                abs(deltaY) > twoFingerSlop -> TwoFingerGesture.SCROLL
                else -> TwoFingerGesture.PENDING
            }
        }

        when (twoFingerGesture) {
            TwoFingerGesture.PINCH -> if (initialDistance > 0f) {
                val scale = currentDistance / initialDistance
                // Browser zoom uses discrete shortcuts. Require a meaningful
                // relative change so finger jitter cannot spam zoom commands.
                if ((scale >= 1.2f || scale <= 1f / 1.2f) &&
                    bothFingersPinching(event, pinchStepFingerTravel)) {
                    onPinchZoom(scale)
                    rememberPinchPositions(event)
                }
            }
            TwoFingerGesture.SCROLL -> {
                val currentY = calculateAverageY(event)
                val scrollDelta = (currentY - lastScrollY) * scrollSensitivity
                if (abs(scrollDelta) > 5) {
                    isScrolling = true
                    onScroll((-scrollDelta / 10).roundToInt())
                }
                lastScrollY = currentY
            }
            else -> Unit // Horizontal navigation is committed on release.
        }
    }

    private fun rememberPinchPositions(event: MotionEvent) {
        initialDistance = calculateDistance(event)
        pinchFirstX = event.getX(0)
        pinchFirstY = event.getY(0)
        pinchSecondX = event.getX(1)
        pinchSecondY = event.getY(1)
    }

    private fun bothFingersPinching(event: MotionEvent, minimumTravel: Float): Boolean {
        if (initialDistance <= 0f) return false
        // Project each contact's movement onto the line between the fingers.
        // A stationary or slightly jittering palm plus one moving finger must
        // not qualify, even if their separation changes by a large amount.
        val axisX = (pinchSecondX - pinchFirstX) / initialDistance
        val axisY = (pinchSecondY - pinchFirstY) / initialDistance
        val first = (event.getX(0) - pinchFirstX) * axisX + (event.getY(0) - pinchFirstY) * axisY
        val second = (event.getX(1) - pinchSecondX) * axisX + (event.getY(1) - pinchSecondY) * axisY
        val increasing = calculateDistance(event) > initialDistance
        val opposite = if (increasing) first <= -minimumTravel && second >= minimumTravel
                       else first >= minimumTravel && second <= -minimumTravel
        return opposite && minOf(abs(first), abs(second)) >= maxOf(abs(first), abs(second)) * .3f
    }

    private fun finishTwoFingerGesture(event: MotionEvent) {
        if (initialPointerCount != 2 || twoFingerEnded || event.pointerCount != 2) return
        handleTwoFingerMove(event)
        twoFingerEnded = true
        if (!twoFingerNavigationEnabled || twoFingerGesture != TwoFingerGesture.HORIZONTAL) return
        val deltaX = calculateAverageX(event) - twoFingerStartX
        val deltaY = calculateAverageY(event) - twoFingerStartY
        val firstDelta = event.getX(0) - firstFingerStartX
        val secondDelta = event.getX(1) - secondFingerStartX
        // Both fingers must translate together; an anchored finger or a pinch
        // is not a swipe. Reversing before release can cancel the navigation.
        if (abs(deltaX) < navigationThreshold || abs(deltaX) <= abs(deltaY) * horizontalDominance ||
            firstDelta * deltaX <= 0f || secondDelta * deltaX <= 0f ||
            minOf(abs(firstDelta), abs(secondDelta)) < navigationThreshold / 2f ||
            abs(calculateDistance(event) - initialDistance) > maxOf(20f, abs(deltaX) / 2f)) return
        if (deltaX > 0) onTwoFingerSwipeRight() else onTwoFingerSwipeLeft()
    }

    private fun handleThreeFingerMove(event: MotionEvent) {
        if (initialPointerCount != 3 || event.pointerCount < 3) return

        val currentX = calculateAverageX(event)
        val currentY = calculateAverageY(event)
        val deltaX = currentX - gestureStartX
        val deltaY = currentY - gestureStartY

        if (!isGesturing && (abs(deltaX) > gestureThreshold || abs(deltaY) > gestureThreshold)) {
            isGesturing = true

            // Determine if gesture is more horizontal or vertical
            if (abs(deltaX) > abs(deltaY)) {
                // Horizontal gesture - switch between desktops
                if (deltaX > 0) {
                    // Swipe right - Next desktop
                    onThreeFingerSwipeRight()
                } else {
                    // Swipe left - Previous desktop
                    onThreeFingerSwipeLeft()
                }
            } else {
                // Vertical gesture - Mission Control / Show Desktop
                if (deltaY > 0) {
                    // Swipe down - Show all windows (Mission Control)
                    onThreeFingerSwipeDown()
                } else {
                    // Swipe up - Show desktop
                    onThreeFingerSwipeUp()
                }
            }
        }
    }

    private fun handleFourFingerMove(event: MotionEvent) {
        if (initialPointerCount != 4 || event.pointerCount < 4) return

        val currentX = calculateAverageX(event)
        val deltaX = currentX - gestureStartX

        if (!isGesturing && abs(deltaX) > gestureThreshold) {
            isGesturing = true
            if (deltaX > 0) {
                // Swipe right - Forward
                onFourFingerSwipeRight()
            } else {
                // Swipe left - Back
                onFourFingerSwipeLeft()
            }
        }
    }

    private fun handleActionUp(event: MotionEvent) {
        val touchDuration = System.currentTimeMillis() - touchStartTime
        val isQuickTap = touchDuration < tapTimeThreshold

        when (event.actionMasked) {
            MotionEvent.ACTION_UP -> {
                // Last finger lifted

                // If we were dragging, end the drag first
                if (isDragging) {
                    onDragEnd()
                    isDragging = false
                }

                // Then handle clicks if applicable
                if (initialPointerCount == 1 && !isMoving && isQuickTap) {
                    // Single tap - left click
                    onLeftClick()
                } else if (initialPointerCount == 2 && !twoFingerMoved && !isScrolling && isQuickTap) {
                    // Two-finger tap - right click
                    onRightClick()
                } else if (initialPointerCount == 3 && !isGesturing && isQuickTap) {
                    // Three-finger tap - middle click (optional)
                    onMiddleClick()
                }
                reset()
            }
            MotionEvent.ACTION_POINTER_UP -> {
                finishTwoFingerGesture(event)
                // One finger lifted, but others remain
                if (event.pointerCount == 2) {
                    val remainingIndex = if (event.actionIndex == 0) 1 else 0
                    lastX = event.getX(remainingIndex)
                    lastY = event.getY(remainingIndex)
                }
            }
        }
    }

    private fun calculateAverageX(event: MotionEvent): Float {
        var sum = 0f
        for (i in 0 until event.pointerCount) {
            sum += event.getX(i)
        }
        return sum / event.pointerCount
    }

    private fun calculateAverageY(event: MotionEvent): Float {
        var sum = 0f
        for (i in 0 until event.pointerCount) {
            sum += event.getY(i)
        }
        return sum / event.pointerCount
    }

    private fun calculateDistance(event: MotionEvent): Float {
        if (event.pointerCount < 2) return 0f
        val dx = event.getX(0) - event.getX(1)
        val dy = event.getY(0) - event.getY(1)
        return sqrt(dx * dx + dy * dy)
    }

    fun reset() {
        // Cancel any pending drag timer
        handler.removeCallbacks(dragTimer)
        if (isDragging) onDragEnd()

        isMoving = false
        isScrolling = false
        isGesturing = false
        isDragging = false
        initialPointerCount = 0
        pendingMoveX = 0f
        pendingMoveY = 0f
        twoFingerGesture = TwoFingerGesture.PENDING
        twoFingerMoved = false
        twoFingerEnded = false
    }

    fun setMovementSensitivity(sensitivity: Float) {
        movementSensitivity = sensitivity.coerceIn(0.5f, 5.0f)
    }

    fun setScrollSensitivity(sensitivity: Float) {
        scrollSensitivity = sensitivity.coerceIn(0.5f, 3.0f)
    }

    fun triggerMissionControl() {
        onThreeFingerSwipeUp()
    }

    fun triggerShowDesktop() {
        onThreeFingerSwipeDown()
    }
}
