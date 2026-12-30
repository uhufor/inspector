package com.uhufor.inspector.engine

import android.annotation.SuppressLint
import android.graphics.RectF
import android.util.Size
import android.util.SizeF
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.isSpecified

internal object ComposeHitTester {
    private const val INVALID_AREA = Int.MAX_VALUE
    private const val MIN_ELEMENT_SIZE = 0

    @SuppressLint("UseKtx")
    fun hitTest(root: View, x: Int, y: Int): SelectionState? {
        val hitPosition = getWindowRelativePosition(root, x, y)
        val composeViews = mutableListOf<AbstractComposeView>()
        collectComposeViews(root, composeViews)

        var matched: SelectionState? = null
        var smallestArea = INVALID_AREA

        composeViews
            .mapNotNull { composeView ->
                if (composeView.childCount == 0) return@mapNotNull null
                (composeView.getChildAt(0) as? RootForTest)?.semanticsOwner
            }
            .forEach { owner ->
                owner
                    .getAllSemanticsNodes(mergingEnabled = false)
                    .forEach { node: SemanticsNode ->
                        val bounds = node.boundsInWindow
                        if (bounds.width > MIN_ELEMENT_SIZE && bounds.height > MIN_ELEMENT_SIZE) {
                            if (bounds.contains(hitPosition)) {
                                val area = (bounds.width * bounds.height).toInt()
                                if (area < smallestArea) {
                                    matched = SelectionState(
                                        id = node.getNestedBoundsHash(),
                                        bounds = RectF(
                                            bounds.left,
                                            bounds.top,
                                            bounds.right,
                                            bounds.bottom
                                        ),
                                        parentBounds = node.parent?.boundsInWindow?.run {
                                            RectF(left, top, right, bottom)
                                        },
                                        properties = node.getUiNodeProperties()
                                    )
                                    smallestArea = area
                                }
                            }
                        }
                    }
            }

        return matched
    }

    private fun getWindowRelativePosition(
        root: View,
        x: Int,
        y: Int,
    ): Offset {
        val locationOnScreen = IntArray(2)
        val locationInWindow = IntArray(2)
        root.getLocationOnScreen(locationOnScreen)
        root.getLocationInWindow(locationInWindow)

        val hitPosition = Offset(
            (x - locationOnScreen[0] + locationInWindow[0]).toFloat(),
            (y - locationOnScreen[1] + locationInWindow[1]).toFloat(),
        )
        return hitPosition
    }

    @SuppressLint("UseKtx")
    fun scanAllElements(root: View): List<SelectionState> {
        val composeViews = mutableListOf<AbstractComposeView>()
        collectComposeViews(root, composeViews)

        return composeViews
            .mapNotNull { composeView ->
                if (composeView.childCount == 0) return@mapNotNull null
                (composeView.getChildAt(0) as? RootForTest)?.semanticsOwner
            }
            .flatMap { owner ->
                val allNodes = owner.getAllSemanticsNodes(mergingEnabled = false)
                allNodes
                    .filter { node: SemanticsNode ->
                        val bounds = node.boundsInWindow
                        bounds.width > MIN_ELEMENT_SIZE && bounds.height > MIN_ELEMENT_SIZE
                    }
                    .map { node: SemanticsNode ->
                        val bounds = node.boundsInWindow
                        SelectionState(
                            id = node.getNestedBoundsHash(),
                            bounds = RectF(
                                bounds.left,
                                bounds.top,
                                bounds.right,
                                bounds.bottom
                            ),
                            parentBounds = node.parent?.boundsInWindow?.run {
                                RectF(left, top, right, bottom)
                            },
                            properties = node.getUiNodeProperties()
                        )
                    }
            }
    }

    private fun collectComposeViews(view: View, out: MutableList<AbstractComposeView>) {
        if (view.visibility != View.VISIBLE || view.alpha == 0f) return

        if (view is AbstractComposeView) {
            out.add(view)
        }

        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                collectComposeViews(view.getChildAt(i), out)
            }
        }
    }

    private fun SemanticsNode.getNestedBoundsHash(): Int {
        var hash = boundsInWindow.hashCode()
        var node: SemanticsNode? = this
        while (node != null && node.parent != null) {
            hash = hash.plus(node.parent?.boundsInWindow.hashCode())
            node = node.parent
        }
        return hash
    }

    private fun SemanticsNode.getUiNodeProperties(): UiNodeProperties =
        UiNodeProperties(
            type = UiNodeType.COMPOSE,
            accessibility = accessibilityInfo(),
            id = id.toString(),
            size = layoutInfo.run { Size(width, height) },
            distance = getDistanceFromParent(),
            margin = RectF(),
            padding = RectF(),
            actions = buildSet {
                if (config.getOrNull(SemanticsActions.OnClick) != null) {
                    add(UiNodeActionProperties.CLICKABLE)
                }
                if (config.getOrNull(SemanticsActions.OnLongClick) != null) {
                    add(UiNodeActionProperties.LONG_CLICKABLE)
                }
                if (config.getOrNull(SemanticsProperties.Focused) != null) {
                    add(UiNodeActionProperties.FOCUSABLE)
                }
                if (config.getOrNull(SemanticsProperties.ToggleableState) != null) {
                    add(UiNodeActionProperties.CHECKABLE)
                }
                if (config.getOrNull(SemanticsProperties.SelectableGroup) != null) {
                    add(UiNodeActionProperties.SELECTABLE)
                }
            },
            styles = buildSet {
                if (config.getOrNull(SemanticsProperties.Text) != null) {
                    add(
                        UiNodeStyleProperties.TextStyle(
                            text = config.getOrNull(SemanticsProperties.Text).toString(),
                            textColor = null,
                            textSize = null,
                            isBold = false,
                            isItalic = false,
                        )
                    )
                }
            }
        )

    private fun SemanticsNode.accessibilityInfo(): AccessibilityInfo {
        val enabled = !config.contains(SemanticsProperties.Disabled)
        val target = when {
            !enabled -> null
            config.contains(SemanticsActions.OnClick) -> clickTarget()
            config.contains(SemanticsActions.OnLongClick) ->
                TouchTarget(null, uncertainty = TargetUncertainty.UNKNOWN)
            else -> null
        }
        return AccessibilityInfo(
            role = config.getOrNull(SemanticsProperties.Role)?.toString(),
            description = config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(),
            enabled = enabled,
            target = target
        )
    }

    private fun SemanticsNode.clickTarget(): TouchTarget {
        val minimum = layoutInfo.viewConfiguration.minimumTouchTargetSize
        if (!minimum.isSpecified || !minimum.width.value.isFinite() || !minimum.height.value.isFinite()) {
            return TouchTarget(null, uncertainty = TargetUncertainty.UNKNOWN)
        }

        val root = layoutInfo.coordinates.findRootCoordinates()
        val touch = touchBoundsInRoot
        val start = root.localToWindow(touch.topLeft)
        val end = root.localToWindow(touch.bottomRight)
        val bounds = RectF(start.x, start.y, end.x, end.y)
        return TouchTarget(
            bounds = bounds.takeUnless { it.isEmpty },
            minimumDp = SizeF(minimum.width.value, minimum.height.value)
        )
    }

    private fun SemanticsNode.getDistanceFromParent(): RectF {
        val parentBounds = parent?.boundsInWindow ?: return RectF()
        val childBounds = boundsInWindow

        return RectF(
            childBounds.left - parentBounds.left,
            childBounds.top - parentBounds.top,
            parentBounds.right - childBounds.right,
            parentBounds.bottom - childBounds.bottom
        )
    }
}
