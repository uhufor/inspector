package com.uhufor.inspector.engine

import android.graphics.RectF
import android.util.Size
import android.util.SizeF
import kotlin.math.roundToInt

internal data class AccessibilityInfo(
    val role: String?,
    val description: String?,
    val enabled: Boolean,
    val target: TouchTarget?,
)

internal enum class TargetUncertainty { DELEGATE, OVERLAP, CLIPPED, UNKNOWN }

internal data class TouchTarget(
    // Window coordinates, like SelectionState.bounds. Never used for element selection.
    val bounds: RectF?,
    val minimumDp: SizeF? = null,
    val parentDelegateSize: Size? = null,
    val uncertainty: TargetUncertainty? = null,
) {
    fun meetsRecommendation(density: Float): Boolean? {
        if (bounds == null || uncertainty != null) return null
        val minimumPx = (RECOMMENDED_DP * density).roundToInt()
        return bounds.width().roundToInt() >= minimumPx && bounds.height().roundToInt() >= minimumPx
    }

    companion object {
        const val RECOMMENDED_DP = 48
    }
}
