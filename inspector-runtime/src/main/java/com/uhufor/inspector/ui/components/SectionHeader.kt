package com.uhufor.inspector.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.uhufor.inspector.R
import com.uhufor.inspector.ui.compose.dvdp

@Composable
internal fun SectionHeader(
    title: String,
    rightContent: (@Composable () -> Unit),
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth()
    ) {
        SectionTitle(title = title)
        Spacer(modifier = Modifier.weight(1f))
        rightContent()
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF17181C, widthDp = 148)
@Composable
private fun SectionHeaderPreview() {
    SectionHeader(
        title = "Hello",
        rightContent = {}
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF17181C, widthDp = 148)
@Composable
private fun SectionHeaderWithButtonPreview() {
    SectionHeader(
        title = "Hello",
        rightContent = {
            SmallButton(
                text = stringResource(R.string.inspector_action_edit),
                onClick = {},
                compact = true
            )
        }
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF17181C, widthDp = 148)
@Composable
private fun SectionHeaderWithIconPreview() {
    SectionHeader(
        title = "Hello",
        rightContent = {
            Image(
                painterResource(R.drawable.ic_compose),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(10.dvdp),
            )
        }
    )
}
