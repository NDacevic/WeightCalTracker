package dev.nebojsadacevic.weightcaltracker.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.TrendChange
import dev.nebojsadacevic.weightcaltracker.ui.UiText
import dev.nebojsadacevic.weightcaltracker.ui.resolve

/** Secondary text, such as the line under a figure. */
@Composable
fun Detail(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Secondary text, looked up in the string resources. */
@Composable
fun Detail(text: UiText, modifier: Modifier = Modifier) = Detail(text.resolve(), modifier)

/** A label on the left with its value on the right. */
@Composable
fun Line(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Marks what opens when tapped. */
@Composable
fun Chevron() {
    Icon(
        painterResource(R.drawable.ic_chevron_right),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** An arrow for the way the trend weight is heading: up, down, or right when steady. */
@Composable
fun TrendArrow(
    trend: TrendChange,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    size: Dp = 24.dp,
) {
    Icon(
        painterResource(R.drawable.ic_trend_up),
        contentDescription = when {
            trend.steady -> stringResource(R.string.steady)
            trend.grams > 0 -> stringResource(R.string.rising)
            else -> stringResource(R.string.falling)
        },
        // The arrow points up-right; turn it right for steady and down-right for falling.
        modifier = Modifier.size(size).rotate(
            when {
                trend.steady -> 45f
                trend.grams > 0 -> 0f
                else -> 90f
            },
        ),
        tint = tint,
    )
}
