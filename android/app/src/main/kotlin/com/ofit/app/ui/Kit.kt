package com.ofit.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The least width, in dp, that a full row of search, filters and sorting needs. */
private const val FILTER_ROW_DP = 1200

/** A row of filters that scrolls sideways where the screen is too narrow for all of it. */
@Composable
fun Modifier.sidewaysWhereNarrow(): Modifier =
    if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= FILTER_ROW_DP) this
    else horizontalScroll(androidx.compose.foundation.rememberScrollState())

/** Under this width, in dp, a header with several buttons puts them on a line of their own. */
private const val HEADER_ROW_DP = 900

/**
 * The header every screen shares (after Home and Nuvio's design system): menu, back, a large title
 * with a line under it, the screen's main actions on the right, over a soft glow of the theme colour.
 */
@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    /** More than one or two buttons: on a phone they squeezed the title to a letter a line. */
    manyActions: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val accent = MaterialTheme.colorScheme.primary
    val below = manyActions && androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < HEADER_ROW_DP
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.horizontalGradient(
                    0f to accent.copy(alpha = 0.16f),
                    0.45f to accent.copy(alpha = 0.04f),
                    1f to Color.Transparent,
                ),
            )
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MenuButton()
        if (onBack != null) BackButton(onClick = onBack)
        Spacer(Modifier.width(4.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 32.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.8).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Color(0x99FFFFFF), maxLines = 1)
            }
        }
        if (!below) actions()
    }
    if (below) {
        androidx.compose.foundation.layout.FlowRow(
            Modifier.padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) { actions() }
    }
    }
}
