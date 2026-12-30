package com.uhufor.inspector.util

import android.graphics.Rect
import android.view.MotionEvent
import kotlin.math.abs

internal class FloatingViewDragHelper(
    private val delegate: FloatingViewDragHelperDelegate,
    dragTolerance: Int = DEFAULT_DRAG_TOLERANCE,
) {
    private val dragToleranceDp: Int = dragTolerance.dp().toInt()
    private var bounds = Rect()
    private var initialX: Int = 0
    private var initialY: Int = 0
    private var initialTouchX: Float = 0f
    private var initialTouchY: Float = 0f

    var isDragging: Boolean = false
        private set

    fun onDown(event: MotionEvent) {
        bounds = delegate.getDragBounds()
        val (x, y) = delegate.getPosition()
        initialX = x.coerceIn(bounds.left, bounds.right)
        initialY = y.coerceIn(bounds.top, bounds.bottom)
        initialTouchX = event.rawX
        initialTouchY = event.rawY
        isDragging = false
    }

    fun onMove(event: MotionEvent): Boolean {
        val dX = event.rawX - initialTouchX
        val dY = event.rawY - initialTouchY

        if (!isDragging && (abs(dX) > dragToleranceDp || abs(dY) > dragToleranceDp)) {
            isDragging = true
            delegate.onDragStart()
        }

        if (isDragging) {
            val x = (initialX + dX.toInt()).coerceIn(bounds.left, bounds.right)
            val y = (initialY + dY.toInt()).coerceIn(bounds.top, bounds.bottom)
            delegate.onChangePosition(x, y)
        }
        return isDragging
    }

    fun onUp(event: MotionEvent): Boolean {
        if (!isDragging) return false

        val cancelled = event.actionMasked == MotionEvent.ACTION_CANCEL
        if (!cancelled) onMove(event)
        isDragging = false
        delegate.onDragEnd(cancelled)
        return true
    }

    companion object {
        const val DEFAULT_DRAG_TOLERANCE: Int = 4
    }
}
