package com.uhufor.inspector.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import com.uhufor.inspector.R
import com.uhufor.inspector.ui.compose.dvdp
import com.uhufor.inspector.ui.compose.dvsp

@Composable
internal fun SmallButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    compact: Boolean = false,
) {
    val background = if (primary) R.color.inspector_apply_bg else R.color.inspector_button_bg
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(colorResource(background))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dvdp, vertical = if (compact) 4.dvdp else 6.dvdp)
    ) {
        InspectorText(
            text = text,
            fontSize = 9.dvsp,
            fontWeight = FontWeight.Bold,
            color = colorResource(if (primary) R.color.trigger_bg else R.color.inspector_accent)
        )
    }
}
