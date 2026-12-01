package com.dps.droidpadmacos.ui

import android.content.Context
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.widget.LinearLayout
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.dps.droidpadmacos.R
import com.dps.droidpadmacos.bluetooth.HidConstants

internal const val TRACKPAD_INPUT_TAG = "DroidPad physical input"
private const val buttonHeight = 52
private const val gutter = 5
private data class Contact(val x: Float, val y: Float, val pressure: Float)

/**
 * Native motion-event splitting gives the gesture detector only pad contacts. A separate thumb
 * can hold either mechanical button without becoming a scroll finger or a tap on the pad.
 */
@Composable
fun PhysicalTrackpad(
    modifier: Modifier, surfaceStyle: Int, touchEffect: Int, hint: String?,
    onPadEvent: (MotionEvent) -> Unit, onButton: (Byte, Boolean) -> Unit,
    onGestureButtonsSuppressed: (Boolean) -> Unit, onGestureCancel: () -> Unit,
    onAccessibleClick: (Byte) -> Unit, haptics: Boolean
) {
    var left by remember { mutableStateOf(false) }
    var right by remember { mutableStateOf(false) }
    var contacts by remember { mutableStateOf(emptyList<Contact>()) }
    val padEvent by rememberUpdatedState(onPadEvent)
    val button by rememberUpdatedState(onButton)
    val suppress by rememberUpdatedState(onGestureButtonsSuppressed)
    val cancelGesture by rememberUpdatedState(onGestureCancel)
    val accessibleClick by rememberUpdatedState(onAccessibleClick)
    val currentFx by rememberUpdatedState(touchEffect)
    val vibrate by rememberUpdatedState(haptics)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(modifier.background(Color(0xFF090D10))) {
            Column(Modifier.fillMaxSize().clearAndSetSemantics {}) {
                Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                    Image(painterResource(R.drawable.trackpad_graphite_surface), null,
                        modifier = Modifier.matchParentSize(), contentScale = ContentScale.FillBounds)
                    if (surfaceStyle != 0 || contacts.isNotEmpty()) {
                        Canvas(Modifier.fillMaxSize().padding(5.dp)) {
                            if (surfaceStyle == 1) drawRect(Color.Black.copy(alpha=.25f))
                            if (surfaceStyle == 2) {
                                val step = 23.dp.toPx()
                                var y = step/2
                                while (y < size.height) {
                                    var x = step/2
                                    while (x < size.width) {
                                        drawCircle(Color.White.copy(alpha=.14f), .8.dp.toPx(), Offset(x,y))
                                        x += step
                                    }
                                    y += step
                                }
                            }
                            val inset = 5.dp.toPx()
                            contacts.forEach { point ->
                                val centre = Offset(point.x - inset, point.y - inset)
                                val radius = (14.dp.toPx() + 16.dp.toPx() * point.pressure.coerceIn(0f,1f))
                                if (touchEffect == 2) {
                                    drawCircle(Color(0xFFB1EDDC).copy(alpha=.42f), radius*.6f, centre, style=Stroke(1.2.dp.toPx()))
                                } else {
                                    drawCircle(Brush.radialGradient(listOf(Color(0x665AE0BB), Color.Transparent),
                                        center=centre, radius=radius), radius, centre)
                                }
                            }
                        }
                    }
                    if (hint != null) Text(hint, color = Color(0xFFD1DEDC),
                        style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(gutter.dp))
                Row(Modifier.fillMaxWidth().height(buttonHeight.dp), horizontalArrangement = Arrangement.spacedBy(gutter.dp)) {
                    ClickKey("Left click", left, false, Modifier.weight(1f))
                    ClickKey("Right click", right, true, Modifier.weight(1f))
                }
            }

            AndroidView(modifier = Modifier.matchParentSize(), factory = { context ->
                val density = context.resources.displayMetrics.density
                fun px(dp: Int) = (dp*density + .5f).toInt()
                val deck = LinearLayout(context).apply {
                    tag = TRACKPAD_INPUT_TAG
                    orientation = LinearLayout.VERTICAL
                    layoutDirection = View.LAYOUT_DIRECTION_LTR
                    isMotionEventSplittingEnabled = true
                }
                val pad = object : View(context) {
                    override fun onTouchEvent(event: MotionEvent): Boolean {
                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN -> suppress(left || right)
                            MotionEvent.ACTION_CANCEL -> cancelGesture()
                        }
                        contacts = if (currentFx == 0 || event.actionMasked == MotionEvent.ACTION_CANCEL ||
                            event.actionMasked == MotionEvent.ACTION_UP) emptyList() else
                            (0 until event.pointerCount)
                                .filter { event.actionMasked != MotionEvent.ACTION_POINTER_UP || it != event.actionIndex }
                                .map { Contact(event.getX(it), event.getY(it), event.getPressure(it)) }
                        padEvent(event)
                        return true
                    }
                    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
                        super.onWindowFocusChanged(hasWindowFocus)
                        if (!hasWindowFocus) {
                            contacts = emptyList()
                            cancelGesture()
                        }
                    }
                }.apply {
                    contentDescription = "Trackpad"
                    isFocusable = true
                    setOnClickListener { accessibleClick(HidConstants.BUTTON_LEFT) }
                    setOnLongClickListener { accessibleClick(HidConstants.BUTTON_RIGHT); true }
                }
                deck.addView(pad, LinearLayout.LayoutParams(-1, 0, 1f))
                deck.addView(View(context), LinearLayout.LayoutParams(-1, px(gutter)))

                val rail = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    isMotionEventSplittingEnabled = true
                }
                fun clickButton(mask: Byte, label: String): View {
                    return PhysicalClickView(context, label, change = { down ->
                        if (mask == HidConstants.BUTTON_LEFT) left = down else right = down
                        button(mask, down)
                        if (down) {
                            suppress(true)
                            if (vibrate) rail.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                        }
                    }, click = { accessibleClick(mask) })
                }
                rail.addView(clickButton(HidConstants.BUTTON_LEFT, "Left click"), LinearLayout.LayoutParams(0, -1, 1f))
                rail.addView(View(context), LinearLayout.LayoutParams(px(gutter), -1))
                rail.addView(clickButton(HidConstants.BUTTON_RIGHT, "Right click"), LinearLayout.LayoutParams(0, -1, 1f))
                deck.addView(rail, LinearLayout.LayoutParams(-1, px(buttonHeight)))
                deck
            })
        }
    }
}

private class PhysicalClickView(context: Context, label: String, val change: (Boolean) -> Unit, click: () -> Unit) : View(context) {
    private var held = false
    init {
        contentDescription = label
        isFocusable = true
        isClickable = true
        setOnClickListener { click() }
    }

    private fun setHeld(value: Boolean) {
        if (held == value) return
        held = value
        isPressed = value
        change(value)
    }

    override fun getAccessibilityClassName(): CharSequence = android.widget.Button::class.java.name

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> setHeld(true)
            MotionEvent.ACTION_UP -> {
                if (held) sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_CLICKED)
                setHeld(false)
            }
            MotionEvent.ACTION_CANCEL -> setHeld(false)
        }
        return true
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (!hasWindowFocus) setHeld(false)
    }
    override fun onDetachedFromWindow() {
        setHeld(false)
        super.onDetachedFromWindow()
    }
}

@Composable
private fun ClickKey(label: String, down: Boolean, right: Boolean, modifier: Modifier) {
    val travel by animateDpAsState(if (down) 3.dp else 0.dp, tween(75), label = "key travel")
    val shape = RoundedCornerShape(10.dp)
    Box(modifier.fillMaxHeight().background(Color(0xFF070B0E), shape)
        .border(1.dp, Color(0xFF485257), shape).padding(2.dp)) {
        Row(Modifier.fillMaxSize().padding(top = travel, bottom = 3.dp-travel)
            .shadow(if (down) 0.dp else 2.dp, shape)
            .background(Brush.verticalGradient(if (down)
                listOf(Color(0xFF18282A), Color(0xFF2B3F40))
                else listOf(Color(0xFF495257), Color(0xFF343D42), Color(0xFF2B3339))), shape)
            .border(1.dp, if (down) Color(0xFF69AE9D) else Color(0xFF626B71), shape),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Canvas(Modifier.size(18.dp)) {
                val w = size.width
                val h = size.height
                val ink = if (down) Color(0xFF8CEBC8) else Color(0xFFDAE3E2)
                val wall = Stroke(width=1.2.dp.toPx())
                drawRoundRect(ink, Offset(.16f*w,.05f*h), Size(.68f*w,.9f*h), CornerRadius(.27f*w), style=wall)
                drawLine(ink, Offset(.18f*w,.48f*h), Offset(.82f*w,.48f*h), wall.width)
                drawLine(ink, Offset(.5f*w,.08f*h), Offset(.5f*w,.48f*h), wall.width)
                drawRoundRect(ink, Offset((if (right) .55f else .23f)*w, .15f*h), Size(.21f*w,.25f*h), CornerRadius(.035f*w))
            }
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium,
                color = if (down) Color(0xFFB3F2DA) else Color(0xFFEDF2F3))
        }
    }
}
