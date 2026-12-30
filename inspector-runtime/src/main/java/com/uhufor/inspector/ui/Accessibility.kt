package com.uhufor.inspector.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import com.uhufor.inspector.R
import com.uhufor.inspector.UnitMode
import com.uhufor.inspector.engine.TargetUncertainty
import com.uhufor.inspector.engine.TouchTarget
import com.uhufor.inspector.engine.UiNodeActionProperties
import com.uhufor.inspector.engine.UiNodeProperties
import com.uhufor.inspector.ui.components.InfoRow
import com.uhufor.inspector.ui.components.SectionTitle
import com.uhufor.inspector.ui.compose.dvdp

@Composable
internal fun Accessibility(properties: UiNodeProperties, unitMode: UnitMode) {
    val info = properties.accessibility ?: return
    val density = LocalDensity.current.density
    val missing = "—"

    Spacer(Modifier.height(8.dvdp))
    SectionTitle(stringResource(R.string.inspector_accessibility))
    InfoRow(stringResource(R.string.inspector_role), info.role ?: missing)
    InfoRow(stringResource(R.string.inspector_description), info.description ?: missing)
    InfoRow(stringResource(R.string.inspector_enabled), info.enabled.toString())
    val focusable = UiNodeActionProperties.FOCUSABLE in properties.actions
    InfoRow(stringResource(R.string.inspector_focusable), focusable.toString())

    Spacer(Modifier.height(8.dvdp))
    SectionTitle(stringResource(R.string.inspector_touch_target))
    val target = info.target
    if (target == null) {
        InfoRow(stringResource(R.string.inspector_status), stringResource(R.string.inspector_na))
        return
    }

    fun dimensions(width: Float, height: Float): String {
        val w = width.formatMeasurement(unitMode, density)
        val h = height.formatMeasurement(unitMode, density)
        return "$w × $h"
    }

    val size = properties.size
    val touch = target.bounds
    InfoRow(
        stringResource(R.string.inspector_layout),
        dimensions(size.width.toFloat(), size.height.toFloat())
    )
    InfoRow(
        stringResource(R.string.inspector_touch),
        touch?.let { dimensions(it.width(), it.height()) } ?: missing
    )
    target.minimumDp?.let {
        InfoRow(
            stringResource(R.string.inspector_minimum),
            dimensions(it.width * density, it.height * density)
        )
    }
    target.parentDelegateSize?.let {
        val sizeText = dimensions(it.width.toFloat(), it.height.toFloat())
        InfoRow(stringResource(R.string.inspector_parent_delegate), sizeText)
    }
    val status = when (target.meetsRecommendation(density)) {
        true -> R.string.inspector_pass
        false -> R.string.inspector_warning
        null -> R.string.inspector_unknown
    }
    InfoRow(
        stringResource(R.string.inspector_target_check, TouchTarget.RECOMMENDED_DP),
        stringResource(status)
    )
    val reason = when (target.uncertainty) {
        TargetUncertainty.DELEGATE -> R.string.inspector_delegate
        TargetUncertainty.OVERLAP -> R.string.inspector_overlap
        TargetUncertainty.CLIPPED -> R.string.inspector_clipped
        TargetUncertainty.UNKNOWN, null -> return
    }
    InfoRow(stringResource(R.string.inspector_reason), stringResource(reason))
}
