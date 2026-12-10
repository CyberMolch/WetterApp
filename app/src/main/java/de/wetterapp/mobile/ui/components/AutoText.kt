package de.wetterapp.mobile.ui.components

import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Einzeiliger Text, der bei schmalen Displays schrittweise verkleinert wird,
 * statt abgeschnitten zu werden oder zu überlappen.
 */
@Composable
fun AutoText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    minSize: TextUnit = 8.sp,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
) {
    val s = style.let { if (color != Color.Unspecified) it.copy(color = color) else it }
        .let { if (textAlign != null) it.copy(textAlign = textAlign) else it }
    BasicText(
        text = text,
        modifier = modifier,
        style = s,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = minSize, maxFontSize = style.fontSize, stepSize = 0.25.sp),
    )
}

@Composable
fun AutoText(
    text: AnnotatedString,
    style: TextStyle,
    modifier: Modifier = Modifier,
    minSize: TextUnit = 8.sp,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = style,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = minSize, maxFontSize = style.fontSize, stepSize = 0.25.sp),
    )
}
