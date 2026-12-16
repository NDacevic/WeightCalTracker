package dev.nebojsadacevic.weightcaltracker.ui.foods

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.ui.components.Hairline
import dev.nebojsadacevic.weightcaltracker.ui.theme.Headline
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType

/**
 * The saved foods (saved foods redesign): how many there are, a search with Add food beside
 * it, and the foods by category. Tapping a food, or Add food, opens the food form in a sheet.
 */
@Composable
fun FoodsScreen(state: FoodsUiState, viewModel: FoodsViewModel, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize()) {
        Column(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(pluralStringResource(R.plurals.saved_foods, state.count, state.count), style = OceanType.LabelSmall, color = Ocean.Mist)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                SearchField(state.query, viewModel::search, stringResource(R.string.search_foods), Modifier.weight(1f))
                AddFoodButton { viewModel.add() }
            }
        }
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 96.dp),
        ) {
            when {
                state.count == 0 -> item {
                    FoodsMessage(
                        stringResource(R.string.no_foods_title),
                        stringResource(R.string.no_foods_text),
                        stringResource(R.string.add_food),
                    ) { viewModel.add() }
                }
                state.sections.isEmpty() -> item {
                    FoodsMessage(
                        stringResource(R.string.no_match_title, state.query.trim()),
                        stringResource(R.string.no_match_text),
                        stringResource(R.string.add_named, state.query.trim()),
                    ) { viewModel.add(state.query) }
                }
                else -> foodSections(state.sections, Ocean.Surface, viewModel::edit)
            }
        }
    }
    state.form?.let { FoodFormSheet(it, viewModel) }
}

/** The search with its icon, and an × to empty it once something is typed. */
@Composable
fun SearchField(query: String, onQuery: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier, background: Color = Ocean.Surface) {
    FormTextField(
        value = query,
        onValueChange = onQuery,
        placeholder = placeholder,
        error = false,
        onFocused = {},
        tag = "search foods",
        modifier = modifier,
        background = background,
        leading = { Icon(painterResource(R.drawable.ic_search), contentDescription = null, tint = Ocean.Sky, modifier = Modifier.size(18.dp)) },
        trailing = if (query.isEmpty()) null else {
            {
                val description = stringResource(R.string.clear_search)
                Surface(
                    onClick = { onQuery("") },
                    modifier = Modifier.size(24.dp).semantics { contentDescription = description },
                    shape = CircleShape,
                    color = Ocean.Elevated,
                    contentColor = Ocean.Mist,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(painterResource(R.drawable.ic_close), contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }
        },
    )
}

@Composable
private fun AddFoodButton(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.height(44.dp).testTag("add food"),
        shape = RoundedCornerShape(16.dp),
        color = Ocean.Cobalt,
        contentColor = Ocean.Ice,
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.add_food), style = OceanType.LabelMedium.copy(fontFamily = Headline))
        }
    }
}

/** The food form in a sheet over the tab. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FoodFormSheet(state: FoodFormUiState, viewModel: FoodsViewModel) {
    val shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ModalBottomSheet(
        onDismissRequest = viewModel::closeForm,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = shape,
        containerColor = Ocean.Surface,
        contentColor = Ocean.Ice,
        tonalElevation = 0.dp,
        scrimColor = Ocean.Abyss.copy(alpha = 0.75f),
        dragHandle = null,
        // The keyboard and the navigation bar are made room for inside the hairline below.
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .border(Hairline, shape)
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 40.dp, height = 4.dp)
                    .background(Ocean.Border, CircleShape),
            )
            FoodFormContent(
                state = state,
                editor = viewModel.formEditor,
                onSave = viewModel::save,
                onDelete = if (state.form.original != null) viewModel::delete else null,
                onClose = viewModel::closeForm,
                modifier = Modifier.verticalScroll(rememberScrollState()),
            )
        }
    }
}
