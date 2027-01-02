@file:Suppress("ktlint:standard:function-naming") // Compose UI functions use PascalCase.

package io.github.ptsinganos.pokeinventory.feature.collection

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ptsinganos.pokeinventory.domain.CollectionLayout
import io.github.ptsinganos.pokeinventory.domain.Condition
import io.github.ptsinganos.pokeinventory.domain.Language
import io.github.ptsinganos.pokeinventory.domain.OwnedPrinting
import io.github.ptsinganos.pokeinventory.domain.PrintingDetails
import io.github.ptsinganos.pokeinventory.domain.Variant
import io.github.ptsinganos.pokeinventory.domain.Verification

@Composable
fun CollectionRoute(model: CollectionViewModel, onScan: (() -> Unit)? = null) {
    val state by model.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { model.expireUndoOffers() }
    val editor = state.editor
    if (editor == null) {
        HoldingsList(state, model, onScan)
    } else {
        BackHandler { model.closeEditor() }
        HoldingEditor(editor, state, model)
    }
    ConfirmationDialog(state.confirmation, state.busy, model)
}

@Composable
private fun HoldingsList(
    state: CollectionState,
    model: CollectionViewModel,
    onScan: (() -> Unit)?
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        SectionTitle(R.string.collection_title)
        Button(onClick = model::create, enabled = !state.busy) {
            Text(stringResource(R.string.collection_add))
        }
        if (onScan != null) {
            TextButton(onClick = onScan, enabled = !state.busy) {
                Text(stringResource(R.string.collection_scan))
            }
        }
        state.message?.let { Feedback(it) }
        LazyVerticalGrid(
            columns = when (state.layout) {
                CollectionLayout.LIST -> GridCells.Fixed(1)

                CollectionLayout.GRID -> GridCells.Adaptive(
                    152.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
                )
            },
            modifier = Modifier.weight(1f).testTag("holdings"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (val holdings = state.holdings) {
                Holdings.Loading -> item(span = { GridItemSpan(maxLineSpan) }) {
                    Column {
                        CircularProgressIndicator()
                        Feedback(R.string.collection_loading)
                    }
                }

                Holdings.Failed -> item(span = { GridItemSpan(maxLineSpan) }) {
                    Column {
                        Feedback(R.string.collection_read_failed)
                        TextButton(onClick = model::observe) {
                            Text(stringResource(R.string.collection_retry))
                        }
                    }
                }

                is Holdings.Loaded -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        BrowseControls(state.layout, state.browse, holdings, model)
                    }
                    if (holdings.rows.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Feedback(
                                if (holdings.uniquePrintings == 0) {
                                    R.string.collection_empty
                                } else {
                                    R.string.collection_no_results
                                }
                            )
                        }
                    }
                    items(holdings.rows, key = {
                        "${it.printing.id.value}:${it.holding.key.condition.name}"
                    }) { row ->
                        HoldingRow(row, state.busy, {
                            model.edit(row)
                        }, { model.requestDelete(row) })
                    }
                }
            }
        }
        if (state.offers.isNotEmpty()) {
            LazyColumn(Modifier.heightIn(max = 180.dp)) {
                items(state.offers) { offer ->
                    UndoRow(offer, state.busy) { model.restore(offer) }
                }
            }
        }
    }
}

@Composable
private fun UndoRow(offer: UndoOffer, busy: Boolean, restore: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
            val name = offer.row.card.name
            val condition = offer.row.holding.key.condition.label()
            Text(stringResource(R.string.collection_deleted, name, condition))
            val description = stringResource(R.string.collection_undo_label, name, condition)
            TextButton(
                onClick = restore,
                enabled = !busy,
                modifier = Modifier.semantics { contentDescription = description }
            ) { Text(stringResource(R.string.collection_undo)) }
        }
    }
}

@Composable
private fun HoldingRow(row: OwnedPrinting, busy: Boolean, edit: () -> Unit, delete: () -> Unit) {
    Card(Modifier.fillMaxWidth().testTag("holding-row")) {
        Column(Modifier.padding(12.dp)) {
            LocalPrintingImage(row.printing.id, row.card.name)
            HoldingSummary(row)
            val condition = row.holding.key.condition.label()
            val editLabel = stringResource(R.string.collection_edit_label, row.card.name, condition)
            val deleteLabel =
                stringResource(R.string.collection_delete_label, row.card.name, condition)
            TextButton(
                edit,
                Modifier.semantics {
                    contentDescription = editLabel
                },
                enabled = !busy
            ) {
                Text(stringResource(R.string.collection_edit))
            }
            TextButton(
                delete,
                Modifier.semantics {
                    contentDescription = deleteLabel
                },
                enabled = !busy
            ) {
                Text(stringResource(R.string.collection_delete))
            }
        }
    }
}

@Composable
private fun HoldingSummary(row: OwnedPrinting) {
    Text(
        row.card.name,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.semantics { heading() }
    )
    PrintingSummary(row.printing.details)
    Text(stringResource(R.string.collection_condition_value, row.holding.key.condition.label()))
    Text(stringResource(R.string.collection_quantity_value, row.holding.quantity.value))
    Text(stringResource(R.string.collection_status, row.printing.verification.label()))
}

@Composable
internal fun PrintingSummary(details: PrintingDetails) {
    Text(stringResource(R.string.collection_set_number, details.set, details.collectorNumber))
    Text(stringResource(R.string.collection_language_value, details.language.label()))
    val variants = Variant.entries.filter { it in details.variants }.map { it.label() }
    Text(
        stringResource(
            R.string.collection_variants_value,
            variants.joinToString(stringResource(R.string.collection_list_separator))
                .ifEmpty { stringResource(R.string.collection_no_variants) }
        )
    )
}

@Composable
private fun ConfirmationDialog(
    confirmation: Confirmation?,
    busy: Boolean,
    model: CollectionViewModel
) {
    when (confirmation) {
        null -> Unit

        is Confirmation.Delete -> AlertDialog(
            onDismissRequest = model::cancelConfirmation,
            title = { Text(stringResource(R.string.collection_confirm_delete)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    HoldingSummary(confirmation.row)
                }
            },
            confirmButton = {
                TextButton(onClick = { model.confirmDelete(confirmation.row) }, enabled = !busy) {
                    Text(stringResource(R.string.collection_delete))
                }
            },
            dismissButton = { CancelButton(model::cancelConfirmation, busy) }
        )

        is Confirmation.Merge -> AlertDialog(
            onDismissRequest = model::cancelConfirmation,
            title = { Text(stringResource(R.string.collection_merge_title)) },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (confirmation.refreshed) Feedback(R.string.collection_refreshed_merge)
                    Text(stringResource(R.string.collection_merge_destination))
                    val preview = confirmation.preview
                    HoldingSummary(preview.destination)
                    Text(
                        stringResource(
                            R.string.collection_printing_id,
                            preview.destination.printing.id.value
                        )
                    )
                    Text(
                        stringResource(
                            R.string.collection_merge_sum,
                            preview.source.holding.quantity.value,
                            preview.destination.holding.quantity.value,
                            preview.total.value
                        )
                    )
                    Text(stringResource(R.string.collection_merge_quantity_separate))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    model.confirmMerge(confirmation.preview)
                }, enabled = !busy) {
                    Text(stringResource(R.string.collection_merge))
                }
            },
            dismissButton = { CancelButton(model::cancelConfirmation, busy) }
        )
    }
}

@Composable
internal fun CancelButton(onClick: () -> Unit, busy: Boolean) {
    TextButton(onClick, enabled = !busy) { Text(stringResource(R.string.collection_cancel)) }
}

@Composable
internal fun Feedback(id: Int) {
    Text(stringResource(id), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}

@Composable
internal fun SectionTitle(id: Int) {
    Text(
        stringResource(id),
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.semantics { heading() }
    )
}

@Composable
internal fun Language.label(): String = stringResource(
    when (this) {
        Language.ENGLISH -> R.string.collection_english
        Language.JAPANESE -> R.string.collection_japanese
    }
)

@Composable
internal fun Condition.label(): String = stringResource(
    when (this) {
        Condition.NM -> R.string.collection_nm
        Condition.LP -> R.string.collection_lp
        Condition.MP -> R.string.collection_mp
        Condition.HP -> R.string.collection_hp
        Condition.DMG -> R.string.collection_dmg
    }
)

@Composable
internal fun Variant.label(): String = stringResource(
    when (this) {
        Variant.NORMAL -> R.string.collection_normal
        Variant.HOLO -> R.string.collection_holo
        Variant.REVERSE_HOLO -> R.string.collection_reverse_holo
        Variant.FIRST_EDITION -> R.string.collection_first_edition
        Variant.UNLIMITED -> R.string.collection_unlimited
        Variant.PROMO -> R.string.collection_promo
        Variant.PPS -> R.string.collection_pps
    }
)

@Composable
private fun Verification.label(): String = stringResource(
    when (this) {
        Verification.PENDING -> R.string.collection_pending
        Verification.VERIFIED -> R.string.collection_verified
        Verification.REQUIRES_REVIEW -> R.string.collection_review
    }
)
