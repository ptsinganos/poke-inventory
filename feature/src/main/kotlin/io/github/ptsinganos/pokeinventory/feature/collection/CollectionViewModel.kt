package io.github.ptsinganos.pokeinventory.feature.collection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.ptsinganos.pokeinventory.domain.BrowseOptions
import io.github.ptsinganos.pokeinventory.domain.CollectionBrowsing
import io.github.ptsinganos.pokeinventory.domain.CollectionLayout
import io.github.ptsinganos.pokeinventory.domain.CollectionLayoutRepository
import io.github.ptsinganos.pokeinventory.domain.Condition
import io.github.ptsinganos.pokeinventory.domain.DeletionUndo
import io.github.ptsinganos.pokeinventory.domain.EntryPreferencesRepository
import io.github.ptsinganos.pokeinventory.domain.HoldingKey
import io.github.ptsinganos.pokeinventory.domain.IdentityDestination
import io.github.ptsinganos.pokeinventory.domain.InventoryOperations
import io.github.ptsinganos.pokeinventory.domain.InventoryResult
import io.github.ptsinganos.pokeinventory.domain.Language
import io.github.ptsinganos.pokeinventory.domain.LocalPrinting
import io.github.ptsinganos.pokeinventory.domain.MergePreview
import io.github.ptsinganos.pokeinventory.domain.OwnedPrinting
import io.github.ptsinganos.pokeinventory.domain.PrintingDetails
import io.github.ptsinganos.pokeinventory.domain.Variant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal sealed interface Holdings {
    data object Loading : Holdings
    data object Failed : Holdings
    data class Loaded(
        val rows: List<OwnedPrinting>,
        val sets: List<String>,
        val uniquePrintings: Int,
        val physicalCards: Long
    ) : Holdings
}

internal sealed interface PrintingChoice {
    data object New : PrintingChoice
    data class Existing(val printing: LocalPrinting) : PrintingChoice
}

internal data class EntryForm(
    val original: OwnedPrinting? = null,
    val name: String = "",
    val set: String = "",
    val number: String = "",
    val quantity: String = "1",
    val language: Language = Language.ENGLISH,
    val condition: Condition = Condition.NM,
    val variants: Set<Variant> = emptySet(),
    val choice: PrintingChoice? = if (original == null) PrintingChoice.New else null,
    val localPrintings: List<LocalPrinting> = emptyList()
) {
    val details get() = PrintingDetails(set, number, language, variants)
    val printingChanged get() = original?.printing?.details?.let { it != details } ?: false
    val compatibleChoices get() = localPrintings.filter { it.printing.details == details }
    val existing get() = (choice as? PrintingChoice.Existing)?.printing
}

internal sealed interface Confirmation {
    data class Delete(val row: OwnedPrinting) : Confirmation
    data class Merge(val preview: MergePreview, val refreshed: Boolean = false) : Confirmation
}

internal data class UndoOffer(val row: OwnedPrinting, val ticket: DeletionUndo.Ticket)

internal data class CollectionState(
    val holdings: Holdings = Holdings.Loading,
    val layout: CollectionLayout = CollectionLayout.LIST,
    val browse: BrowseOptions = BrowseOptions(),
    val editor: EntryForm? = null,
    val confirmation: Confirmation? = null,
    val offers: List<UndoOffer> = emptyList(),
    val busy: Boolean = false,
    val message: Int? = null
)

class CollectionViewModel(
    private val operations: InventoryOperations,
    private val preferences: EntryPreferencesRepository,
    private val undo: DeletionUndo,
    private val layouts: CollectionLayoutRepository
) : ViewModel() {
    private val mutableState = MutableStateFlow(CollectionState())
    internal val state = mutableState.asStateFlow()
    private var observation: Job? = null
    private val browseOptions = MutableStateFlow(BrowseOptions())
    private val layoutWrites = Mutex()
    private var layoutChanged = false

    init {
        observe()
        viewModelScope.launch {
            try {
                val layout = layouts.read()
                if (!layoutChanged) update { copy(layout = layout) }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                update { copy(message = R.string.collection_layout_failed) }
            }
        }
    }

    internal fun changeBrowse(change: BrowseOptions.() -> BrowseOptions) {
        val options = browseOptions.value.change()
        update { copy(browse = options) }
        browseOptions.value = options
    }

    internal fun setLayout(layout: CollectionLayout) {
        layoutChanged = true
        update { copy(layout = layout) }
        viewModelScope.launch {
            try {
                layoutWrites.withLock { layouts.save(layout) }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                update { copy(message = R.string.collection_layout_failed) }
            }
        }
    }

    internal fun observe() {
        observation?.cancel()
        update { copy(holdings = Holdings.Loading) }
        observation = viewModelScope.launch {
            try {
                operations.observe().map(::CollectionBrowsing).combine(browseOptions) {
                        snapshot,
                        options
                    ->
                    Holdings.Loaded(
                        snapshot.results(options),
                        snapshot.sets,
                        snapshot.uniquePrintings,
                        snapshot.physicalCards
                    )
                }.flowOn(Dispatchers.Default).collect { loaded ->
                    update { copy(holdings = loaded) }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                update { copy(holdings = Holdings.Failed) }
            }
        }
    }

    internal fun create() = perform(R.string.collection_open_failed) {
        val defaults = preferences.read()
        val form = EntryForm(
            language = defaults?.language ?: Language.ENGLISH,
            condition = defaults?.condition ?: Condition.NM,
            localPrintings = operations.localPrintings()
        )
        update { copy(editor = form) }
    }

    internal fun edit(row: OwnedPrinting) = perform(R.string.collection_open_failed) {
        val details = row.printing.details
        val form = EntryForm(
            original = row,
            name = row.card.name,
            set = details.set,
            number = details.collectorNumber,
            quantity = row.holding.quantity.value.toString(),
            language = details.language,
            condition = row.holding.key.condition,
            variants = details.variants,
            localPrintings = operations.localPrintings().filter {
                it.printing.id != row.printing.id && it.isCompatibleWith(row.printing)
            }
        )
        update { copy(editor = form) }
    }

    internal fun changeForm(change: EntryForm.() -> EntryForm) {
        if (state.value.busy) return
        update {
            val before = editor ?: return@update this
            val after = before.change()
            val revised = if (before.original != null && before.details != after.details) {
                after.copy(choice = null)
            } else {
                after
            }
            copy(editor = revised, message = null)
        }
    }

    internal fun closeEditor() {
        if (!state.value.busy) update { copy(editor = null, confirmation = null, message = null) }
    }

    internal fun saveCreation(form: EntryForm) = perform(R.string.collection_write_failed) {
        val quantity = positiveQuantity(form) ?: return@perform
        val printing = form.existing
        val result = if (printing == null) {
            operations.create(form.name, form.details, form.condition, quantity)
        } else {
            operations.addManual(HoldingKey(printing.printing.id, form.condition), quantity)
        }
        finishSave(result)
    }

    internal fun saveQuantity(form: EntryForm) = perform(R.string.collection_write_failed) {
        val key = checkNotNull(form.original).holding.key
        val quantity = positiveQuantity(form) ?: return@perform
        finishSave(operations.setQuantity(key, quantity))
    }

    internal fun saveIdentity(form: EntryForm) = perform(R.string.collection_write_failed) {
        val source = checkNotNull(form.original).holding.key
        val target = if (!form.printingChanged) {
            IdentityDestination.Existing(source.copy(condition = form.condition))
        } else {
            when (val choice = form.choice) {
                null -> {
                    update { copy(message = R.string.collection_pick_target) }
                    return@perform
                }

                PrintingChoice.New -> IdentityDestination.NewPrinting(form.details, form.condition)

                is PrintingChoice.Existing -> IdentityDestination.Existing(
                    HoldingKey(choice.printing.printing.id, form.condition)
                )
            }
        }
        when (val result = operations.editIdentity(source, target)) {
            is InventoryResult.Collision -> showPreview(
                operations.previewMerge(source, result.destination.key)
            )

            else -> finishSave(result)
        }
    }

    internal fun confirmMerge(preview: MergePreview) = perform(R.string.collection_write_failed) {
        update { copy(confirmation = null) }
        when (val result = operations.confirmMerge(preview)) {
            InventoryResult.StaleMerge -> showPreview(
                operations.previewMerge(
                    preview.source.holding.key,
                    preview.destination.holding.key
                ),
                refreshed = true
            )

            else -> finishSave(result)
        }
    }

    internal fun requestDelete(row: OwnedPrinting) {
        if (!state.value.busy) {
            update {
                copy(confirmation = Confirmation.Delete(row), message = null)
            }
        }
    }

    internal fun cancelConfirmation() {
        if (!state.value.busy) update { copy(confirmation = null, message = null) }
    }

    internal fun confirmDelete(row: OwnedPrinting) = perform(R.string.collection_write_failed) {
        update { copy(confirmation = null) }
        when (val deletion = undo.delete(row.holding.key)) {
            is DeletionUndo.Deletion.Rejected -> update {
                copy(message = deletion.result.message())
            }

            is DeletionUndo.Deletion.Offered -> {
                val offer = UndoOffer(row, deletion.ticket)
                update { copy(offers = listOf(offer) + offers) }
                viewModelScope.launch {
                    while (true) {
                        val remaining = undo.remainingMillis(offer.ticket)
                        if (remaining == 0L) break
                        delay(remaining)
                    }
                    update { copy(offers = offers - offer) }
                }
            }
        }
    }

    internal fun restore(offer: UndoOffer) = perform(R.string.collection_restore_failed) {
        update { copy(offers = offers - offer) }
        val result = undo.restore(offer.ticket)
        val feedback = when (result) {
            is InventoryResult.Saved -> R.string.collection_restored
            is InventoryResult.Collision -> R.string.collection_restore_occupied
            else -> result.message()
        }
        update { copy(message = feedback) }
    }

    internal fun expireUndoOffers() {
        update { copy(offers = offers.filter { undo.remainingMillis(it.ticket) > 0 }) }
    }

    private fun positiveQuantity(form: EntryForm): Int? {
        val value = form.quantity.trim().toIntOrNull()?.takeIf { it > 0 }
        if (value == null) update { copy(message = R.string.collection_invalid_quantity) }
        return value
    }

    private fun showPreview(result: InventoryResult, refreshed: Boolean = false) {
        if (result is InventoryResult.MergeRequired) {
            update { copy(confirmation = Confirmation.Merge(result.preview, refreshed)) }
        } else {
            update {
                copy(
                    message = if (result == InventoryResult.Overflow || !refreshed) {
                        result.message()
                    } else {
                        R.string.collection_stale_merge
                    }
                )
            }
        }
    }

    private fun finishSave(result: InventoryResult) {
        if (result is InventoryResult.Saved) {
            update { copy(editor = null, confirmation = null, message = R.string.collection_saved) }
        } else {
            update { copy(message = result.message()) }
        }
    }

    private fun InventoryResult.message(): Int = when (this) {
        InventoryResult.InvalidDetails -> R.string.collection_invalid_details

        InventoryResult.InvalidQuantity -> R.string.collection_invalid_quantity

        InventoryResult.Overflow -> R.string.collection_overflow

        InventoryResult.MissingHolding, InventoryResult.MissingPrinting ->
            R.string.collection_missing

        InventoryResult.UndoUnavailable -> R.string.collection_undo_expired

        else -> R.string.collection_write_failed
    }

    private fun perform(failure: Int, action: suspend () -> Unit) {
        if (state.value.busy) return
        update { copy(busy = true, message = null) }
        viewModelScope.launch {
            try {
                action()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                update { copy(message = failure) }
            } finally {
                update { copy(busy = false) }
            }
        }
    }

    private inline fun update(change: CollectionState.() -> CollectionState) {
        mutableState.value = mutableState.value.change()
    }
}
