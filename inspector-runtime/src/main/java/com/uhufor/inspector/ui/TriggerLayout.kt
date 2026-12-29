package com.uhufor.inspector.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.util.AttributeSet
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.widget.LinearLayout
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
        binding.root.setPadding(LAYOUT_PADDING)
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
            ButtonType.INSPECTION -> {
                binding.toggleInspection.setBackgroundColor(
                    if (enable) INSPECTION_ENABLE_COLOR else Color.TRANSPARENT
                )
            }

            ButtonType.DP -> {
                binding.toggleDensity.text = if (enable) DENSITY_DP_TEXT else DENSITY_PX_TEXT
                binding.toggleDensity.setTextColor(
                    if (enable) Color.RED else Color.BLACK
                )
            }

            ButtonType.SEE_PROPERTY_DETAILS -> {
                binding.toggleSeePropertyDetails.setTextColor(
                    if (enable) Color.RED else Color.BLACK
                )
            }
        }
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
        private const val LAYOUT_PADDING = 12
        private const val INSPECTION_ENABLE_COLOR = 0x44FF0000
        private const val DENSITY_DP_TEXT = "DP"
        private const val DENSITY_PX_TEXT = "PX"
    }
}
