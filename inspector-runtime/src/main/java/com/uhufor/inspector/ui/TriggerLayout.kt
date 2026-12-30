package com.uhufor.inspector.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.doOnLayout
import androidx.core.view.setPadding
import com.uhufor.inspector.R
import com.uhufor.inspector.databinding.LayoutTriggerBinding
import com.uhufor.inspector.util.FloatingViewDragHelper
import com.uhufor.inspector.util.dp

internal class TriggerLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
    defStyleRes: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr, defStyleRes) {
    private val binding: LayoutTriggerBinding =
        LayoutTriggerBinding.inflate(LayoutInflater.from(context), this)

    private var dragHelper: FloatingViewDragHelper? = null
    private var backKeyListener: OverlayCanvas.BackKeyListener? = null

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        binding.root.setBackgroundResource(R.drawable.bg_trigger_rounded)
        binding.root.elevation = LAYOUT_ELEVATION.dp()
        binding.root.setPadding(LAYOUT_PADDING.dp().toInt())
        isFocusable = true
        isFocusableInTouchMode = true
    }

    fun setFloatingViewDragHelper(helper: FloatingViewDragHelper) {
        dragHelper = helper
    }

    fun setBackKeyListener(listener: OverlayCanvas.BackKeyListener?) {
        backKeyListener = listener
    }

    fun setButtonEnableState(buttonType: ButtonType, enable: Boolean) {
        when (buttonType) {
            ButtonType.INSPECTION -> binding.toggleInspection.isSelected = enable
            ButtonType.DP -> updateUnitToggle(useDp = enable)
            ButtonType.SEE_PROPERTY_DETAILS -> binding.toggleSeePropertyDetails.isSelected = enable
        }
    }

    private fun updateUnitToggle(useDp: Boolean) = with(binding) {
        val target = if (useDp) unitDp else unitPx
        if (target.isSelected) return

        toggleDensity.contentDescription = target.text
        unitDp.setUnitSelected(useDp)
        unitPx.setUnitSelected(!useDp)

        val animate = toggleDensity.isLaidOut
        toggleDensity.doOnLayout {
            val offset = (target.top - unitIndicator.top).toFloat()
            if (animate) {
                unitIndicator.animate().translationY(offset).setDuration(170L).start()
            } else {
                unitIndicator.translationY = offset
            }
        }
    }

    private fun TextView.setUnitSelected(selected: Boolean) {
        isSelected = selected
        setTypeface(Typeface.MONOSPACE, if (selected) Typeface.BOLD else Typeface.NORMAL)
    }

    fun setOnButtonClickListener(listener: (ButtonType) -> Unit) {
        binding.toggleInspection.setOnClickListener {
            if (dragHelper?.isDragging == false) {
                listener(ButtonType.INSPECTION)
            }
        }
        binding.toggleDensity.setOnClickListener {
            if (dragHelper?.isDragging == false) {
                listener(ButtonType.DP)
            }
        }
        binding.toggleSeePropertyDetails.setOnClickListener {
            if (dragHelper?.isDragging == false) {
                listener(ButtonType.SEE_PROPERTY_DETAILS)
            }
        }
    }

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        return when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                dragHelper?.onDown(event)
                false
            }

            MotionEvent.ACTION_MOVE -> {
                dragHelper?.onMove(event) == true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragHelper?.onUp(event) == true
            }

            else -> false
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        return when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                dragHelper?.onDown(event)
                true
            }

            MotionEvent.ACTION_MOVE -> {
                dragHelper?.onMove(event)
                true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val dragged = dragHelper?.onUp(event) == true
                if (!dragged && event.action == MotionEvent.ACTION_UP) {
                    performClick()
                }
                true
            }

            else -> super.onTouchEvent(event)
        }
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            backKeyListener?.onBackPressed()
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    internal enum class ButtonType {
        INSPECTION,
        DP,
        SEE_PROPERTY_DETAILS,
    }

    companion object {
        private const val LAYOUT_ELEVATION = 8
        private const val LAYOUT_PADDING = 4
    }
}
