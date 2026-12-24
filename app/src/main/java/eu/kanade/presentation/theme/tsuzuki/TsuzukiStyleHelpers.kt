package eu.kanade.presentation.theme.tsuzuki

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

/** Dot writes interface text in capitals; Colour leaves it as it is. */
internal fun TsuzukiTokens.case(s: String): String = if (isDot) s.uppercase() else s

/** The fill of a tile, with Dot's hairline border. Clip to [shape] first. */
internal fun tileFill(t: TsuzukiTokens, shape: Shape): Modifier = Modifier
    .background(t.tile)
    .then(t.tileBorder?.let { Modifier.border(1.dp, it, shape) } ?: Modifier)

/** Body text in the theme's font at a size and weight from a board. */
@Composable
internal fun bodyStyle(size: TextUnit, weight: FontWeight): TextStyle =
    MaterialTheme.typography.bodyMedium.copy(fontSize = size, fontWeight = weight)
