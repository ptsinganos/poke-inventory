@file:Suppress("ktlint:standard:function-naming") // Compose UI functions use PascalCase.

package io.github.ptsinganos.pokeinventory.feature.collection

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.ptsinganos.pokeinventory.domain.BrowseOptions
import io.github.ptsinganos.pokeinventory.domain.BrowseSort
import io.github.ptsinganos.pokeinventory.domain.CollectionLayout
import io.github.ptsinganos.pokeinventory.domain.Condition
import io.github.ptsinganos.pokeinventory.domain.Language
import io.github.ptsinganos.pokeinventory.domain.Variant

@Composable
internal fun BrowseControls(
    layout: CollectionLayout,
    browse: BrowseOptions,
    holdings: Holdings.Loaded,
    model: CollectionViewModel
) {
    var filtersOpen by rememberSaveable { mutableStateOf(false) }
    val activeFilters = listOf(browse.set, browse.language, browse.variant, browse.condition)
        .count { it != null }
    Column {
        Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
            Text(
                pluralStringResource(
                    R.plurals.collection_unique_printings,
                    holdings.uniquePrintings,
                    holdings.uniquePrintings
                )
            )
            Text(
                pluralStringResource(
                    R.plurals.collection_physical_cards,
                    if (holdings.physicalCards == 1L) 1 else 2,
                    holdings.physicalCards
                )
            )
        }
        OutlinedTextField(
            value = browse.query,
            onValueChange = { value -> model.changeBrowse { copy(query = value) } },
            modifier = Modifier.fillMaxWidth().testTag("collection-search"),
            label = { Text(stringResource(R.string.collection_search)) },
            singleLine = true
        )
        Row {
            TextButton(onClick = { filtersOpen = true }, modifier = Modifier.weight(1f)) {
                Text(
                    if (activeFilters == 0) {
                        stringResource(R.string.collection_filters)
                    } else {
                        stringResource(R.string.collection_active_filters, activeFilters)
                    }
                )
            }
            BrowseMenu(
                label = stringResource(R.string.collection_sort_value, browse.sort.label()),
                choices = BrowseSort.entries.map { it to it.label() },
                selection = browse.sort,
                onSelect = { value -> model.changeBrowse { copy(sort = value) } },
                modifier = Modifier.weight(1f)
            )
        }
        FlowRow {
            FilterChip(
                selected = layout == CollectionLayout.LIST,
                onClick = { model.setLayout(CollectionLayout.LIST) },
                label = { Text(stringResource(R.string.collection_list_layout)) },
                modifier = Modifier.padding(end = 8.dp)
            )
            FilterChip(
                selected = layout == CollectionLayout.GRID,
                onClick = { model.setLayout(CollectionLayout.GRID) },
                label = { Text(stringResource(R.string.collection_grid_layout)) },
                modifier = Modifier.testTag("collection-grid")
            )
        }
        if (browse.query.isNotEmpty() || activeFilters > 0) {
            TextButton(onClick = { model.changeBrowse { BrowseOptions(sort = sort) } }) {
                Text(stringResource(R.string.collection_clear_browse))
            }
        }
    }
    if (filtersOpen) {
        // A deletion can remove the last owned holding in the selected set.
        val sets = browse.set?.takeUnless { it in holdings.sets }
            ?.let { holdings.sets + it } ?: holdings.sets
        FilterDialog(browse, sets, model) { filtersOpen = false }
    }
}

@Composable
private fun FilterDialog(
    browse: BrowseOptions,
    sets: List<String>,
    model: CollectionViewModel,
    close: () -> Unit
) {
    val any = stringResource(R.string.collection_any)
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.collection_filters)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                BrowseFilter(
                    R.string.collection_set,
                    browse.set,
                    sets.map { it to it },
                    any
                ) { value ->
                    model.changeBrowse { copy(set = value) }
                }
                BrowseFilter(
                    R.string.collection_language,
                    browse.language,
                    Language.entries.map { it to it.label() },
                    any
                ) { value -> model.changeBrowse { copy(language = value) } }
                BrowseFilter(
                    R.string.collection_variant,
                    browse.variant,
                    Variant.entries.map { it to it.label() },
                    any
                ) { value -> model.changeBrowse { copy(variant = value) } }
                BrowseFilter(
                    R.string.collection_condition,
                    browse.condition,
                    Condition.entries.map { it to it.label() },
                    any
                ) { value -> model.changeBrowse { copy(condition = value) } }
            }
        },
        confirmButton = {
            TextButton(onClick = close) { Text(stringResource(R.string.collection_done)) }
        }
    )
}

@Composable
private fun <T> BrowseFilter(
    name: Int,
    selection: T?,
    choices: List<Pair<T, String>>,
    any: String,
    onSelect: (T?) -> Unit
) {
    BrowseMenu(
        label = stringResource(
            R.string.collection_filter_value,
            stringResource(name),
            choices.firstOrNull { it.first == selection }?.second ?: any
        ),
        choices = listOf(null to any) + choices,
        selection = selection,
        onSelect = onSelect
    )
}

@Composable
private fun <T> BrowseMenu(
    label: String,
    choices: List<Pair<T, String>>,
    selection: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(modifier) {
        TextButton(onClick = { expanded = true }) { Text(label) }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            choices.forEach { (value, text) ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        onSelect(value)
                        expanded = false
                    },
                    modifier = Modifier.semantics { selected = value == selection }
                )
            }
        }
    }
}

@Composable
private fun BrowseSort.label(): String = stringResource(
    when (this) {
        BrowseSort.NAME -> R.string.collection_sort_name
        BrowseSort.SET -> R.string.collection_sort_set
        BrowseSort.QUANTITY -> R.string.collection_sort_quantity
        BrowseSort.RECENT -> R.string.collection_sort_recent
    }
)
