package org.aykq.quicksearch.ui.viewholder

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot

private const val DRAG_OUT_DP = 32f

@SuppressLint("ClickableViewAccessibility")
internal fun View.setLongPressDrag(onLongPress: (View) -> Unit, onDragOut: () -> Unit) {
    val slop = resources.displayMetrics.density * DRAG_OUT_DP
    var downX = 0f
    var downY = 0f
    var armed = false
    setOnTouchListener { _, event ->
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX
                downY = event.rawY
                armed = false
            }
            MotionEvent.ACTION_MOVE -> if (armed && hypot(event.rawX - downX, event.rawY - downY) > slop) {
                armed = false
                onDragOut()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> armed = false
        }
        false
    }
    setOnLongClickListener { view ->
        armed = true
        // Without this the list or the horizontal strip steals the drag and cancels the gesture.
        view.parent?.requestDisallowInterceptTouchEvent(true)
        onLongPress(view)
        true
    }
}
