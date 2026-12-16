package dev.nebojsadacevic.weightcaltracker.ui.calculators

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.ui.components.CardShape
import dev.nebojsadacevic.weightcaltracker.ui.components.Hairline
import dev.nebojsadacevic.weightcaltracker.ui.resolve
import dev.nebojsadacevic.weightcaltracker.ui.theme.Headline
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType

/**
 * The calculators (PLAN 8.4, calculators redesign): the app's values they start from, then
 * one tile per calculator, two to a row. A tile shows its answer in short and opens the
 * calculator in a sheet.
 */
@Composable
fun CalculatorsScreen(state: CalculatorsUiState, viewModel: CalculatorsViewModel, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.calculators_subtitle), style = OceanType.LabelSmall, color = Ocean.Mist)
        AppValuesStrip(state.app)
        Calculator.entries.chunked(2).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { calculator ->
                    Tile(calculator, tileSummary(calculator, state), { viewModel.open(calculator) }, Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
    state.open?.let { CalculatorSheet(it, state, viewModel) }
}

/** Period average, daily target and estimated burn, side by side. */
@Composable
private fun AppValuesStrip(app: AppValues) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .background(Ocean.Elevated, RoundedCornerShape(16.dp))
            .border(Hairline, RoundedCornerShape(16.dp))
            .padding(12.dp)
            .testTag("app values strip"),
    ) {
        StripValue(stringResource(R.string.period_average_short), app.periodAverage?.kcal, Ocean.Ice)
        StripDivider()
        StripValue(stringResource(R.string.daily_target_short), app.target, Ocean.Sky)
        StripDivider()
        StripValue(stringResource(R.string.estimated_burn_label), app.burnKcal, Ocean.Emerald)
    }
}

@Composable
private fun RowScope.StripValue(label: String, kcal: Int?, color: Color) {
    Column(Modifier.weight(1f).padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = Micro, color = Ocean.Mist)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(kcal?.toString() ?: "–", style = OceanType.LabelMedium.copy(fontFamily = Headline), color = if (kcal == null) Ocean.Mist else color, modifier = Modifier.alignByBaseline())
            if (kcal != null) Text(stringResource(R.string.unit_kcal), style = Micro, color = Ocean.Mist, modifier = Modifier.alignByBaseline())
        }
    }
}

@Composable
private fun StripDivider() {
    Box(Modifier.width(1.dp).fillMaxHeight().background(Ocean.Border))
}

/** A tile: the icon and a status, the answer in short, and the calculator's name. */
@Composable
private fun Tile(calculator: Calculator, summary: TileSummary, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val featured = calculator == Calculator.TARGET_AVERAGE
    Surface(
        onClick = onClick,
        modifier = modifier.testTag("tile ${calculator.name.lowercase()}"),
        shape = CardShape,
        color = if (featured) Ocean.Cobalt else Ocean.Surface,
        contentColor = Ocean.Ice,
        border = if (featured) null else Hairline,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(36.dp)
                        .background(if (featured) Ocean.Elevated.copy(alpha = 0.4f) else Ocean.Elevated, RoundedCornerShape(12.dp))
                        .border(1.dp, if (featured) Ocean.SkySoft.copy(alpha = 0.2f) else Ocean.Border, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(calculator.icon),
                        contentDescription = null,
                        tint = if (featured) Ocean.Ice else calculator.iconColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Box(Modifier.weight(1f))
                summary.pill?.let { TilePill(it) } ?: Icon(
                    painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = if (featured) Ocean.SkySoft else Ocean.Mist,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.Bottom)) {
                Text(
                    summary.figure.resolve(),
                    style = if (summary.hero) Hero else Metric,
                    color = if (summary.quiet) Ocean.Mist else Ocean.Ice,
                )
                summary.detail?.let { Text(it.resolve(), style = Micro, color = summary.detailColor(featured)) }
            }
            Text(stringResource(calculator.shortTitle), style = OceanType.LabelMedium.copy(fontFamily = Headline))
        }
    }
}

@Composable
private fun TilePill(pill: TilePill) {
    val (container, content) = when (pill.tone) {
        Tone.QUIET -> Ocean.Elevated to Ocean.Mist
        Tone.SKY -> Ocean.CyanSoft to Ocean.Sky
        Tone.EMERALD -> Ocean.EmeraldSoft to Ocean.Emerald
        Tone.ROSE -> Ocean.RoseSoft to Ocean.Rose
    }
    Box(
        Modifier
            .background(container, CircleShape)
            .then(if (pill.tone == Tone.QUIET) Modifier.border(Hairline, CircleShape) else Modifier)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(pill.text.resolve(), style = Micro, color = content)
    }
}
