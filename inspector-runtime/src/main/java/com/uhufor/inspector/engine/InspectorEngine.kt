package com.uhufor.inspector.engine

import android.app.Activity
import android.graphics.PointF
import android.graphics.RectF
import android.os.Build
import android.view.View
import android.view.WindowInsets
import com.uhufor.inspector.TraverseType
import com.uhufor.inspector.config.ConfigProvider
import com.uhufor.inspector.util.SwipeGestureDetector
import com.uhufor.inspector.util.WindowManagerUtils
import kotlin.math.max
import kotlin.math.min

internal class InspectorEngine(
    private val configProvider: ConfigProvider,
    private val topActivityProvider: () -> Activity?,
    private val onSelectionChanged: (SelectionState?) -> Unit,
    private val invalidator: () -> Unit,
) {
    var selection: SelectionState? = null
        private set

    var primarySelection: SelectionState? = null
        private set

    var secondarySelection: SelectionState? = null
        private set

    var measurementMode: MeasurementMode = MeasurementMode.Normal
        private set

    var allElements: List<SelectionState> = emptyList()
        private set

    var offsetOnScreen: PointF = PointF()
        private set

    val traverseType: TraverseType
        get() = configProvider.getConfig().traverseType

    private val dfsElements: MutableList<SelectionState> = mutableListOf()

    private fun getDecorView(): View? {
        return runCatching {
            WindowManagerUtils.getDecorViews()?.lastOrNull()
        }.getOrNull() ?: topActivityProvider()?.window?.decorView
    }

    fun handleTap(x: Float, y: Float) {
        val rootView = getDecorView() ?: return

        findElementAt(rootView, x.toInt(), y.toInt())?.let { selection ->
            when (measurementMode) {
                MeasurementMode.Normal -> this.selection = selection
                MeasurementMode.Relative -> secondarySelection = selection
            }
            notifyOnChangeSelectionState()
            invalidate()
        }
    }

    fun handleLongPress(x: Float, y: Float) {
        val rootView = getDecorView() ?: return

        findElementAt(rootView, x.toInt(), y.toInt())?.let { selection ->
            if (measurementMode == MeasurementMode.Relative &&
                primarySelection?.id == selection.id
            ) {
                measurementMode = MeasurementMode.Normal
                primarySelection = null
                secondarySelection = null
                this.selection = selection
            } else {
                measurementMode = MeasurementMode.Relative
                primarySelection = selection
                secondarySelection = null
                this.selection = null
            }
            notifyOnChangeSelectionState()
            invalidate()
        }
    }

    fun handleSwipe(direction: SwipeGestureDetector.GestureDirection) {
        when (measurementMode) {
            MeasurementMode.Normal -> {
                val from = this.selection ?: return

                getNextSelection(direction, from)?.let { selection ->
                    this.selection = selection
                    notifyOnChangeSelectionState()
                    invalidate()
                }
            }

            MeasurementMode.Relative -> {
                val from = this.secondarySelection ?: this.primarySelection ?: return

                getNextSelection(direction, from)?.let { selection ->
                    this.secondarySelection = selection
                    notifyOnChangeSelectionState()
                    invalidate()
                }
            }
        }
    }

    private fun getNextSelection(
        direction: SwipeGestureDetector.GestureDirection,
        from: SelectionState,
    ): SelectionState? = when (traverseType) {
        TraverseType.HIERARCHICAL -> ::getNextHierarchicalSelection
        TraverseType.DFS -> ::getNextDfsSelection
    }(direction, from)

    private fun getNextHierarchicalSelection(
        direction: SwipeGestureDetector.GestureDirection,
        from: SelectionState,
    ): SelectionState? = when (direction) {
        SwipeGestureDetector.GestureDirection.UP -> {
            findParentOf(from)
        }

        SwipeGestureDetector.GestureDirection.DOWN -> {
            findChildrenOf(from).firstOrNull()
        }

        SwipeGestureDetector.GestureDirection.LEFT -> {
            findPreviousSiblingOf(from)
        }

        SwipeGestureDetector.GestureDirection.RIGHT -> {
            findNextSiblingOf(from)
        }
    }

    private fun getNextDfsSelection(
        direction: SwipeGestureDetector.GestureDirection,
        from: SelectionState,
    ): SelectionState? = when (direction) {
        SwipeGestureDetector.GestureDirection.UP -> {
            if (from.parentBounds == null) null
            dfsElements.find { it.bounds == from.parentBounds }
        }

        SwipeGestureDetector.GestureDirection.DOWN -> {
            dfsElements.firstOrNull { it.parentBounds == from.bounds }
        }

        SwipeGestureDetector.GestureDirection.LEFT -> {
            val currentIndex = dfsElements.indexOfFirst { it.id == from.id }
            if (currentIndex > 0) {
                dfsElements[currentIndex - 1]
            } else {
                null
            }
        }

        SwipeGestureDetector.GestureDirection.RIGHT -> {
            val currentIndex = dfsElements.indexOfFirst { it.id == from.id }
            if (currentIndex != -1 && currentIndex < dfsElements.size - 1) {
                dfsElements[currentIndex + 1]
            } else {
                null
            }
        }
    }

    private fun findElementAt(rootView: View, x: Int, y: Int): SelectionState? {
        val composeHit = ComposeHitTester.hitTest(rootView, x, y)
        val viewHit = ViewHitTester.hitTest(rootView, x, y)

        return when {
            composeHit == null -> viewHit
            viewHit == null -> composeHit
            else -> {
                val composeBounds = composeHit.bounds
                val viewBounds = viewHit.bounds

                val composeContainsView = composeBounds.contains(viewBounds)
                val viewContainsCompose = viewBounds.contains(composeBounds)
                if (composeContainsView && !viewContainsCompose) return viewHit
                if (viewContainsCompose && !composeContainsView) return composeHit

                val composeArea = composeBounds.width() * composeBounds.height()
                val viewArea = viewBounds.width() * viewBounds.height()

                when {
                    viewArea <= composeArea -> viewHit
                    else -> composeHit
                }
            }
        }
    }

    fun scanAllElements() {
        UiNodeViewRegistry.clear()
        val rootView: View = getDecorView() ?: return

        val location = IntArray(2)
        rootView.getLocationOnScreen(location)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Add navigation bar width offset when the orientation rotates to the right.
            // In landscape mode, the system places the navigation bar on the left side.
            rootView.rootWindowInsets.getInsets(WindowInsets.Type.navigationBars()).let {
                location[0] = location[0] - it.left
            }
        }
        offsetOnScreen.set(location[0].toFloat(), location[1].toFloat())

        allElements = buildList {
            addAll(ComposeHitTester.scanAllElements(rootView))
            addAll(ViewHitTester.scanAllElements(rootView))
        }
        rebindSelections()

        dfsElements.clear()
        dfsElements.addAll(buildDfsOrderedList())
        notifyOnChangeSelectionState()
        invalidate()
    }

    fun clearScan() {
        UiNodeViewRegistry.clear()
        allElements = emptyList()
        dfsElements.clear()
        selection = null
        primarySelection = null
        secondarySelection = null
        measurementMode = MeasurementMode.Normal
        notifyOnChangeSelectionState()
        invalidate()
    }

    fun getRelativeDistances(): List<Distance> {
        val primary = primarySelection?.bounds ?: return emptyList()
        val secondary = secondarySelection?.bounds ?: return emptyList()

        return RelativeMeasurement.calculateDistances(primary, secondary)
    }

    private fun invalidate() {
        invalidator()
    }

    private fun notifyOnChangeSelectionState() {
        val selected = when (measurementMode) {
            MeasurementMode.Normal -> selection
            MeasurementMode.Relative -> getRelativeSelection()
        }
        onSelectionChanged(selected?.withTargetOverlap())
    }

    // Check only the selection, not every pair of nodes during a scan.
    private fun SelectionState.withTargetOverlap(): SelectionState {
        val info = properties.accessibility ?: return this
        val target = info.target ?: return this
        val touch = target.bounds ?: return this
        // Compose siblings can share a bounds hash. Exclude only one matching entry.
        val selected = allElements.firstOrNull {
            it.id == id && it.properties.type == properties.type && it.bounds == bounds
        }
        val overlaps = allElements.any { other ->
            val otherTouch = other.properties.accessibility?.target?.bounds
            other !== selected && otherTouch != null && RectF.intersects(touch, otherTouch)
        }
        if (!overlaps) return this

        val uncertain = target.copy(uncertainty = TargetUncertainty.OVERLAP)
        return copy(properties = properties.copy(accessibility = info.copy(target = uncertain)))
    }

    private fun getRelativeSelection(): SelectionState? {
        val primary = primarySelection?.bounds ?: return null
        val secondary = secondarySelection?.bounds ?: return null

        return primarySelection?.run {
            copy(
                properties = properties.copy(
                    distance = RelativeMeasurement.getRelativeBounds(primary, secondary)
                )
            )
        }
    }

    private fun List<SelectionState>.sortSpatiallyWithOverlap(
        overlapThreshold: Float = 0.3f,
    ): List<SelectionState> {
        if (size <= 1) return this

        fun SelectionState.centerX(): Float =
            (bounds.left + bounds.right) / 2

        fun RectF.verticalOverlapRatio(other: RectF): Float {
            val overlap = min(this.bottom, other.bottom) - max(this.top, other.top)
            if (overlap <= 0) return 0f
            return overlap / min(this.height(), other.height())
        }

        val sortedByTop = sortedBy { it.bounds.top }

        val rows = mutableListOf<MutableList<SelectionState>>()
        var currentRow = mutableListOf<SelectionState>()

        for (item in sortedByTop) {
            if (currentRow.isEmpty()) {
                currentRow.add(item)
                continue
            }

            val isSameRow = currentRow.any { rowItem ->
                rowItem.bounds.verticalOverlapRatio(item.bounds) >= overlapThreshold
            }

            if (isSameRow) {
                currentRow.add(item)
            } else {
                currentRow.sortBy { it.centerX() }
                rows.add(currentRow)
                currentRow = mutableListOf(item)
            }
        }

        if (currentRow.isNotEmpty()) {
            currentRow.sortBy { it.centerX() }
            rows.add(currentRow)
        }

        return rows.flatten()
    }

    private fun findParentOf(element: SelectionState?): SelectionState? {
        if (element?.parentBounds == null) return null
        return allElements.find { it.bounds == element.parentBounds }
    }

    private fun findChildrenOf(element: SelectionState?): List<SelectionState> {
        if (element == null) return emptyList()
        return allElements
            .asSequence()
            .filter {
                it.parentBounds == element.bounds
            }
            .filterNot {
                it.parentBounds == it.bounds
            }
            .toList()
            .sortSpatiallyWithOverlap()
    }

    private fun findSiblingsOf(element: SelectionState?): List<SelectionState> {
        if (element == null) return emptyList()
        val parent = findParentOf(element) ?: return emptyList()
        return findChildrenOf(parent)
    }

    private fun findPreviousSiblingOf(element: SelectionState?): SelectionState? {
        if (element == null) return null
        val siblings = findSiblingsOf(element)
        val currentIndex = siblings.indexOfFirst { it.id == element.id }
        return if (currentIndex > 0) siblings[currentIndex - 1] else null
    }

    private fun findNextSiblingOf(element: SelectionState?): SelectionState? {
        if (element == null) return null
        val siblings = findSiblingsOf(element)
        val currentIndex = siblings.indexOfFirst { it.id == element.id }
        return if (currentIndex != -1 && currentIndex < siblings.size - 1) siblings[currentIndex + 1] else null
    }

    private fun buildDfsOrderedList(): List<SelectionState> {
        if (allElements.isEmpty()) return emptyList()

        val orderedList = mutableListOf<SelectionState>()
        val visitedGlobal = mutableSetOf<Int>()
        val roots = allElements.filter { findParentOf(it) == null }.sortSpatiallyWithOverlap()

        fun dfsVisit(currentElement: SelectionState) {
            if (currentElement.id in visitedGlobal) {
                return
            }
            visitedGlobal.add(currentElement.id)

            orderedList.add(currentElement)
            val children = findChildrenOf(currentElement)
            for (child in children) {
                dfsVisit(child)
            }
        }

        for (root in roots) {
            dfsVisit(root)
        }
        return orderedList
    }

    private fun rebindSelections() {
        selection = selection?.let { current ->
            allElements.find { it.id == current.id }
        }
        primarySelection = primarySelection?.let { current ->
            allElements.find { it.id == current.id }
        }
        secondarySelection = secondarySelection?.let { current ->
            allElements.find { it.id == current.id }
        }

        if (measurementMode == MeasurementMode.Relative && primarySelection == null) {
            secondarySelection = null
            measurementMode = MeasurementMode.Normal
        }
    }
}
