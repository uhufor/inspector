package com.uhufor.inspector.util

import android.graphics.Rect

internal interface FloatingViewDragHelperDelegate {
    fun getPosition(): Pair<Int, Int>
    fun getDragBounds(): Rect
    fun onDragStart()
    fun onDragEnd(cancelled: Boolean)
    fun onChangePosition(x: Int, y: Int)
}
