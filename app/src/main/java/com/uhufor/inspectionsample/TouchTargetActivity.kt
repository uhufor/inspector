package com.uhufor.inspectionsample

import android.graphics.Rect
import android.os.Bundle
import android.view.Gravity
import android.view.TouchDelegate
import android.widget.Button
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.doOnLayout
import com.uhufor.inspectionsample.ui.theme.InspectionSampleTheme
import com.uhufor.inspector.Inspector

class TouchTargetActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            InspectionSampleTheme {
                TouchTargets()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        Inspector.showFloatingTrigger()
    }

    override fun onPause() {
        super.onPause()
        Inspector.disableInspection()
        Inspector.hideFloatingTrigger()
    }
}

@Composable
private fun TouchTargets() {
    var taps by rememberSaveable { mutableIntStateOf(0) }
    var lastTarget by rememberSaveable { mutableStateOf("None") }

    fun record(target: String) {
        taps++
        lastTarget = target
    }

    val configuration = LocalViewConfiguration.current
    val smallTarget = remember(configuration) {
        object : ViewConfiguration by configuration {
            override val minimumTouchTargetSize = DpSize(24.dp, 24.dp)
        }
    }
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Touch targets", color = colors.onSurface, style = MaterialTheme.typography.headlineSmall)
        Text(
            "Turn inspection off to test taps. Try tapping just outside a square.",
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            "Taps: $taps    Last: $lastTarget",
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.secondaryContainer)
                .padding(12.dp),
            color = colors.onSecondaryContainer
        )

        TargetSectionHeader("Compose")
        TargetRow("24dp · Auto expansion") {
            ComposeTarget("Auto", 24.dp, ::record)
        }
        TargetRow("24dp · Minimum 24dp") {
            CompositionLocalProvider(LocalViewConfiguration provides smallTarget) {
                ComposeTarget("Small", 24.dp, ::record)
            }
        }
        TargetRow("48dp · Standard") {
            ComposeTarget("Compose 48", 48.dp, ::record)
        }
        TargetRow("24dp · Overlapping targets") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ComposeTarget("Left", 24.dp, ::record)
                ComposeTarget("Right", 24.dp, ::record)
            }
        }

        TargetSectionHeader("Android View")
        TargetRow("24dp · No expansion") {
            ViewTarget("View 24", 24.dp, ::record)
        }
        TargetRow("24dp · TouchDelegate 48dp") {
            ViewTarget("Delegate", 24.dp, ::record, delegate = true)
        }
        TargetRow("48dp · Standard") {
            ViewTarget("View 48", 48.dp, ::record)
        }
    }
}

@Composable
private fun TargetSectionHeader(title: String) {
    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
    Text(
        text = title,
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.titleMedium
    )
}

@Composable
private fun TargetRow(label: String, content: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyMedium
        )
        Box(Modifier.size(104.dp, 56.dp), contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
private fun ComposeTarget(label: String, size: Dp, onTap: (String) -> Unit) {
    Box(
        Modifier
            .size(size)
            .background(MaterialTheme.colorScheme.primary)
            .clickable(role = Role.Button) { onTap(label) }
            .semantics { contentDescription = label }
    )
}

@Composable
private fun ViewTarget(label: String, size: Dp, onTap: (String) -> Unit, delegate: Boolean = false) {
    val side = with(LocalDensity.current) { size.roundToPx() }
    val target = with(LocalDensity.current) { 48.dp.roundToPx() }
    val color = MaterialTheme.colorScheme.primary.toArgb()
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            FrameLayout(context).apply {
                val button = Button(context).apply {
                    contentDescription = label
                    setBackgroundColor(color)
                    setOnClickListener { onTap(label) }
                }
                addView(button, FrameLayout.LayoutParams(side, side, Gravity.CENTER))
                if (delegate) {
                    doOnLayout {
                        val left = (width - target) / 2
                        val top = (height - target) / 2
                        val bounds = Rect(left, top, left + target, top + target)
                        touchDelegate = TouchDelegate(bounds, button)
                    }
                }
            }
        }
    )
}
