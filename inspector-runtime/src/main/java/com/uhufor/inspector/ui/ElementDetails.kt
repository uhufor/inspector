package com.uhufor.inspector.ui

import android.graphics.RectF
import android.icu.text.DecimalFormat
import android.util.Size
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import androidx.core.util.TypedValueCompat
import com.uhufor.inspector.R
import com.uhufor.inspector.UnitMode
import com.uhufor.inspector.engine.SelectionState
import com.uhufor.inspector.engine.UiNodeActionProperties
import com.uhufor.inspector.engine.UiNodeProperties
import com.uhufor.inspector.engine.UiNodeStyleProperties
import com.uhufor.inspector.engine.UiNodeType
import com.uhufor.inspector.ui.components.EditFieldRow
import com.uhufor.inspector.ui.components.InfoRow
import com.uhufor.inspector.ui.components.InspectorText
import com.uhufor.inspector.ui.components.MarginPaddingBox
import com.uhufor.inspector.ui.components.MeasurementMetricBox
import com.uhufor.inspector.ui.components.Row1EditField
import com.uhufor.inspector.ui.components.SectionHeader
import com.uhufor.inspector.ui.components.SectionTitle
import com.uhufor.inspector.ui.components.SmallButton
import com.uhufor.inspector.ui.components.SmallTextField
import com.uhufor.inspector.ui.compose.dvdp
import com.uhufor.inspector.ui.compose.dvsp
import kotlin.math.roundToInt

private val NumberKeyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
private val DetailsPanelShape = RoundedCornerShape(10.dp)

@Composable
internal fun ElementDetails(
    selectionState: SelectionState,
    unitMode: UnitMode,
    isEditMode: Boolean,
    onEditModeChange: (Boolean) -> Unit,
    onRequestFocusable: (Boolean) -> Unit,
    onApplyMarginPadding: (Int, Int, Int, Int, Int, Int, Int, Int) -> Unit,
    onApplyText: (text: String, size: Float?, color: Int?) -> Unit,
) {
    Box(
        modifier = Modifier
            .width(148.dvdp)
            .height(180.dvdp)
            .shadow(4.dp, DetailsPanelShape, clip = false)
            .background(colorResource(R.color.trigger_bg), DetailsPanelShape)
            .border(1.dvdp, colorResource(R.color.trigger_border), DetailsPanelShape)
            .clip(DetailsPanelShape)
            .semantics { isTraversalGroup = true }
            .pointerInput(Unit) {},
        propagateMinConstraints = true,
    ) {
        var editMode by remember { mutableStateOf<EditMode>(EditMode.None) }

        fun onEnterEditMode(mode: EditMode) {
            editMode = mode
            onRequestFocusable(true)
            onEditModeChange(true)
        }

        fun onExitEditMode() {
            editMode = EditMode.None
            onRequestFocusable(false)
            onEditModeChange(false)
        }

        if (!isEditMode) {
            editMode = EditMode.None
        }

        val detailsScroll = rememberScrollState()
        val editorScroll = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dvdp)
                .verticalScroll(if (editMode == EditMode.None) detailsScroll else editorScroll)
        ) {
            when (editMode) {
                is EditMode.None -> {
                    ElementInfoContent(
                        selectionState = selectionState,
                        unitMode = unitMode,
                        onEditMarginPadding = { onEnterEditMode(EditMode.MarginPadding) },
                        onEditText = { onEnterEditMode(EditMode.Text) }
                    )
                }

                is EditMode.MarginPadding -> {
                    MarginPaddingEditor(
                        selectionState = selectionState,
                        unitMode = unitMode,
                        onApply = { ml, mt, mr, mb, pl, pt, pr, pb ->
                            onApplyMarginPadding(ml, mt, mr, mb, pl, pt, pr, pb)
                            onExitEditMode()
                        },
                        onCancel = ::onExitEditMode
                    )
                }

                is EditMode.Text -> {
                    TextEditor(
                        selectionState = selectionState,
                        onApply = { text, textSize, textColor ->
                            onApplyText(text, textSize, textColor)
                            onExitEditMode()
                        },
                        onCancel = ::onExitEditMode
                    )
                }
            }
        }
    }
}

@Composable
private fun ElementInfoContent(
    selectionState: SelectionState,
    unitMode: UnitMode,
    onEditMarginPadding: () -> Unit,
    onEditText: () -> Unit,
) {
    SectionHeader(
        title = stringResource(R.string.inspector_title_details),
        rightContent = {
            if (selectionState.properties.type == UiNodeType.COMPOSE) {
                Image(
                    painterResource(R.drawable.ic_compose),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(12.dvdp),
                )
            }
        }
    )
    Spacer(Modifier.height(4.dvdp))
    Spacer(Modifier.fillMaxWidth().height(1.dvdp).background(colorResource(R.color.trigger_border)))
    Spacer(Modifier.height(4.dvdp))
    InfoRow(
        stringResource(R.string.inspector_label_id),
        selectionState.properties.id
    )

    Measurement(selectionState, unitMode)
    MarginPadding(
        selectionState,
        unitMode,
        onEditRequest = onEditMarginPadding
    )
    TextContent(
        selectionState = selectionState,
        onEditRequest = onEditText
    )
    Actions(selectionState)
    Accessibility(selectionState.properties, unitMode)
    Styles(selectionState)
}

@Composable
private fun MarginPaddingEditor(
    selectionState: SelectionState,
    unitMode: UnitMode,
    onApply: (Int, Int, Int, Int, Int, Int, Int, Int) -> Unit,
    onCancel: () -> Unit,
) {
    EditMarginPadding(
        initialMargin = selectionState.properties.margin,
        initialPadding = selectionState.properties.padding,
        unitMode = unitMode,
        onCancel = onCancel,
        onApply = onApply
    )
}

@Composable
private fun TextEditor(
    selectionState: SelectionState,
    onApply: (text: String, size: Float?, color: Int?) -> Unit,
    onCancel: () -> Unit,
) {
    val textStyle = selectionState.properties.styles
        .filterIsInstance<UiNodeStyleProperties.TextStyle>()
        .firstOrNull()

    if (textStyle != null) {
        val initialTextSize = textStyle.textSize?.toSizeInSp()
        val initialTextColor = textStyle.textColor?.toHexTextColor()

        var textState by remember(textStyle.text) { mutableStateOf(textStyle.text) }
        var textSizeState by remember(initialTextSize) {
            mutableStateOf(initialTextSize?.toDisplayString())
        }
        var textColorState by remember(initialTextColor) {
            mutableStateOf(initialTextColor)
        }

        EditTextContent(
            text = textState,
            onTextChange = { textState = it },
            textSize = textSizeState.orEmpty(),
            onTextSizeChange = { textSizeState = it },
            textColor = textColorState.orEmpty(),
            onTextColorChange = { textColorState = it },
            onApply = {
                val text = textState.trim()
                val textSize = textSizeState
                    ?.takeIf { it.isNotEmpty() }
                    ?.toFloat()
                val textColor = runCatching { textColorState?.toColorInt() }
                    .getOrNull()

                onApply(text, textSize, textColor)
            },
            onCancel = onCancel,
        )
    } else {
        onCancel()
    }
}

@Composable
private fun Measurement(
    selectionState: SelectionState,
    unitMode: UnitMode,
) {
    val density = LocalDensity.current.density
    val size = remember(selectionState.properties.size, unitMode, density) {
        formatSizeString(selectionState.properties.size, unitMode, density)
    }

    val margin = remember(selectionState.properties.distance, unitMode, density) {
        selectionState.properties.distance.formatAsList(unitMode, density)
    }

    Spacer(modifier = Modifier.height(8.dvdp))
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionTitle(stringResource(R.string.inspector_title_distance))
        Spacer(modifier = Modifier.height(2.dvdp))

        val surface = colorResource(R.color.inspector_distance_margin_bg)
        val line = colorResource(R.color.inspector_distance_line)
        val shape = RoundedCornerShape(4.dvdp)

        @Composable
        fun DistanceLabel(value: String, modifier: Modifier) {
            InspectorText(
                text = value,
                fontSize = 8.dvsp,
                fontFamily = FontFamily.Monospace,
                color = colorResource(R.color.inspector_accent),
                modifier = modifier.background(surface).padding(1.dvdp)
            )
        }

        MeasurementMetricBox(
            leftContent = { DistanceLabel(margin[0], Modifier.align(Alignment.Center)) },
            topContent = { DistanceLabel(margin[1], Modifier.align(Alignment.Center)) },
            rightContent = { DistanceLabel(margin[2], Modifier.align(Alignment.Center)) },
            bottomContent = { DistanceLabel(margin[3], Modifier.align(Alignment.Center)) },
            centerContent = {
                InspectorText(
                    text = size,
                    textAlign = TextAlign.Center,
                    fontSize = 8.dvsp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .background(colorResource(R.color.inspector_distance_size_bg), shape)
                        .border(1.dvdp, line, shape)
                        .padding(horizontal = 1.dvdp, vertical = 5.dvdp)
                )
            },
            modifier = Modifier.background(surface, RoundedCornerShape(6.dvdp)).padding(4.dvdp),
            lineColor = line,
            minCellHeight = 20.dvdp
        )
    }
}

@Composable
private fun MarginPadding(
    selectionState: SelectionState,
    unitMode: UnitMode,
    onEditRequest: () -> Unit,
) {
    val density = LocalDensity.current.density
    val isView = selectionState.properties.type == UiNodeType.VIEW

    val margin = remember(selectionState.properties.margin, unitMode, density) {
        selectionState.properties.margin.formatAsList(unitMode, density)
    }

    val padding = remember(selectionState.properties.padding, unitMode, density) {
        selectionState.properties.padding.formatAsList(unitMode, density)
    }

    Spacer(modifier = Modifier.height(8.dvdp))
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            title = stringResource(R.string.inspector_title_margin_padding),
            rightContent = {
                if (isView) {
                    SmallButton(
                        text = stringResource(R.string.inspector_action_edit),
                        onClick = onEditRequest,
                        compact = true
                    )
                }
            }
        )
        Spacer(modifier = Modifier.height(2.dvdp))

        MarginPaddingBox(
            margin = margin,
            padding = padding,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun Actions(selectionState: SelectionState) {
    if (selectionState.properties.actions.isNotEmpty()) {
        Spacer(modifier = Modifier.height(8.dvdp))
        SectionTitle(stringResource(R.string.inspector_title_actions))
        selectionState.properties.actions.forEach { action ->
            InfoRow(
                action.value,
                stringResource(R.string.inspector_value_true)
            )
        }
    }
}

@Composable
private fun Styles(selectionState: SelectionState) {
    val styles = selectionState.properties.styles.filterNot {
        it is UiNodeStyleProperties.TextStyle
    }

    if (styles.isNotEmpty()) {
        Spacer(modifier = Modifier.height(8.dvdp))
        SectionTitle(stringResource(R.string.inspector_title_styles))
        styles.forEach { style ->
            when (style) {
                is UiNodeStyleProperties.ColorStyle -> {
                    style.backgroundType?.let { backgroundType ->
                        InfoRow(
                            stringResource(R.string.inspector_style_bg_type),
                            backgroundType
                        )
                    }
                    style.backgroundColor?.let { backgroundColor ->
                        InfoRow(
                            stringResource(R.string.inspector_style_bg_color),
                            "#${backgroundColor.toHexString()}"
                        )
                    }
                }

                else -> Unit
            }
        }
    }
}

@Composable
private fun TextContent(
    selectionState: SelectionState,
    onEditRequest: () -> Unit,
) {
    val style = selectionState.properties.styles
        .filterIsInstance<UiNodeStyleProperties.TextStyle>()
        .firstOrNull()
        ?: return
    val isEditable = selectionState.properties.type == UiNodeType.VIEW
    val (density, fontScale) = LocalDensity.current.run {
        density to fontScale
    }

    Spacer(modifier = Modifier.height(8.dvdp))
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            title = stringResource(R.string.inspector_style_text),
            rightContent = {
                if (isEditable) {
                    SmallButton(
                        text = stringResource(R.string.inspector_action_edit),
                        onClick = onEditRequest,
                        compact = true
                    )
                }
            }
        )
        Spacer(modifier = Modifier.height(2.dvdp))
        InfoRow(
            stringResource(R.string.inspector_style_text),
            style.text
        )
        style.textColor?.let { textColor ->
            InfoRow(
                stringResource(R.string.inspector_style_text_color),
                "#${textColor.toHexString()}"
            )
        }
        style.textSize?.let { textSize ->
            val sizeInPx = textSize.toDisplayString()
            val sizeInDp = textSize.toSizeInDp().toDisplayString()
            val sizeInSp = textSize.toSizeInSp().toDisplayString()
            InfoRow(
                stringResource(R.string.inspector_style_text_size),
                "${sizeInSp}sp, ${sizeInDp}dp, ${sizeInPx}px"
            )
        }
        if (style.isBold || style.isItalic) {
            val bold = stringResource(R.string.inspector_style_bold)
            val italic = stringResource(R.string.inspector_style_italic)
            val typefaceStyles = buildList {
                if (style.isBold) add(bold)
                if (style.isItalic) add(italic)
            }
            InfoRow(
                stringResource(R.string.inspector_style_text_style),
                typefaceStyles.joinToString(", ")
            )
        }
    }
}

@Composable
private fun EditMarginPadding(
    initialMargin: RectF,
    initialPadding: RectF,
    unitMode: UnitMode,
    onCancel: () -> Unit,
    onApply: (Int, Int, Int, Int, Int, Int, Int, Int) -> Unit,
) {
    val density = LocalDensity.current.density
    fun format(v: Float): String = when (unitMode) {
        UnitMode.DP -> ((v / density).roundToInt()).toString()
        UnitMode.PX -> (v.roundToInt()).toString()
    }

    var ml by remember(
        initialMargin,
        unitMode,
        density
    ) { mutableStateOf(format(initialMargin.left)) }
    var mt by remember(
        initialMargin,
        unitMode,
        density
    ) { mutableStateOf(format(initialMargin.top)) }
    var mr by remember(
        initialMargin,
        unitMode,
        density
    ) { mutableStateOf(format(initialMargin.right)) }
    var mb by remember(
        initialMargin,
        unitMode,
        density
    ) { mutableStateOf(format(initialMargin.bottom)) }

    var pl by remember(
        initialPadding,
        unitMode,
        density
    ) { mutableStateOf(format(initialPadding.left)) }
    var pt by remember(
        initialPadding,
        unitMode,
        density
    ) { mutableStateOf(format(initialPadding.top)) }
    var pr by remember(
        initialPadding,
        unitMode,
        density
    ) { mutableStateOf(format(initialPadding.right)) }
    var pb by remember(
        initialPadding,
        unitMode,
        density
    ) { mutableStateOf(format(initialPadding.bottom)) }

    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            title = stringResource(R.string.inspector_title_edit_margin_padding),
            rightContent = {
                InspectorText(
                    text = unitMode.name.lowercase(),
                    fontSize = 10.dvsp,
                    color = colorResource(R.color.inspector_muted)
                )
            }
        )
        Spacer(modifier = Modifier.height(8.dvdp))

        Row(
            modifier = Modifier.fillMaxWidth()
        ) {
            Spacer(
                modifier = Modifier
                    .height(8.dvdp)
                    .weight(0.6f)
            )
            InspectorText(
                text = stringResource(R.string.inspector_column_margin),
                fontSize = 8.dvsp,
                textAlign = TextAlign.Center,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            InspectorText(
                text = stringResource(R.string.inspector_column_padding),
                fontSize = 8.dvsp,
                textAlign = TextAlign.Center,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(4.dvdp))

        EditFieldRow(
            label = stringResource(R.string.inspector_side_left),
            marginValue = ml,
            onMarginChange = { ml = it },
            paddingValue = pl,
            onPaddingChange = { pl = it },
            keyboardOptions = NumberKeyboardOptions,
            labelWeight = 0.6f,
            fieldWeight = 1f,
            modifier = Modifier,
        )
        EditFieldRow(
            label = stringResource(R.string.inspector_side_top),
            marginValue = mt,
            onMarginChange = { mt = it },
            paddingValue = pt,
            onPaddingChange = { pt = it },
            keyboardOptions = NumberKeyboardOptions,
            labelWeight = 0.6f,
            fieldWeight = 1f,
            modifier = Modifier,
        )
        EditFieldRow(
            label = stringResource(R.string.inspector_side_right),
            marginValue = mr,
            onMarginChange = { mr = it },
            paddingValue = pr,
            onPaddingChange = { pr = it },
            keyboardOptions = NumberKeyboardOptions,
            labelWeight = 0.6f,
            fieldWeight = 1f,
            modifier = Modifier,
        )
        EditFieldRow(
            label = stringResource(R.string.inspector_side_bottom),
            marginValue = mb,
            onMarginChange = { mb = it },
            paddingValue = pb,
            onPaddingChange = { pb = it },
            keyboardOptions = NumberKeyboardOptions,
            labelWeight = 0.6f,
            fieldWeight = 1f,
            modifier = Modifier,
        )

        Spacer(modifier = Modifier.height(2.dvdp))

        Row(modifier = Modifier.fillMaxWidth()) {
            SmallButton(
                text = stringResource(R.string.inspector_btn_cancel),
                onClick = onCancel,
                modifier = Modifier.weight(1f)
            )

            Spacer(modifier = Modifier.width(4.dvdp))

            SmallButton(
                text = stringResource(R.string.inspector_btn_apply),
                primary = true,
                onClick = {
                    fun parse(s: String): Float = s.toFloatOrNull() ?: 0f
                    val f = if (unitMode == UnitMode.DP) density else 1f
                    val mlPx = (parse(ml) * f).roundToInt()
                    val mtPx = (parse(mt) * f).roundToInt()
                    val mrPx = (parse(mr) * f).roundToInt()
                    val mbPx = (parse(mb) * f).roundToInt()
                    val plPx = (parse(pl) * f).roundToInt()
                    val ptPx = (parse(pt) * f).roundToInt()
                    val prPx = (parse(pr) * f).roundToInt()
                    val pbPx = (parse(pb) * f).roundToInt()
                    onApply(mlPx, mtPx, mrPx, mbPx, plPx, ptPx, prPx, pbPx)
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EditTextContent(
    text: String,
    onTextChange: (String) -> Unit,
    textSize: String,
    onTextSizeChange: (String) -> Unit,
    textColor: String,
    onTextColorChange: (String) -> Unit,
    onApply: () -> Unit,
    onCancel: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionTitle(stringResource(R.string.inspector_title_edit_text))
        Spacer(modifier = Modifier.height(8.dvdp))

        InspectorText(
            text = stringResource(R.string.inspector_style_text),
            fontSize = 8.dvsp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Start,
        )
        Spacer(modifier = Modifier.height(2.dvdp))
        SmallTextField(
            value = text,
            onValueChange = onTextChange,
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dvdp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.None)
        )
        Spacer(modifier = Modifier.height(6.dvdp))

        Row1EditField(
            label = stringResource(R.string.inspector_style_size_sp),
            value = textSize,
            onValueChange = onTextSizeChange,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = NumberKeyboardOptions,
            labelWeight = 0.7f,
        )
        Spacer(modifier = Modifier.height(6.dvdp))

        Row1EditField(
            label = stringResource(R.string.inspector_style_color_argb),
            value = textColor,
            onValueChange = { onTextColorChange(it.take(9)) },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            labelWeight = 0.7f,
        )
        Spacer(modifier = Modifier.height(4.dvdp))

        Row(modifier = Modifier.fillMaxWidth()) {
            SmallButton(
                text = stringResource(R.string.inspector_btn_cancel),
                onClick = onCancel,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(4.dvdp))
            SmallButton(
                text = stringResource(R.string.inspector_btn_apply),
                primary = true,
                onClick = onApply,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun Float.toSizeInDp(): Float =
    TypedValueCompat.pxToDp(
        this,
        LocalContext.current.resources.displayMetrics
    )

@Composable
private fun Float.toSizeInSp(): Float =
    TypedValueCompat.pxToSp(
        this,
        LocalContext.current.resources.displayMetrics
    )

fun Float.toDisplayString(): String {
    return DecimalFormat("#.#").format(this)
}

private fun Int.toHexTextColor(): String = "#${toHexString()}"

private fun Int.toHexString(): String =
    Integer.toHexString(this).uppercase().padStart(8, '0')

internal fun Float.formatMeasurement(unitMode: UnitMode, density: Float): String = when (unitMode) {
    UnitMode.DP -> "${(this / density).roundToInt()}dp"
    UnitMode.PX -> "${roundToInt()}px"
}

private fun formatSizeString(size: Size, unitMode: UnitMode, density: Float): String {
    val width = size.width.toFloat().formatMeasurement(unitMode, density)
    val height = size.height.toFloat().formatMeasurement(unitMode, density)
    return "$width × $height"
}

private fun RectF.formatAsList(unitMode: UnitMode, density: Float): List<String> =
    listOf(left, top, right, bottom).map { it.formatMeasurement(unitMode, density) }

@Preview(showBackground = true)
@Composable
internal fun ElementDetailPreview() {
    var isEditMode by remember { mutableStateOf(false) }
    val selectionState = SelectionState(
        id = 0,
        bounds = RectF(0f, 0f, 200f, 100f),
        parentBounds = RectF(0f, 0f, 400f, 200f),
        properties = UiNodeProperties(
            type = UiNodeType.VIEW,
            id = "app:id/showDetail",
            size = Size(200, 100),
            distance = RectF(11f, 10f, 5f, 5f),
            margin = RectF(16f, 16f, 16f, 16f),
            padding = RectF(2f, 8f, 2f, 10f),
            actions = setOf(
                UiNodeActionProperties.CLICKABLE
            ),
            styles = setOf(
                UiNodeStyleProperties.TextStyle(
                    text = "Hello World",
                    textColor = 0xFF000000.toInt(),
                    textSize = 12f,
                    isBold = false,
                    isItalic = false,
                ),
            )
        )
    )
    ElementDetails(
        selectionState = selectionState,
        unitMode = UnitMode.DP,
        isEditMode = isEditMode,
        onEditModeChange = { isEditMode = it },
        onRequestFocusable = {},
        onApplyMarginPadding = { _, _, _, _, _, _, _, _ -> },
        onApplyText = { _, _, _ -> },
    )
}

@Preview(showBackground = true, widthDp = 148, heightDp = 180)
@Composable
internal fun EditMarginPaddingPreview() {
    EditMarginPadding(
        initialMargin = RectF(16f, 16f, 16f, 16f),
        initialPadding = RectF(4f, 8f, 4f, 8f),
        unitMode = UnitMode.DP,
        onCancel = {},
        onApply = { _, _, _, _, _, _, _, _ -> }
    )
}
