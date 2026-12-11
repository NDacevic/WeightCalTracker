package dev.nebojsadacevic.weightcaltracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A card with a title, as every screen uses.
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
    val body: @Composable ColumnScope.() -> Unit = {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(spacing)) {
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
    if (onClick == null) {
        ElevatedCard(modifier.fillMaxWidth(), content = body)
    } else {
        ElevatedCard(
            onClick = onClick,
            modifier = modifier
                .fillMaxWidth()
                // Names the tap for screen readers; the card supplies the action.
                .semantics { onClick(label = onClickLabel, action = null) },
            content = body,
        )
    }
}
