package com.uhufor.inspector.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.uhufor.inspector.ui.compose.dvdp
import com.uhufor.inspector.ui.compose.dvsp

@Composable
internal fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
) {
    InspectorText(
        text = title,
        modifier = modifier.padding(bottom = 2.dvdp),
        fontSize = 10.dvsp,
        fontWeight = FontWeight.Bold,
        overflow = TextOverflow.Ellipsis,
    )
}
