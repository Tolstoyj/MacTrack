package com.dps.droidpadmacos.touchpad

import kotlin.math.abs

/** Keeps fractional wheel travel between motion events and classifies a two-finger contact once. */
internal class TwoFingerMotion(private val scroll: (Int) -> Unit, private val zoom: (Float) -> Unit) {
    var tapEligible = true
        private set
    private var startX = 0f
    private var startY = 0f
    private var wheelOrigin = 0f
    private var lastSpan = 0f
    private var pinching = false
    private var scrolling = false

    fun start(x: Float, y: Float, span: Float) {
        startX = x
        startY = y
        wheelOrigin = y
        lastSpan = span
        tapEligible = true
        pinching = false
        scrolling = false
    }

    fun move(x: Float, y: Float, span: Float, sensitivity: Float) {
        if (abs(x - startX) > 15f || abs(y - startY) > 15f) tapEligible = false
        if (lastSpan <= 0f) lastSpan = span
        if (!scrolling && lastSpan > 0f && abs(span - lastSpan) >= 20f) {
            pinching = true
            tapEligible = false
            zoom(span / lastSpan)
            lastSpan = span
        }
        if (pinching) return

        val pixelsPerTick = 10f / sensitivity
        val ticks = ((y - wheelOrigin) / pixelsPerTick).toInt()
        if (ticks != 0) {
            scrolling = true
            tapEligible = false
            wheelOrigin += ticks * pixelsPerTick
            scroll(-ticks)
        }
    }
}
