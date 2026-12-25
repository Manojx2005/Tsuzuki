package eu.kanade.presentation.tsuzuki.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.domain.ui.model.ThemeMode
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.TsuzukiThemeReveal
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** The Colour / Dot cards (Appearance and first run), each drawn in its own colours; picking one plays the circular reveal. */
@Composable
fun TsuzukiThemeCards(appTheme: AppTheme, onPickTheme: (AppTheme) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val colourClick = TsuzukiThemeReveal.click(appTheme, AppTheme.COLOUR) { onPickTheme(AppTheme.COLOUR) }
        val dotClick = TsuzukiThemeReveal.click(appTheme, AppTheme.DOT) { onPickTheme(AppTheme.DOT) }
        ThemeCard(
            selected = appTheme == AppTheme.COLOUR,
            name = stringResource(MR.strings.theme_lnr_colour),
            blurb = stringResource(MR.strings.tsz_theme_colour_sub),
            onClick = colourClick.onClick,
            modifier = Modifier.weight(1f).fillMaxHeight().then(colourClick.modifier),
        ) { ColourPreview() }
        ThemeCard(
            selected = appTheme == AppTheme.DOT,
            name = stringResource(MR.strings.theme_lnr_dot).uppercase(),
            blurb = stringResource(MR.strings.tsz_theme_dot_sub),
            onClick = dotClick.onClick,
            modifier = Modifier.weight(1f).fillMaxHeight().then(dotClick.modifier),
        ) { DotPreview() }
    }
}

/**
 * Appearance offers the same two themes as onboarding. Both are dark-only designs, so the
 * System / Light / Dark choice is not shown ([effectiveThemeMode] always applies dark); the parameters stay for the
 * upstream call site.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun TsuzukiAppearanceThemePicker(
    appTheme: AppTheme,
    themeMode: ThemeMode,
    onPickTheme: (AppTheme) -> Unit,
    onPickMode: (ThemeMode) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        TsuzukiThemeCards(appTheme, onPickTheme = {
            if (it != appTheme) {
                onPickTheme(it)
                (context as? android.app.Activity)?.let { a -> androidx.core.app.ActivityCompat.recreate(a) }
            }
        })
    }
}

@Composable
private fun ThemeCard(
    selected: Boolean,
    name: String,
    blurb: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    preview: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    val tokens = TsuzukiTheme.tokens
    Column(
        modifier
            .clip(shape)
            .background(tokens.tile)
            .border(
                if (selected) 2.dp else 1.dp,
                if (selected) tokens.accent else tokens.tileBorder ?: tokens.track,
                shape,
            )
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        preview()
        Column(Modifier.padding(horizontal = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
            Text(blurb, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ColourPreview() {
    Column(
        Modifier
            .fillMaxWidth()
            .height(96.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF1C2B4A))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                Modifier
                    .weight(1f)
                    .height(24.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFFE9B44C)),
            )
            Box(
                Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.16f)),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(2) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(18.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.White.copy(alpha = 0.12f)),
                )
            }
        }
    }
}

@Composable
private fun DotPreview() {
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .height(96.dp)
            .clip(shape)
            .background(Color.Black)
            .border(1.dp, Color(0xFF262626), shape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                Modifier
                    .weight(1f)
                    .height(24.dp)
                    .border(1.dp, Color(0xFF333333), RoundedCornerShape(8.dp)),
            )
            Box(
                Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFF2D2D)),
            )
        }
        Row(Modifier.padding(horizontal = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(12) { k ->
                Box(
                    Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .clip(CircleShape)
                        .background(
                            when {
                                k < 7 -> Color.White
                                k == 7 -> Color(0xFFFF2D2D)
                                else -> Color(0xFF2E2E2E)
                            },
                        ),
                )
            }
        }
    }
}
