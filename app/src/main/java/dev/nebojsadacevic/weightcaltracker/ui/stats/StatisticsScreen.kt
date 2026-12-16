package dev.nebojsadacevic.weightcaltracker.ui.stats

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.ui.chart.WeightChart
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType

/**
 * The charts (PLAN 8.5), filling the screen without a card. The figures behind them are on
 * [StatisticsDetailsScreen].
 */
@Composable
fun StatisticsScreen(state: StatisticsUiState, modifier: Modifier = Modifier) {
    if (state.chart.days.isEmpty()) {
        Box(modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.no_weigh_ins_yet), style = OceanType.LabelMedium, color = Ocean.Mist)
        }
    } else {
        WeightChart(
            state.chart,
            state.today,
            modifier.fillMaxSize().padding(bottom = 8.dp).testTag("charts"),
        )
    }
}
