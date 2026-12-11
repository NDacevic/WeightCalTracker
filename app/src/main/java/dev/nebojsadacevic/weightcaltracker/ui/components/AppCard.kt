package dev.nebojsadacevic.weightcaltracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A card with a title, as the screens that are not yet redesigned use. It has the new card's
 * shape and colours, so that every screen looks of a piece.
 *
 * @param onClick makes the whole card tappable; [onClickLabel] names the tap for screen readers.
 * @param summary shown at the end of the title line.
 * @param spacing the space between the title and each part of [content].
 */
@Composable
fun AppCard(
    title: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    summary: (@Composable () -> Unit)? = null,
    spacing: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    OceanCard(modifier, onClick = onClick, onClickLabel = onClickLabel, spacing = spacing) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            summary?.invoke()
        }
        content()
    }
}
