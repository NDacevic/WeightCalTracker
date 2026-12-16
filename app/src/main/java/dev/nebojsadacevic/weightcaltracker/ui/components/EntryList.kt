package dev.nebojsadacevic.weightcaltracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.ui.theme.Headline
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType

private val EntryShape = RoundedCornerShape(16.dp)

/** A figure in a list of entries, such as "95,6 kg" or "780 kcal". */
val EntryFigure = OceanType.LabelMedium.copy(
    fontFamily = Headline, fontWeight = FontWeight.SemiBold, fontSize = 18.sp,
    lineHeight = 21.sp, letterSpacing = (-0.01).em,
)

/**
 * A day's entries of one kind: the button to add another on top, then [entries], which
 * start with a [SectionHeader]. Room is left at the bottom for the snackbar.
 */
@Composable
fun EntryList(
    addLabel: String,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    entries: LazyListScope.() -> Unit,
) {
    LazyColumn(
        modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "add") { AddButton(addLabel, onAdd, Modifier.padding(bottom = 10.dp)) }
        entries()
    }
}

/** "+ Add weigh-in": cobalt and full width. */
@Composable
private fun AddButton(label: String, onClick: () -> Unit, modifier: Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = EntryShape,
        color = Ocean.Cobalt,
        contentColor = Ocean.Ice,
    ) {
        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(18.dp))
            Box(Modifier.width(8.dp))
            Text(label, style = OceanType.LabelMedium.copy(fontFamily = Headline, fontWeight = FontWeight.SemiBold))
        }
    }
}

/** "Logged today ——— Avg: 95,9 kg": the name in sky blue, a hairline, and [summary]. */
@Composable
fun SectionHeader(label: String, modifier: Modifier = Modifier, summary: (@Composable () -> Unit)? = null) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(label, style = OceanType.LabelMedium, color = Ocean.Sky)
        Box(
            Modifier
                .weight(1f)
                .height(1.dp)
                .background(Ocean.Border),
        )
        summary?.invoke()
    }
}

/** One entry as a card with a chevron at the end. Tapping it opens it for editing. */
@Composable
fun EntryCard(
    onClick: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Surface(modifier.fillMaxWidth(), shape = EntryShape, color = Ocean.Surface, contentColor = Ocean.Ice, border = Hairline) {
        Row(
            Modifier
                .clickable(onClickLabel = stringResource(R.string.edit), onClick = onClick)
                .padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            content()
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = Ocean.Mist,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** A small raised badge at the start of an entry card, such as the time. */
@Composable
fun EntryBadge(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(modifier, shape = RoundedCornerShape(12.dp), color = Ocean.Elevated, contentColor = Ocean.Sky, border = Hairline) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

/** Shown in place of the list when there is nothing in it. */
@Composable
fun NoEntries(text: String) {
    Text(text, style = OceanType.LabelMedium, color = Ocean.Mist, modifier = Modifier.padding(horizontal = 4.dp))
}
