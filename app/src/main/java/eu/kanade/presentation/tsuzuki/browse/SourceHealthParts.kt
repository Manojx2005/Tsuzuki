package eu.kanade.presentation.tsuzuki.browse

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.tsuzukiBackground
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.presentation.tsuzuki.settings.TsuzukiSettingsTitle
import eu.kanade.tachiyomi.tsuzuki.sourcehealth.SourceHealthStatus

internal val SourceTileShape = RoundedCornerShape(22.dp)

/** One row of a list that shares a tile; in [columns] side by side, each column is its own tile. */
@Composable
internal fun Modifier.sourceListTile(
    index: Int,
    count: Int,
    columns: Int = 1,
    color: Color = TsuzukiTheme.tokens.tile,
): Modifier {
    val top = if (index < columns) 22.dp else 0.dp
    val bottom = if (index >= count - columns) 22.dp else 0.dp
    return clip(RoundedCornerShape(top, top, bottom, bottom)).background(color)
}

@Composable
internal fun Modifier.sourceTile(): Modifier {
    val tokens = TsuzukiTheme.tokens
    val border = tokens.tileBorder?.let { Modifier.border(1.dp, it, SourceTileShape) } ?: Modifier
    return clip(SourceTileShape).background(tokens.tile).then(border)
}

/** The frame of the pages behind Browse: title row, then content 12 dp from the edges. */
@Composable
internal fun SourcePage(
    title: String,
    onBack: () -> Unit,
    note: (@Composable () -> Unit)? = null,
    actions: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize().tsuzukiBackground(TsuzukiTheme.tokens)) {
        TsuzukiSettingsTitle(title, onBack, note = note, end = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { actions() }
        })
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) { content() }
    }
}

@Composable
internal fun sourceListPadding(): PaddingValues =
    PaddingValues(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 16.dp)

@Composable
internal fun SourceChevron() {
    Icon(
        Icons.AutoMirrored.Outlined.KeyboardArrowRight,
        contentDescription = null,
        tint = TsuzukiTheme.tokens.mutedText,
        modifier = Modifier.size(20.dp),
    )
}

@Composable
internal fun SourceRoundButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val tokens = TsuzukiTheme.tokens
    Box(
        modifier.size(48.dp).clip(CircleShape).background(tokens.tile)
            .then(tokens.tileBorder?.let { Modifier.border(1.dp, it, CircleShape) } ?: Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = if (enabled) tokens.dotOn else tokens.mutedText,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
internal fun SourceState(health: SourceHealthStatus?) {
    if (health != SourceHealthStatus.DOWN && health != SourceHealthStatus.SLOW) return
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        HealthMark(health, announce = false)
        Text(tsuzukiMenuLabel(health.label()), style = MaterialTheme.typography.labelSmall, color = health.color())
    }
}

/** The marks differ in shape as well, so they never depend on colour alone. */
@Composable
internal fun HealthMark(status: SourceHealthStatus, announce: Boolean = true, size: Dp = 10.dp) {
    val label = status.label()
    val color = status.color()
    val semantics = if (announce) Modifier.semantics { contentDescription = label } else Modifier
    Canvas(Modifier.size(size).then(semantics)) {
        val unit = this.size.minDimension / 12f
        when (status) {
            SourceHealthStatus.WORKING -> drawCircle(color, 5.5f * unit)
            SourceHealthStatus.SLOW -> {
                drawCircle(color, 4.6f * unit, style = Stroke(1.8f * unit))
                val corner = Offset(center.x - 4.6f * unit, center.y - 4.6f * unit)
                drawArc(color, 90f, 180f, true, corner, Size(9.2f * unit, 9.2f * unit))
            }
            SourceHealthStatus.DOWN -> {
                val near = 2f * unit
                val far = 10f * unit
                drawLine(color, Offset(near, near), Offset(far, far), 2.6f * unit, StrokeCap.Round)
                drawLine(color, Offset(far, near), Offset(near, far), 2.6f * unit, StrokeCap.Round)
            }
            SourceHealthStatus.UNKNOWN ->
                drawLine(color, Offset(3f * unit, 6f * unit), Offset(9f * unit, 6f * unit), 2f * unit, StrokeCap.Round)
        }
    }
}

/** A number tile in a row of its own kind: small name above a large number. */
@Composable
internal fun SourceNumberTile(
    name: String,
    number: Int,
    unit: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    alert: Boolean = false,
    chosen: Boolean = false,
    mark: (@Composable () -> Unit)? = null,
) {
    val tokens = TsuzukiTheme.tokens
    val ink = when {
        filled -> tokens.onAccent
        alert -> tokens.sourceDown
        else -> tokens.dotOn
    }
    val ring = if (tokens.isDot) tokens.dotOn else tokens.accent
    Column(
        modifier.sourceTile()
            .then(if (filled) Modifier.background(tokens.accent) else Modifier)
            .then(if (chosen) Modifier.border(1.5.dp, ring, SourceTileShape) else Modifier)
            .semantics { if (mark != null) selected = chosen }
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 68.dp).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            mark?.invoke()
            Text(
                tsuzukiMenuLabel(name),
                style = MaterialTheme.typography.labelSmall,
                color = if (filled) tokens.onAccent else tokens.mutedText,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            Text(
                number.toString(),
                Modifier.alignByBaseline(),
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 28.sp, lineHeight = 30.sp),
                fontWeight = FontWeight.Black,
                color = ink,
            )
            if (unit != null) {
                Text(
                    tsuzukiMenuLabel(unit),
                    Modifier.alignByBaseline(),
                    style = MaterialTheme.typography.labelMedium,
                    color = ink,
                )
            }
        }
    }
}

/** Names several sources share: those need their language beside them. */
internal fun repeatedNames(names: List<String>): Set<String> =
    names.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
