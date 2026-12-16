package dev.nebojsadacevic.weightcaltracker.ui.foods

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.Food
import dev.nebojsadacevic.weightcaltracker.domain.FoodSection
import dev.nebojsadacevic.weightcaltracker.domain.FoodUnit
import dev.nebojsadacevic.weightcaltracker.ui.UiText
import dev.nebojsadacevic.weightcaltracker.ui.components.Hairline
import dev.nebojsadacevic.weightcaltracker.ui.components.OceanButton
import dev.nebojsadacevic.weightcaltracker.ui.resolve
import dev.nebojsadacevic.weightcaltracker.ui.theme.Headline
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType
import dev.nebojsadacevic.weightcaltracker.ui.uiText

/** What a food's kcal are given per, as written after "kcal /": "100 g", "cl", or the item's name. */
fun perWhat(food: Food): UiText = perWhat(food.unit, food.itemName)

fun perWhat(unit: FoodUnit, itemName: String?): UiText = when (unit) {
    FoodUnit.PER_100_G -> uiText(R.string.unit_100_g)
    FoodUnit.PER_CL -> uiText(R.string.unit_cl)
    FoodUnit.PER_ITEM -> itemName?.takeIf { it.isNotBlank() }?.let { UiText.Raw(it.trim()) } ?: uiText(R.string.unit_item)
}

/** The unit an amount of the food is typed in: "g", "cl", or the item's name. */
fun amountUnit(food: Food): UiText = when (food.unit) {
    FoodUnit.PER_100_G -> uiText(R.string.unit_g)
    else -> perWhat(food)
}

/** "239 kcal / 100 g". */
fun perUnitLine(food: Food): UiText = uiText(R.string.per_unit_line, food.kcal, perWhat(food))

/**
 * Each section as its category's name in sky blue (No category in mist), a hairline and its
 * number of foods, over a card with one row per food.
 */
fun LazyListScope.foodSections(
    sections: List<FoodSection>,
    card: Color,
    onClick: (Food) -> Unit,
    keyPrefix: String = "",
) {
    sections.forEach { section ->
        item(key = "$keyPrefix header ${section.category}") {
            FoodSectionHeader(section.category?.let(UiText::Raw) ?: uiText(R.string.no_category), section.foods.size, section.category != null)
        }
        item(key = "$keyPrefix card ${section.category}") {
            FoodCard(section.foods, card, onClick)
        }
    }
}

/** A category's name, a hairline, and how many foods it has; [count] is left out when null. */
@Composable
fun FoodSectionHeader(name: UiText, count: Int?, named: Boolean = true) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(name.resolve(), style = OceanType.LabelMedium, color = if (named) Ocean.Sky else Ocean.Mist)
        Box(Modifier.weight(1f).height(1.dp).background(Ocean.Border))
        count?.let { Text(it.toString(), style = OceanType.LabelSmall, color = Ocean.Mist) }
    }
}

/** The foods of one section in one card, with hairlines between them. */
@Composable
fun FoodCard(foods: List<Food>, color: Color, onClick: (Food) -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = color, contentColor = Ocean.Ice, border = Hairline) {
        Column {
            foods.forEachIndexed { index, food ->
                if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Ocean.Border))
                FoodRow(food) { onClick(food) }
            }
        }
    }
}

/** A food's name with its kcal per unit under it, and a chevron. */
@Composable
private fun FoodRow(food: Food, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("food ${food.name}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(food.name, style = OceanType.LabelMedium.copy(fontFamily = Headline), color = Ocean.Ice)
            Text(perUnitLine(food).resolve(), style = OceanType.LabelSmall, color = Ocean.Mist)
        }
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = Ocean.Mist, modifier = Modifier.size(18.dp))
    }
}

/** A message with an icon, in a card, where a list would be: no foods yet, or no match. */
@Composable
fun FoodsMessage(title: String, text: String, action: String?, onAction: () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = Ocean.Surface, contentColor = Ocean.Ice, border = Hairline) {
        Column(
            Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier
                    .size(48.dp)
                    .background(Ocean.Elevated, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_restaurant), contentDescription = null, tint = Ocean.Sky, modifier = Modifier.size(24.dp))
            }
            Text(title, style = OceanType.LabelMedium.copy(fontFamily = Headline), color = Ocean.Ice)
            Text(text, style = OceanType.LabelSmall, color = Ocean.Mist)
            action?.let {
                OceanButton(it, onAction, Modifier.testTag("foods message action"))
            }
        }
    }
}
