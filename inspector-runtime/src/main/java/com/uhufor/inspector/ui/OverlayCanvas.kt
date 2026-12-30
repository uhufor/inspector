package com.uhufor.inspector.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.util.AttributeSet
import android.util.DisplayMetrics
import android.view.GestureDetector
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import androidx.core.graphics.toColorInt
import androidx.core.graphics.withTranslation
import com.uhufor.inspector.RelativeGuideStyle
import com.uhufor.inspector.config.Config
import com.uhufor.inspector.config.ConfigProvider
import com.uhufor.inspector.engine.Distance
import com.uhufor.inspector.engine.DistanceType
import com.uhufor.inspector.engine.Edge
import com.uhufor.inspector.engine.InspectorEngine
import com.uhufor.inspector.engine.MeasurementMode
import com.uhufor.inspector.engine.SelectionState
import com.uhufor.inspector.util.SwipeGestureDetector
import com.uhufor.inspector.util.UnitConverter
import com.uhufor.inspector.util.dp
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

private fun Paint.withColor(color: Int, block: (Paint) -> Unit) {
    val originalColor = this.color
    try {
        this.color = color
        block(this)
    } finally {
        this.color = originalColor
    }
}

private fun Paint.withBorderWidth(width: Float, block: (Paint) -> Unit) {
    val originalWidth = this.strokeWidth
    try {
        this.strokeWidth = width
        block(this)
    } finally {
        this.strokeWidth = originalWidth
    }
}

@SuppressLint("ClickableViewAccessibility")
internal class OverlayCanvas @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
    defStyleRes: Int = 0,
) : View(context, attrs, defStyleAttr, defStyleRes) {

    interface BackKeyListener {
        fun onBackPressed()
    }

    var backKeyListener: BackKeyListener? = null

    private var internalConfigProvider: ConfigProvider? = null
    private var internalEngine: InspectorEngine? = null

    private val displayMetrics = context.resources.displayMetrics

    private val cfg: Config
        get() = internalConfigProvider
            ?.getConfig()
            ?: throw IllegalStateException("ConfigProvider must be set before accessing config.")

    private val thinBorderWidth = 1.dp()
    private val thickBorderWidth = 2.dp()

    private val arrowPath = Path()
    private val paintArrow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
    }

    private val paintBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.CYAN
    }

    private val paintTouchTarget = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5.dp()
        color = "#70E5FF".toColorInt()
        pathEffect = DashPathEffect(floatArrayOf(4.dp(), 2.dp()), 0f)
    }

    private val paintBackground = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.CYAN
    }

    private val paintText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = TEXT_SIZE.dp()
        color = Color.RED
    }

    private val paintDistanceText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = DISTANCE_TEXT_SIZE.dp()
        color = Color.WHITE
    }

    private val paintDistanceLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = DASHED_LINE_WIDTH.dp()
        style = Paint.Style.STROKE
        color = Color.WHITE
        pathEffect = DashPathEffect(
            floatArrayOf(DASH_PATTERN_ON, DASH_PATTERN_OFF),
            DASH_PHASE
        )
    }

    private val paintPorterDuffClear = Paint().apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    }

    private val elementColorMap = mutableMapOf<Int, Int>()

    private val gestureDetector = GestureDetector(
        context,
        object : SwipeGestureDetector() {
            override fun onDown(e: MotionEvent): Boolean {
                return true
            }

            override fun onSingleTapUp(e: MotionEvent): Boolean {
                internalEngine?.handleTap(e.rawX, e.rawY)
                return true
            }

            override fun onLongPress(e: MotionEvent) {
                internalEngine?.handleLongPress(e.rawX, e.rawY)
            }

            override fun onSwipe(direction: GestureDirection) {
                internalEngine?.handleSwipe(direction)
            }
        }
    )

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        setBackgroundColor(Color.TRANSPARENT)
        setOnTouchListener { _, ev ->
            gestureDetector.onTouchEvent(ev)
        }
    }

    fun setConfigProvider(provider: ConfigProvider) {
        this.internalConfigProvider = provider
    }

    fun setEngine(engine: InspectorEngine) {
        this.internalEngine = engine
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            backKeyListener?.onBackPressed()
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (w > 0 && h > 0 && oldw != 0 && oldh != 0 && (w != oldw || h != oldh)) {
            internalEngine?.scanAllElements()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val offset = internalEngine?.offsetOnScreen
        canvas.withTranslation(offset?.x ?: 0f, offset?.y ?: 0f) {
            drawAllElements(canvas)

            when (internalEngine?.measurementMode) {
                MeasurementMode.Normal -> drawSelectedElement(canvas)
                MeasurementMode.Relative -> drawRelativeMeasurement(canvas)
                else -> Unit
            }
        }
    }

    private fun drawAllElements(canvas: Canvas) {
        internalEngine?.allElements?.forEach { element ->
            val borderColor = applyAlpha(getColorForElement(element), 0.5f)
            drawElementBorder(
                canvas = canvas,
                bounds = element.bounds,
                useThickBorder = false,
                borderColor = borderColor
            )
        }
    }

    private fun drawElementInfo(
        canvas: Canvas,
        selection: SelectionState,
        elementBaseColor: Int,
    ) {
        val complementaryColor = getComplementaryColor(elementBaseColor)
        val labelTextColor = getLabelTextColor(complementaryColor)
        drawElementBorder(
            canvas = canvas,
            bounds = selection.bounds,
            useThickBorder = true,
            borderColor = complementaryColor
        )
        drawElementSizeInfo(
            canvas = canvas,
            bounds = selection.bounds,
            textColor = labelTextColor,
            textBackgroundColor = complementaryColor
        )
    }

    private fun drawElementBorder(
        canvas: Canvas,
        bounds: RectF,
        useThickBorder: Boolean,
        borderColor: Int,
    ) {
        val borderWidth = if (useThickBorder) thickBorderWidth else thinBorderWidth
        paintBorder.withBorderWidth(borderWidth) { paintBorder ->
            paintBorder.withColor(borderColor) { paintColor ->
                canvas.drawRect(bounds, paintColor)
            }
        }
    }

    private fun drawElementSizeInfo(
        canvas: Canvas,
        bounds: RectF,
        textColor: Int,
        textBackgroundColor: Int,
    ) {
        val sizeText = getElementSizeText(bounds)
        val textWidth = paintText.measureText(sizeText)
        var textDrawX = bounds.left
        val textDrawYBaseline = bounds.top - DIMENSION_TEXT_OFFSET.dp()

        val fm = paintText.fontMetrics
        var bgLeft = textDrawX
        val bgTopInitial = textDrawYBaseline + fm.top
        var bgRight = textDrawX + textWidth
        var finalBgTop = bgTopInitial
        var finalTextDrawYBaseline = textDrawYBaseline

        if (bgLeft < 0f) {
            textDrawX = 0f
            bgLeft = 0f
            bgRight = textWidth
        } else if (bgLeft + textWidth > width) {
            textDrawX = width - textWidth
            bgLeft = textDrawX
            bgRight = width.toFloat()
        }

        if (bgTopInitial < 0f) {
            val vShift = -bgTopInitial
            finalBgTop = 0f
            finalTextDrawYBaseline += vShift
        }
        val finalBgBottom = finalTextDrawYBaseline + fm.bottom

        paintBackground.withColor(textBackgroundColor) { paint ->
            canvas.drawRect(bgLeft, finalBgTop, bgRight, finalBgBottom, paint)
        }
        paintText.withColor(textColor) { paint ->
            canvas.drawText(sizeText, textDrawX, finalTextDrawYBaseline, paint)
        }
    }

    private fun getElementSizeText(bounds: RectF): String {
        val widthText = UnitConverter.format(bounds.width(), displayMetrics, cfg.unitMode)
        val heightText =
            UnitConverter.format(bounds.height(), displayMetrics, cfg.unitMode)
        return "$widthText x $heightText"
    }

    private fun drawSelectedElement(canvas: Canvas) {
        val currentEngine = internalEngine ?: return
        val selection = currentEngine.selection ?: return

        selection.parentBounds?.let { parentBounds ->
            drawDarkBackground(canvas, selection.bounds, parentBounds)
        }

        val touch = selection.properties.accessibility?.target?.bounds
        if (touch != null && touch.contains(selection.bounds) && touch != selection.bounds) {
            canvas.drawRect(touch, paintTouchTarget)
        }

        val elementColor = getColorForElement(selection)
        drawElementInfo(canvas, selection, elementColor)

        selection.parentBounds?.let { parentBounds ->
            drawDistanceToBounds(canvas, selection.bounds, parentBounds)
        }
    }

    private fun drawDarkBackground(
        canvas: Canvas,
        childBounds: RectF,
        parentBounds: RectF,
    ) {
        val path = Path().apply {
            addRect(parentBounds, Path.Direction.CW)
            addRect(childBounds, Path.Direction.CCW)
        }
        paintBackground.withColor(BG_COLOR_DARK) { paintColor ->
            canvas.drawPath(path, paintColor)
        }
    }

    private fun drawDistanceToBounds(
        canvas: Canvas,
        childBounds: RectF,
        parentBounds: RectF,
    ) {
        val leftDistance = childBounds.left - parentBounds.left
        if (leftDistance > 0) {
            val distanceText = UnitConverter.format(leftDistance, displayMetrics, cfg.unitMode)
            drawDistanceLine(
                canvas = canvas,
                startX = parentBounds.left, startY = childBounds.top + childBounds.height() / 2,
                endX = childBounds.left, endY = childBounds.top + childBounds.height() / 2,
                distanceText = distanceText
            )
        }

        val rightDistance = parentBounds.right - childBounds.right
        if (rightDistance > 0) {
            val distanceText = UnitConverter.format(rightDistance, displayMetrics, cfg.unitMode)
            drawDistanceLine(
                canvas = canvas,
                startX = childBounds.right, startY = childBounds.top + childBounds.height() / 2,
                endX = parentBounds.right, endY = childBounds.top + childBounds.height() / 2,
                distanceText = distanceText
            )
        }

        val topDistance = childBounds.top - parentBounds.top
        if (topDistance > 0) {
            val distanceText = UnitConverter.format(topDistance, displayMetrics, cfg.unitMode)
            drawDistanceLine(
                canvas = canvas,
                startX = childBounds.left + childBounds.width() / 2, startY = parentBounds.top,
                endX = childBounds.left + childBounds.width() / 2, endY = childBounds.top,
                distanceText = distanceText
            )
        }

        val bottomDistance = parentBounds.bottom - childBounds.bottom
        if (bottomDistance > 0) {
            val distanceText = UnitConverter.format(bottomDistance, displayMetrics, cfg.unitMode)
            drawDistanceLine(
                canvas = canvas,
                startX = childBounds.left + childBounds.width() / 2, startY = childBounds.bottom,
                endX = childBounds.left + childBounds.width() / 2, endY = parentBounds.bottom,
                distanceText = distanceText
            )
        }
    }

    private fun drawDistanceLine(
        canvas: Canvas,
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        distanceText: String,
    ) {
        canvas.drawLine(startX, startY, endX, endY, paintDistanceLine)
        drawArrow(canvas, startX, startY, endX, endY, paintDistanceLine)
        drawArrow(canvas, endX, endY, startX, startY, paintDistanceLine)

        val textWidth = paintDistanceText.measureText(distanceText)
        val textX = (startX + endX) / 2 - textWidth / 2
        val textY = (startY + endY) / 2 + TEXT_VERTICAL_OFFSET

        val textBgRect = RectF(
            textX - TEXT_PADDING_HORIZONTAL.dp(),
            textY - TEXT_PADDING_TOP.dp(),
            textX + textWidth + TEXT_PADDING_HORIZONTAL.dp(),
            textY + TEXT_PADDING_BOTTOM.dp()
        )

        paintBackground.withColor(BG_COLOR_DEEP_DARK) { paintColor ->
            canvas.drawRect(textBgRect, paintColor)
        }
        canvas.drawText(distanceText, textX, textY, paintDistanceText)
    }

    private fun drawArrow(
        canvas: Canvas,
        fromX: Float,
        fromY: Float,
        toX: Float,
        toY: Float,
        paint: Paint,
    ) {
        val directionAngle = atan2((toY - fromY).toDouble(), (toX - fromX).toDouble())
        val arrowHeight = ARROW_SIZE.dp()
        val baseWidth = ARROW_BASE_RATIO * arrowHeight
        val dirX = cos(directionAngle).toFloat()
        val dirY = sin(directionAngle).toFloat()
        val perpendicularX = -dirY
        val perpendicularY = dirX
        val baseCenterX = fromX + dirX * arrowHeight
        val baseCenterY = fromY + dirY * arrowHeight
        val baseLeftX = baseCenterX + perpendicularX * (baseWidth / 2f)
        val baseLeftY = baseCenterY + perpendicularY * (baseWidth / 2f)
        val baseRightX = baseCenterX - perpendicularX * (baseWidth / 2f)
        val baseRightY = baseCenterY - perpendicularY * (baseWidth / 2f)

        arrowPath.reset()
        arrowPath.moveTo(fromX, fromY)
        arrowPath.lineTo(baseLeftX, baseLeftY)
        arrowPath.lineTo(baseRightX, baseRightY)
        arrowPath.close()

        paintArrow.color = paint.color
        canvas.drawPath(arrowPath, paintArrow)
    }

    private fun drawRelativeMeasurement(canvas: Canvas) {
        val currentEngine = internalEngine ?: return

        val primary = currentEngine.primarySelection ?: return
        val primaryElementColor = getColorForElement(primary)

        val secondary = currentEngine.secondarySelection
        if (secondary == null) {
            // have primary only
            paintBackground.withColor(BG_COLOR_RED) { paintColor ->
                canvas.drawRect(primary.bounds, paintColor)
            }
            drawElementInfo(canvas, primary, primaryElementColor)
        } else {
            // have primary and secondary both
            paintBackground.withColor(BG_COLOR_DARK) { paintColor ->
                canvas.drawRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), paintColor)
            }

            canvas.drawRect(primary.bounds, paintPorterDuffClear)
            canvas.drawRect(secondary.bounds, paintPorterDuffClear)

            paintBackground.withColor(BG_COLOR_RED) { paintColor ->
                canvas.drawRect(primary.bounds, paintColor)
            }
            drawElementInfo(canvas, primary, primaryElementColor)

            val secondaryElementColor = getColorForElement(secondary)
            paintBackground.withColor(BG_COLOR_BLUE) { paintColor ->
                canvas.drawRect(secondary.bounds, paintColor)
            }
            drawElementInfo(canvas, secondary, secondaryElementColor)

            drawRelativeDistances(canvas, displayMetrics)
        }
    }

    private fun drawRelativeDistances(canvas: Canvas, dm: DisplayMetrics) {
        val distances = internalEngine?.getRelativeDistances() ?: return
        if (distances.isEmpty()) return

        val primary = internalEngine?.primarySelection
        val secondary = internalEngine?.secondarySelection
        val style = cfg.relativeGuideStyle

        distances.forEach { distance ->
            val text = UnitConverter.format(distance.value, dm, cfg.unitMode)

            when (style) {
                RelativeGuideStyle.NONE -> {
                    drawDistanceLine(
                        canvas = canvas,
                        startX = distance.startX,
                        startY = distance.startY,
                        endX = distance.endX,
                        endY = distance.endY,
                        distanceText = text
                    )
                }

                RelativeGuideStyle.EDGE -> {
                    val gap = if (distance.type == DistanceType.VERTICAL) {
                        abs(distance.endY - distance.startY)
                    } else {
                        abs(distance.endX - distance.startX)
                    }
                    val thresholdPx = GUIDE_EDGE_MIN_GAP.dp()
                    val isNarrow = gap < thresholdPx

                    if (!isNarrow) {
                        if (primary != null && distance.primaryEdge != null) {
                            drawGuideEdge(
                                canvas = canvas,
                                rect = primary.bounds,
                                edge = distance.primaryEdge,
                                color = GUIDE_LINE_PRIMARY_COLOR,
                                distance = distance,
                            )
                        }
                        if (secondary != null && distance.secondaryEdge != null) {
                            drawGuideEdge(
                                canvas = canvas,
                                rect = secondary.bounds,
                                edge = distance.secondaryEdge,
                                color = GUIDE_LINE_SECONDARY_COLOR,
                                distance = distance,
                            )
                        }
                    }

                    drawDistanceLine(
                        canvas = canvas,
                        startX = distance.startX,
                        startY = distance.startY,
                        endX = distance.endX,
                        endY = distance.endY,
                        distanceText = text
                    )
                }

                RelativeGuideStyle.FULL -> {
                    if (primary != null &&
                        secondary != null &&
                        distance.primaryEdge != null &&
                        distance.secondaryEdge != null
                    ) {
                        drawGuideLines(
                            canvas = canvas,
                            primary = primary.bounds,
                            secondary = secondary.bounds,
                            primaryColor = GUIDE_LINE_PRIMARY_COLOR,
                            secondaryColor = GUIDE_LINE_SECONDARY_COLOR,
                            distance = distance,
                        )
                    }

                    drawDistanceLine(
                        canvas = canvas,
                        startX = distance.startX,
                        startY = distance.startY,
                        endX = distance.endX,
                        endY = distance.endY,
                        distanceText = text
                    )
                }
            }
        }
    }

    private fun drawGuideEdge(
        canvas: Canvas,
        rect: RectF,
        edge: Edge,
        color: Int,
        distance: Distance,
    ) {
        val edgeLength = GUIDE_EDGE_LEN.dp()

        paintBorder.withBorderWidth(GUIDE_LINE_WIDTH.dp()) { paint ->
            paint.withColor(color) { p ->
                when (edge) {
                    Edge.LEFT -> {
                        val edgeX = rect.left
                        val useStart = abs(distance.startX - edgeX) <= abs(distance.endX - edgeX)
                        val yAnchor = if (useStart) distance.startY else distance.endY
                        canvas.drawLine(edgeX, yAnchor - edgeLength, edgeX, yAnchor + edgeLength, p)
                    }

                    Edge.RIGHT -> {
                        val edgeX = rect.right
                        val useStart = abs(distance.startX - edgeX) <= abs(distance.endX - edgeX)
                        val yAnchor = if (useStart) distance.startY else distance.endY
                        canvas.drawLine(edgeX, yAnchor - edgeLength, edgeX, yAnchor + edgeLength, p)
                    }

                    Edge.TOP -> {
                        val edgeY = rect.top
                        val useStart = abs(distance.startY - edgeY) <= abs(distance.endY - edgeY)
                        val xAnchor = if (useStart) distance.startX else distance.endX
                        canvas.drawLine(xAnchor - edgeLength, edgeY, xAnchor + edgeLength, edgeY, p)
                    }

                    Edge.BOTTOM -> {
                        val edgeY = rect.bottom
                        val useStart = abs(distance.startY - edgeY) <= abs(distance.endY - edgeY)
                        val xAnchor = if (useStart) distance.startX else distance.endX
                        canvas.drawLine(xAnchor - edgeLength, edgeY, xAnchor + edgeLength, edgeY, p)
                    }
                }
            }
        }
    }

    @Suppress("SameParameterValue")
    private fun drawGuideLines(
        canvas: Canvas,
        primary: RectF,
        secondary: RectF,
        primaryColor: Int,
        secondaryColor: Int,
        distance: Distance,
    ) {
        fun nearestFacesRange(
            aStart: Float,
            aEnd: Float,
            bStart: Float,
            bEnd: Float,
            isPrimary: Boolean,
        ): Pair<Float, Float> {
            return if (isPrimary) {
                when {
                    bEnd <= aStart -> aStart to bEnd
                    bStart >= aEnd -> aEnd to bStart
                    else -> aStart to aEnd
                }
            } else {
                when {
                    aEnd <= bStart -> bStart to aEnd
                    aStart >= bEnd -> bEnd to aStart
                    else -> bStart to bEnd
                }
            }
        }

        fun computeRange(
            aStart: Float,
            aEnd: Float,
            bStart: Float,
            bEnd: Float,
            anyAxisOverlap: Boolean,
            isPrimary: Boolean,
            primaryWithinSecondary: Boolean,
            secondaryWithinPrimary: Boolean,
        ): Pair<Float, Float> {
            if (isPrimary && primaryWithinSecondary) return bStart to bEnd
            if (!isPrimary && secondaryWithinPrimary) return aStart to aEnd

            val fullStart = min(aStart, bStart)
            val fullEnd = max(aEnd, bEnd)
            val overlapStart = max(aStart, bStart)
            val overlapEnd = min(aEnd, bEnd)
            val hasAxisOverlap = overlapStart < overlapEnd

            return if (anyAxisOverlap) {
                if (hasAxisOverlap) overlapStart to overlapEnd
                else nearestFacesRange(aStart, aEnd, bStart, bEnd, isPrimary)
            } else {
                if (isPrimary) nearestFacesRange(aStart, aEnd, bStart, bEnd, true)
                else fullStart to fullEnd
            }
        }

        paintDistanceLine.withBorderWidth(GUIDE_LINE_WIDTH.dp()) { paintBorder ->
            when (distance.type) {
                DistanceType.VERTICAL -> {
                    val y1 = if (distance.primaryEdge == Edge.TOP) primary.top else primary.bottom
                    val y2 =
                        if (distance.secondaryEdge == Edge.TOP) secondary.top else secondary.bottom

                    val hasHOverlap =
                        max(primary.left, secondary.left) < min(primary.right, secondary.right)
                    val hasVOverlap =
                        !(secondary.bottom <= primary.top || secondary.top >= primary.bottom)
                    val anyOverlap = hasHOverlap || hasVOverlap

                    val primaryWithinSecondary =
                        primary.left >= secondary.left &&
                                primary.right <= secondary.right &&
                                primary.top >= secondary.top &&
                                primary.bottom <= secondary.bottom
                    val secondaryWithinPrimary =
                        secondary.left >= primary.left &&
                                secondary.right <= primary.right &&
                                secondary.top >= primary.top &&
                                secondary.bottom <= primary.bottom

                    val (pStartX, pEndX) = computeRange(
                        aStart = primary.left,
                        aEnd = primary.right,
                        bStart = secondary.left,
                        bEnd = secondary.right,
                        anyAxisOverlap = anyOverlap,
                        isPrimary = true,
                        primaryWithinSecondary = primaryWithinSecondary,
                        secondaryWithinPrimary = secondaryWithinPrimary,
                    )

                    val (sStartX, sEndX) = computeRange(
                        aStart = primary.left,
                        aEnd = primary.right,
                        bStart = secondary.left,
                        bEnd = secondary.right,
                        anyAxisOverlap = anyOverlap,
                        isPrimary = false,
                        primaryWithinSecondary = primaryWithinSecondary,
                        secondaryWithinPrimary = secondaryWithinPrimary,
                    )

                    paintBorder.withColor(primaryColor) { paint ->
                        canvas.drawLine(pStartX, y1, pEndX, y1, paint)
                    }
                    paintBorder.withColor(secondaryColor) { paint ->
                        canvas.drawLine(sStartX, y2, sEndX, y2, paint)
                    }
                }

                DistanceType.HORIZONTAL -> {
                    val x1 = if (distance.primaryEdge == Edge.LEFT) primary.left else primary.right
                    val x2 =
                        if (distance.secondaryEdge == Edge.LEFT) secondary.left else secondary.right

                    val hasVOverlap =
                        max(primary.top, secondary.top) < min(primary.bottom, secondary.bottom)
                    val hasHOverlap =
                        !(secondary.right <= primary.left || secondary.left >= primary.right)
                    val anyOverlap = hasVOverlap || hasHOverlap

                    val primaryWithinSecondary =
                        primary.left >= secondary.left &&
                                primary.right <= secondary.right &&
                                primary.top >= secondary.top &&
                                primary.bottom <= secondary.bottom
                    val secondaryWithinPrimary =
                        secondary.left >= primary.left &&
                                secondary.right <= primary.right &&
                                secondary.top >= primary.top &&
                                secondary.bottom <= primary.bottom

                    val (pStartY, pEndY) = computeRange(
                        aStart = primary.top,
                        aEnd = primary.bottom,
                        bStart = secondary.top,
                        bEnd = secondary.bottom,
                        anyAxisOverlap = anyOverlap,
                        isPrimary = true,
                        primaryWithinSecondary = primaryWithinSecondary,
                        secondaryWithinPrimary = secondaryWithinPrimary,
                    )

                    val (sStartY, sEndY) = computeRange(
                        aStart = primary.top,
                        aEnd = primary.bottom,
                        bStart = secondary.top,
                        bEnd = secondary.bottom,
                        anyAxisOverlap = anyOverlap,
                        isPrimary = false,
                        primaryWithinSecondary = primaryWithinSecondary,
                        secondaryWithinPrimary = secondaryWithinPrimary,
                    )

                    paintBorder.withColor(primaryColor) { paint ->
                        canvas.drawLine(x1, pStartY, x1, pEndY, paint)
                    }
                    paintBorder.withColor(secondaryColor) { paint ->
                        canvas.drawLine(x2, sStartY, x2, sEndY, paint)
                    }
                }
            }
        }
    }

    private fun getColorForElement(element: Any): Int {
        val key = element.hashCode()
        return elementColorMap.getOrPut(key) {
            ELEMENT_COLORS[abs(key) % ELEMENT_COLORS.size]
        }
    }

    private fun getComplementaryColor(color: Int) = Color.rgb(
        255 - Color.red(color),
        255 - Color.green(color),
        255 - Color.blue(color)
    )

    private fun getLabelTextColor(baseColor: Int): Int {
        fun lin(c: Int): Double {
            val s = c / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }

        val lBg = 0.2126 * lin(Color.red(baseColor)) +
                0.7152 * lin(Color.green(baseColor)) +
                0.0722 * lin(Color.blue(baseColor))
        val contrastWhite = (1.0 + 0.05) / (lBg + 0.05)
        val contrastBlack = (lBg + 0.05) / 0.05
        return if (contrastWhite > contrastBlack) Color.WHITE else Color.BLACK
    }

    private fun applyAlpha(color: Int, alpha: Float) = Color.argb(
        (Color.alpha(color) * alpha).toInt(),
        Color.red(color),
        Color.green(color),
        Color.blue(color)
    )

    fun getSelection() = internalEngine?.selection

    fun getPrimarySelection() = internalEngine?.primarySelection

    fun getSecondarySelection() = internalEngine?.secondarySelection

    fun getMeasurementMode() = internalEngine?.measurementMode

    fun getAllElements() = internalEngine?.allElements

    companion object {
        private const val TEXT_SIZE = 8f
        private const val DISTANCE_TEXT_SIZE = 7f
        private const val DASHED_LINE_WIDTH = 1.4f
        private const val DASH_PATTERN_ON = 10f
        private const val DASH_PATTERN_OFF = 5f
        private const val DASH_PHASE = 0f
        private const val TEXT_PADDING_HORIZONTAL = 1f
        private const val TEXT_PADDING_TOP = 7f
        private const val TEXT_PADDING_BOTTOM = 2f
        private const val TEXT_VERTICAL_OFFSET = DISTANCE_TEXT_SIZE
        private const val ARROW_SIZE = 6f
        private const val ARROW_BASE_RATIO = 0.8f
        private const val DIMENSION_TEXT_OFFSET = 3f
        private const val GUIDE_LINE_WIDTH = 1.2f
        private const val GUIDE_EDGE_LEN = ARROW_SIZE
        private const val GUIDE_EDGE_MIN_GAP = 16f

        private val BG_COLOR_DEEP_DARK = "#AC000000".toColorInt()
        private val BG_COLOR_DARK = "#50000000".toColorInt()
        private val BG_COLOR_RED = "#60FFAAAA".toColorInt()
        private val BG_COLOR_BLUE = "#60AAAAFF".toColorInt()

        private val GUIDE_LINE_PRIMARY_COLOR = "#FFFF4081".toColorInt()
        private val GUIDE_LINE_SECONDARY_COLOR = "#FF2979FF".toColorInt()

        private val ELEMENT_COLORS = listOf(
            "#F44336".toColorInt(),
            "#E91E63".toColorInt(),
            "#9C27B0".toColorInt(),
            "#673AB7".toColorInt(),
            "#3F51B5".toColorInt(),
            "#2196F3".toColorInt(),
            "#03A9F4".toColorInt(),
            "#00BCD4".toColorInt(),
            "#009688".toColorInt(),
            "#4CAF50".toColorInt(),
            "#8BC34A".toColorInt(),
            "#CDDC39".toColorInt(),
            "#FFEB3B".toColorInt(),
            "#FFC107".toColorInt(),
            "#FF9800".toColorInt(),
            "#FF5722".toColorInt(),
            "#795548".toColorInt(),
        )
    }
}
