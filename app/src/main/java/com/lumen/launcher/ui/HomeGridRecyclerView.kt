package com.lumen.launcher.ui

import android.annotation.SuppressLint
import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import androidx.recyclerview.widget.RecyclerView

class HomeGridRecyclerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RecyclerView(context, attrs, defStyleAttr) {

    var isReorderActive: Boolean = false
    var isSlotOccupied: (Int) -> Boolean = { true }

    private var passThroughTouch = false

    override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
        if (!isReorderActive && e.actionMasked == MotionEvent.ACTION_DOWN) {
            val child = findChildViewUnder(e.x, e.y)
            val pos = if (child != null) getChildAdapterPosition(child) else NO_POSITION
            passThroughTouch = pos == NO_POSITION || !isSlotOccupied(pos)
            if (passThroughTouch) return false
        }
        if (passThroughTouch) return false
        return super.onInterceptTouchEvent(e)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!isReorderActive && e.actionMasked == MotionEvent.ACTION_DOWN) {
            val child = findChildViewUnder(e.x, e.y)
            val pos = if (child != null) getChildAdapterPosition(child) else NO_POSITION
            passThroughTouch = pos == NO_POSITION || !isSlotOccupied(pos)
        }
        if (passThroughTouch) {
            if (e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL) {
                passThroughTouch = false
            }
            return false
        }
        return super.onTouchEvent(e)
    }
}
