package com.uhufor.inspector.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontFamily
import com.uhufor.inspector.R
import com.uhufor.inspector.ui.compose.dvdp
import com.uhufor.inspector.ui.compose.dvsp

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun InfoRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 1.dvdp)
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(4.dvdp))
            .background(colorResource(R.color.inspector_value_bg)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        InspectorText(
            text = label,
            fontSize = 8.5.dvsp,
            modifier = Modifier
                .width(46.dvdp)
                .fillMaxHeight()
                .background(colorResource(R.color.inspector_label_bg))
                .padding(horizontal = 3.dvdp, vertical = 3.dvdp)
                .wrapContentHeight()
        )
        InspectorText(
            text = value,
            fontSize = 8.dvsp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 3.dvdp, vertical = 3.dvdp)
                .basicMarquee(iterations = 5)
        )
    }
}
