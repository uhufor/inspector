package com.uhufor.inspector

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import androidx.appcompat.widget.AppCompatTextView
import androidx.annotation.MainThread
import androidx.core.content.getSystemService
import androidx.core.view.isVisible
import com.uhufor.inspector.ui.OverlayCanvas
import com.uhufor.inspector.ui.TriggerLayout
import com.uhufor.inspector.util.AnchorView
import com.uhufor.inspector.util.FloatingViewDragHelper
import com.uhufor.inspector.util.FloatingViewDragHelperDelegate
import com.uhufor.inspector.util.dp
import com.uhufor.inspector.util.getScreenSize

internal class FloatingTrigger(
    context: Context,
    private val inspector: Inspector,
    private val positionRectChangeListener: AnchorView.OnPositionRectChangeListener,
) {
    private val appContext: Context = context.applicationContext
    private val windowManager: WindowManager = requireNotNull(appContext.getSystemService())

    private var triggerLayout: TriggerLayout? = null
    private var triggerLayoutParams: WindowManager.LayoutParams? = null
    private var snapAnimator: ValueAnimator? = null
    private var dismissTarget: DismissTarget? = null
    private var backKeyListener: OverlayCanvas.BackKeyListener? = null

    private val onLayoutChangeListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
        clampToBounds()
    }

    private var isInstalled = false

    fun setBackKeyListener(listener: OverlayCanvas.BackKeyListener?) {
        backKeyListener = listener
        triggerLayout?.setBackKeyListener(listener)
    }

    @MainThread
    fun install() {
        if (isInstalled) return

        val triggerLayout = createTriggerLayout(appContext)
        val triggerLayoutParams = createLayoutParams()
        updateTriggerLayoutEnableState(triggerLayout)
        setupButtonClickListener(triggerLayout)

        triggerLayout.setFloatingViewDragHelper(buildDragHelper(triggerLayout, triggerLayoutParams))

        runCatching {
            this@FloatingTrigger.windowManager.addView(triggerLayout, triggerLayoutParams)
            positionAndShow(triggerLayout, this@FloatingTrigger.windowManager, triggerLayoutParams)
            isInstalled = true
        }.onFailure {
            isInstalled = false
        }
    }

    private fun updateTriggerLayoutEnableState(triggerLayout: TriggerLayout) {
        triggerLayout.setButtonEnableState(
            TriggerLayout.ButtonType.INSPECTION,
            inspector.isInspectionEnabled
        )
        triggerLayout.setButtonEnableState(
            TriggerLayout.ButtonType.DP,
            inspector.getUnitMode() == UnitMode.DP
        )
        triggerLayout.setButtonEnableState(
            TriggerLayout.ButtonType.SEE_PROPERTY_DETAILS,
            inspector.isDetailsViewEnabled
        )
    }

    private fun buildAnchorRect(): Rect? {
        val layoutParams = triggerLayoutParams ?: return null
        val view = triggerLayout ?: return null
        val width = view.width
        val height = view.height
        if (width == 0 || height == 0) return null

        return Rect(layoutParams.x, layoutParams.y, layoutParams.x + width, layoutParams.y + height)
    }

    private fun notifyAnchorChanged() {
        val anchorRect = buildAnchorRect() ?: return
        positionRectChangeListener.onPositionRectChange(anchorRect)
    }

    @MainThread
    fun requestUpdateAnchor() {
        notifyAnchorChanged()
    }

    @MainThread
    fun uninstall() {
        if (!isInstalled) return

        stopDragEffects()
        triggerLayout?.removeOnLayoutChangeListener(onLayoutChangeListener)
        runCatching {
            windowManager.removeView(triggerLayout)
        }
        triggerLayout = null
        triggerLayoutParams = null
        isInstalled = false
    }

    @MainThread
    fun bringToFront() {
        if (!isInstalled || triggerLayout == null || triggerLayoutParams == null) return

        stopDragEffects()
        runCatching {
            windowManager.removeView(triggerLayout)
            windowManager.addView(triggerLayout, triggerLayoutParams)
        }
    }

    @MainThread
    fun refreshEnableState() {
        triggerLayout?.let(::updateTriggerLayoutEnableState)
    }

    private fun dragBounds(view: TriggerLayout): Rect {
        val screen = windowManager.getScreenSize()
        val margin = HORIZONTAL_MARGIN.dp().toInt()
        val maxX = (screen.width - view.width - margin).coerceAtLeast(margin)
        val maxY = (screen.height - view.height).coerceAtLeast(0)
        return Rect(margin, 0, maxX, maxY)
    }

    private fun clampToBounds() {
        val layoutParams = triggerLayoutParams ?: return
        val view = triggerLayout ?: return
        if (view.width == 0 || view.height == 0) return

        val bounds = dragBounds(view)
        val newX = layoutParams.x.coerceIn(bounds.left, bounds.right)
        val newY = layoutParams.y.coerceIn(bounds.top, bounds.bottom)

        if (newX != layoutParams.x || newY != layoutParams.y) {
            runCatching { applyAndUpdatePosition(windowManager, newX, newY) }
        }
    }

    private fun createTriggerLayout(context: Context): TriggerLayout {
        return TriggerLayout(context).also {
            this.triggerLayout = it
            it.setBackKeyListener(backKeyListener)
            it.isVisible = false
        }
    }

    private fun createLayoutParams(): WindowManager.LayoutParams {
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WINDOW_TYPE,
            WINDOW_FLAGS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = LAYOUT_GRAVITY
            x = 0
            y = 0
        }.also { this.triggerLayoutParams = it }
    }

    private fun setupButtonClickListener(layout: TriggerLayout) {
        layout.setOnButtonClickListener { buttonType ->
            when (buttonType) {
                TriggerLayout.ButtonType.INSPECTION -> inspector.toggleInspection()
                TriggerLayout.ButtonType.DP -> inspector.setUnitMode(
                    if (inspector.getUnitMode() == UnitMode.DP) UnitMode.PX else UnitMode.DP
                )

                TriggerLayout.ButtonType.SEE_PROPERTY_DETAILS -> inspector.enableDetailsView(
                    !inspector.isDetailsViewEnabled
                )
            }
            updateTriggerLayoutEnableState(layout)
        }
    }

    private fun buildDragHelper(
        layout: TriggerLayout,
        layoutParams: WindowManager.LayoutParams,
    ): FloatingViewDragHelper {
        return FloatingViewDragHelper(
            delegate = object : FloatingViewDragHelperDelegate {
                override fun getPosition() = layoutParams.x to layoutParams.y

                override fun getDragBounds() = dragBounds(layout)

                override fun onDragStart() {
                    snapAnimator?.cancel()
                    showDismissTarget()
                }

                override fun onDragEnd(cancelled: Boolean) {
                    val dismiss = !cancelled && dismissTarget?.isSelected == true
                    hideDismissTarget()
                    if (dismiss) {
                        inspector.disableInspection()
                        inspector.hideFloatingTrigger()
                    } else {
                        snapToEdge()
                    }
                }

                override fun onChangePosition(x: Int, y: Int) {
                    applyAndUpdatePosition(windowManager, x, y)
                    dismissTarget?.updateOverlap(x, y, layout)
                }
            }
        )
    }

    private fun snapToEdge() {
        val view = triggerLayout ?: return
        val params = triggerLayoutParams ?: return
        val bounds = dragBounds(view)
        val position = StickyPosition(onLeft = params.x <= bounds.centerX(), y = params.y)
        lastPosition = position
        val endX = position.edgeX(bounds)
        if (params.x == endX) return

        snapAnimator = ValueAnimator.ofInt(params.x, endX).apply {
            duration = 200L
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                applyAndUpdatePosition(windowManager, it.animatedValue as Int, params.y)
            }
            start()
        }
    }

    private fun showDismissTarget() {
        val screen = windowManager.getScreenSize()
        val size = 60.dp().toInt()
        val params = WindowManager.LayoutParams(
            size, size, WINDOW_TYPE,
            WINDOW_FLAGS or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = LAYOUT_GRAVITY
            x = (screen.width - size) / 2
            y = (screen.height - size - 24.dp().toInt()).coerceAtLeast(0)
        }
        val bounds = Rect(params.x, params.y, params.x + size, params.y + size)
        val target = DismissTarget(appContext, bounds)
        runCatching { windowManager.addView(target, params) }
            .onSuccess { dismissTarget = target }
    }

    private fun hideDismissTarget() {
        dismissTarget?.let { runCatching { windowManager.removeView(it) } }
        dismissTarget = null
    }

    private fun stopDragEffects() {
        snapAnimator?.cancel()
        snapAnimator = null
        hideDismissTarget()
    }

    private fun positionAndShow(
        layout: TriggerLayout,
        windowManager: WindowManager,
        layoutParams: WindowManager.LayoutParams,
    ) {
        layout.post {
            val bounds = dragBounds(layout)
            val position = lastPosition
            layoutParams.x = position?.edgeX(bounds) ?: (layout.width / 2)
            layoutParams.y = position?.y?.coerceIn(bounds.top, bounds.bottom) ?: bounds.centerY()
            updateViewLayoutSafely(windowManager, layout, layoutParams)

            layout.isVisible = true
            layout.addOnLayoutChangeListener(onLayoutChangeListener)

            notifyAnchorChanged()
        }
    }

    private fun applyAndUpdatePosition(windowManager: WindowManager, x: Int, y: Int) {
        val layoutParams = triggerLayoutParams ?: return
        val view = triggerLayout ?: return
        layoutParams.x = x
        layoutParams.y = y
        updateViewLayoutSafely(windowManager, view, layoutParams)
        notifyAnchorChanged()
    }

    private data class StickyPosition(val onLeft: Boolean, val y: Int) {
        fun edgeX(bounds: Rect): Int = if (onLeft) bounds.left else bounds.right
    }

    private fun updateViewLayoutSafely(
        windowManager: WindowManager,
        view: View,
        layoutParams: WindowManager.LayoutParams,
    ) {
        runCatching { windowManager.updateViewLayout(view, layoutParams) }
    }

    private class DismissTarget(context: Context, private val bounds: Rect) : AppCompatTextView(context) {
        private val circle = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.DKGRAY)
        }

        init {
            text = "×"
            gravity = Gravity.CENTER
            includeFontPadding = false
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, 36f)
            setTextColor(Color.WHITE)
            background = circle
        }

        fun updateOverlap(x: Int, y: Int, layout: TriggerLayout) {
            val overlaps = bounds.intersects(x, y, x + layout.width, y + layout.height)
            if (isSelected == overlaps) return
            isSelected = overlaps
            circle.setColor(if (overlaps) Color.RED else Color.DKGRAY)
        }
    }

    companion object {
        private var lastPosition: StickyPosition? = null

        private const val HORIZONTAL_MARGIN = 10
        private const val WINDOW_TYPE = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        private const val WINDOW_FLAGS = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        private const val LAYOUT_GRAVITY = Gravity.TOP or Gravity.START
    }
}
