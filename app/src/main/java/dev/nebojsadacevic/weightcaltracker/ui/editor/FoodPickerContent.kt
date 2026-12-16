package dev.nebojsadacevic.weightcaltracker.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.ui.components.Hairline
import dev.nebojsadacevic.weightcaltracker.ui.foods.CloseButton
import dev.nebojsadacevic.weightcaltracker.ui.foods.FoodCard
import dev.nebojsadacevic.weightcaltracker.ui.foods.FoodFormContent
import dev.nebojsadacevic.weightcaltracker.ui.foods.FoodSectionHeader
import dev.nebojsadacevic.weightcaltracker.ui.foods.FoodsMessage
import dev.nebojsadacevic.weightcaltracker.ui.foods.FormHeader
import dev.nebojsadacevic.weightcaltracker.ui.foods.SearchField
import dev.nebojsadacevic.weightcaltracker.ui.foods.amountUnit
import dev.nebojsadacevic.weightcaltracker.ui.foods.foodSections
import dev.nebojsadacevic.weightcaltracker.ui.foods.perUnitLine
import dev.nebojsadacevic.weightcaltracker.ui.keypad.Keypad
import dev.nebojsadacevic.weightcaltracker.ui.resolve
import dev.nebojsadacevic.weightcaltracker.ui.theme.Headline
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType
import dev.nebojsadacevic.weightcaltracker.ui.uiText

/** The amount typed, big. */
private val AmountFigure = TextStyle(
    fontFamily = Headline, fontWeight = FontWeight.Bold, fontSize = 30.sp,
    lineHeight = 32.sp, letterSpacing = (-0.03).em, fontFeatureSettings = "tnum",
)

/**
 * The food picker in place of the calorie editor's fields: the list of foods, then the amount
 * of the one picked, or the form for a new food. Closing it goes back to the editor.
 */
@Composable
internal fun ColumnScope.FoodPickerContent(state: FoodPickerUiState, viewModel: EditorViewModel) {
    when (val step = state.step) {
        is FoodPicker.Choosing -> FoodList(state, step.query, viewModel)
        is FoodPicker.Amount -> AmountStep(state, step, viewModel)
        is FoodPicker.NewFood -> state.form?.let { form ->
            FoodFormContent(
                state = form,
                editor = viewModel.foodForm,
                onSave = viewModel::saveNewFood,
                onDelete = null,
                onClose = viewModel::backFromFoods,
                modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            )
        }
    }
}

/** Recently used foods, then all of them by category, with a search and New food. */
@Composable
private fun ColumnScope.FoodList(state: FoodPickerUiState, query: String, viewModel: EditorViewModel) {
    FormHeader(stringResource(R.string.pick_food), viewModel::closeFoods) {
        Surface(
            onClick = viewModel::newFood,
            modifier = Modifier.height(36.dp).testTag("new food"),
            shape = RoundedCornerShape(12.dp),
            color = Ocean.Cobalt,
            contentColor = Ocean.Ice,
        ) {
            Row(
                Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(16.dp))
                Text(stringResource(R.string.new_food), style = OceanType.LabelSmall.copy(fontFamily = Headline))
            }
        }
    }
    SearchField(query, viewModel::searchFoods, stringResource(R.string.search_saved_foods), background = Ocean.Abyss)
    LazyColumn(Modifier.weight(1f, fill = false)) {
        when {
            state.count == 0 -> item {
                FoodsMessage(stringResource(R.string.no_foods_title), stringResource(R.string.picker_empty), stringResource(R.string.new_food), viewModel::newFood)
            }
            state.sections.isEmpty() -> item {
                FoodsMessage(
                    stringResource(R.string.no_match_title, query.trim()),
                    stringResource(R.string.no_match_text),
                    stringResource(R.string.add_named, query.trim()),
                    viewModel::newFood,
                )
            }
            else -> {
                if (state.recent.isNotEmpty()) {
                    item(key = "recent header") { FoodSectionHeader(uiText(R.string.recently_used), null) }
                    item(key = "recent") { FoodCard(state.recent, Ocean.Elevated, viewModel::pickFood) }
                }
                foodSections(state.sections, Ocean.Elevated, viewModel::pickFood, keyPrefix = "all")
            }
        }
    }
}

/** How much of the picked food, with its kcal as it is typed, then Add to entry and the keypad. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AmountStep(state: FoodPickerUiState, step: FoodPicker.Amount, viewModel: EditorViewModel) {
    val food = step.food
    val unit = amountUnit(food).resolve()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val back = stringResource(R.string.back_to_foods)
        Surface(
            onClick = viewModel::backFromFoods,
            modifier = Modifier.size(36.dp).semantics { contentDescription = back },
            shape = RoundedCornerShape(12.dp),
            color = Ocean.Elevated,
            contentColor = Ocean.Ice,
            border = Hairline,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(food.name, style = OceanType.LabelMedium.copy(fontFamily = Headline), maxLines = 1)
            Text(perUnitLine(food).resolve(), style = OceanType.LabelSmall, color = Ocean.Mist)
        }
        CloseButton(viewModel::closeFoods)
    }
    Surface(
        Modifier.fillMaxWidth().testTag("food amount"),
        shape = RoundedCornerShape(16.dp),
        color = Ocean.Elevated,
        contentColor = Ocean.Ice,
        border = BorderStroke(2.dp, Ocean.Sky),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.amount), style = OceanType.LabelSmall, color = Ocean.Sky)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(step.amount.text, style = AmountFigure)
                    Box(Modifier.padding(start = 2.dp).width(2.dp).height(28.dp).background(Ocean.Sky))
                }
                Text(unit, style = OceanType.LabelMedium, color = Ocean.Mist)
            }
            state.amountKcal?.let { kcal ->
                Text(
                    stringResource(R.string.amount_preview, step.amount.text, unit, food.name, kcal),
                    style = OceanType.LabelSmall,
                    color = Ocean.Sky,
                )
            }
        }
    }
    val enabled = state.amountKcal != null
    Surface(
        onClick = viewModel::addFoodToEntry,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(44.dp).testTag("add to entry"),
        shape = RoundedCornerShape(16.dp),
        color = if (enabled) Ocean.Cobalt else Ocean.Elevated,
        contentColor = if (enabled) Ocean.Ice else Ocean.Mist,
    ) {
        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(18.dp))
            Box(Modifier.width(8.dp))
            Text(stringResource(R.string.add_to_entry), style = OceanType.LabelMedium.copy(fontFamily = Headline))
        }
    }
    if (!WindowInsets.isImeVisible) {
        Keypad(viewModel::type, viewModel::backspace, viewModel::clearInput, viewModel::evaluate)
    }
}

/** The Foods button opposite the date in the calorie editor, opening the picker. */
@Composable
internal fun FoodsButton(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.testTag("foods button"),
        shape = RoundedCornerShape(12.dp),
        color = Ocean.CyanSoft,
        contentColor = Ocean.Sky,
        border = BorderStroke(1.dp, Ocean.Sky),
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(painterResource(R.drawable.ic_restaurant), contentDescription = null, modifier = Modifier.size(14.dp))
            Text(stringResource(R.string.foods_button), style = OceanType.LabelSmall)
        }
    }
}
