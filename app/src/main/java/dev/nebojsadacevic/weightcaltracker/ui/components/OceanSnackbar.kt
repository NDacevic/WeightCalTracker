package dev.nebojsadacevic.weightcaltracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.ui.theme.Headline
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType

/**
 * The app's snackbar: raised and dark, the message on the left and Undo as a pill on the
 * right. A change that can be undone, such as "Saved 95,6 kg", gets a check before it.
 */
@Composable
fun OceanSnackbar(data: SnackbarData, modifier: Modifier = Modifier) {
    val action = data.visuals.actionLabel
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(16.dp),
        color = Ocean.Elevated,
        contentColor = Ocean.Ice,
        border = Hairline,
        shadowElevation = 6.dp,
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (action != null) {
                Icon(painterResource(R.drawable.ic_check_circle), contentDescription = null, tint = Ocean.Sky, modifier = Modifier.size(18.dp))
            }
            Text(data.visuals.message, style = OceanType.LabelMedium, modifier = Modifier.weight(1f))
            if (action != null) {
                Surface(
                    onClick = data::performAction,
                    shape = RoundedCornerShape(12.dp),
                    color = Ocean.CyanSoft,
                    contentColor = Ocean.Sky,
                ) {
                    Text(
                        action,
                        style = OceanType.LabelSmall.copy(fontFamily = Headline),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}
