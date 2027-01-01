package io.github.ptsinganos.pokeinventory.domain

import java.util.Collections
import java.util.UUID
import kotlinx.coroutines.flow.Flow

@JvmInline
value class CardId(val value: String) {
    companion object {
        fun new(): CardId = CardId(UUID.randomUUID().toString())
    }
}

@JvmInline
value class PrintingId(val value: String) {
    companion object {
        fun new(): PrintingId = PrintingId(UUID.randomUUID().toString())
    }
}

enum class Language { ENGLISH, JAPANESE }

enum class Condition { NM, LP, MP, HP, DMG }

enum class Variant { NORMAL, HOLO, REVERSE_HOLO, FIRST_EDITION, UNLIMITED, PROMO, PPS }

enum class Verification { PENDING, VERIFIED, REQUIRES_REVIEW }

data class Card(val id: CardId, val name: String)

class PrintingDetails(
    val set: String,
    val collectorNumber: String,
    val language: Language,
    variants: Set<Variant>
) {
    // Snapshot caller input so an asynchronous write uses the originally selected identity.
    val variants: Set<Variant> = Collections.unmodifiableSet(variants.toSet())

    fun copy(
        set: String = this.set,
        collectorNumber: String = this.collectorNumber,
        language: Language = this.language,
        variants: Set<Variant> = this.variants
    ): PrintingDetails = PrintingDetails(set, collectorNumber, language, variants)

    override fun equals(other: Any?): Boolean = other is PrintingDetails &&
        set == other.set &&
        collectorNumber == other.collectorNumber &&
        language == other.language &&
        variants == other.variants

    override fun hashCode(): Int {
        var hash = set.hashCode()
        hash = 31 * hash + collectorNumber.hashCode()
        hash = 31 * hash + language.hashCode()
        return 31 * hash + variants.hashCode()
    }
}

data class Printing(
    val id: PrintingId,
    val cardId: CardId,
    val details: PrintingDetails,
    val verification: Verification = Verification.PENDING
)

data class HoldingKey(val printingId: PrintingId, val condition: Condition)

@JvmInline
value class Quantity(val value: Int) {
    init {
        require(value > 0) { "A holding quantity must be positive" }
    }

    fun plusOrNull(other: Quantity): Quantity? =
        if (other.value > Int.MAX_VALUE - value) null else Quantity(value + other.value)
}

/** A null creation time indicates a holding whose original creation time is unknown. */
data class InventoryHolding(
    val key: HoldingKey,
    val quantity: Quantity,
    val createdAtEpochMillis: Long? = null
)

data class OwnedPrinting(val card: Card, val printing: Printing, val holding: InventoryHolding)

data class LocalPrinting(val card: Card, val printing: Printing) {
    fun isCompatibleWith(source: Printing): Boolean = printing.cardId == source.cardId &&
        printing.details.set == source.details.set &&
        printing.details.collectorNumber == source.details.collectorNumber
}

sealed interface IdentityDestination {
    data class Existing(val key: HoldingKey) : IdentityDestination

    /** Create a separate provisional printing for the source card, without editing that printing. */
    data class NewPrinting(val details: PrintingDetails, val condition: Condition) :
        IdentityDestination
}

sealed interface InventoryResult {
    data class Saved(val holding: InventoryHolding) : InventoryResult

    data object Deleted : InventoryResult

    data object InvalidQuantity : InventoryResult

    data object InvalidDetails : InventoryResult

    data object Overflow : InventoryResult

    data object MissingHolding : InventoryResult

    data object MissingPrinting : InventoryResult

    data class Collision(val destination: InventoryHolding) : InventoryResult

    data class MergeRequired(val preview: MergePreview) : InventoryResult

    data object StaleMerge : InventoryResult

    data class DeletedWithSnapshot(val holding: InventoryHolding) : InventoryResult

    data object UndoUnavailable : InventoryResult
}

interface InventoryRepository {
    /** Creates a new provisional printing even if the descriptive text matches another record. */
    suspend fun create(
        cardName: String,
        details: PrintingDetails,
        condition: Condition,
        quantity: Quantity
    ): InventoryResult

    /** Adds by exact key, creating the holding if its printing exists; overflow leaves it unchanged. */
    suspend fun add(key: HoldingKey, quantity: Quantity): InventoryResult

    suspend fun read(): List<OwnedPrinting>

    fun observe(): Flow<List<OwnedPrinting>>

    suspend fun localPrintings(): List<LocalPrinting>

    /** Add manually to a printing chosen by stable ID, remembering entry preferences on success. */
    suspend fun addManual(key: HoldingKey, quantity: Quantity): InventoryResult

    suspend fun setQuantity(key: HoldingKey, quantity: Quantity): InventoryResult

    /** Moves one holding without changing quantity or modifying either printing's metadata. */
    suspend fun editIdentity(source: HoldingKey, destination: IdentityDestination): InventoryResult

    suspend fun delete(key: HoldingKey): InventoryResult

    suspend fun previewMerge(source: HoldingKey, destination: HoldingKey): InventoryResult

    suspend fun confirmMerge(preview: MergePreview): InventoryResult

    suspend fun deleteForUndo(key: HoldingKey): InventoryResult

    suspend fun restore(holding: InventoryHolding): InventoryResult
}

data class EntryPreferences(val language: Language, val condition: Condition)

interface EntryPreferencesRepository {
    /** Returns null until a pair has been saved. */
    suspend fun read(): EntryPreferences?

    suspend fun save(preferences: EntryPreferences)
}

enum class CollectionLayout { LIST, GRID }

interface CollectionLayoutRepository {
    /** Returns [CollectionLayout.LIST] until a layout has been saved. */
    suspend fun read(): CollectionLayout

    suspend fun save(layout: CollectionLayout)
}

/** Inventory use cases accepting raw entry quantities at the application boundary. */
class InventoryOperations(private val repository: InventoryRepository) {
    suspend fun create(
        cardName: String,
        details: PrintingDetails,
        condition: Condition,
        quantity: Int
    ): InventoryResult = withQuantity(quantity) {
        if (cardName.isBlank() || details.set.isBlank() || details.collectorNumber.isBlank()) {
            InventoryResult.InvalidDetails
        } else {
            repository.create(
                cardName.trim(),
                details.copy(
                    set = details.set.trim(),
                    collectorNumber = details.collectorNumber.trim()
                ),
                condition,
                it
            )
        }
    }

    suspend fun addManual(key: HoldingKey, quantity: Int): InventoryResult =
        withQuantity(quantity) { repository.addManual(key, it) }

    suspend fun add(key: HoldingKey, quantity: Int): InventoryResult =
        withQuantity(quantity) { repository.add(key, it) }

    suspend fun read(): List<OwnedPrinting> = repository.read()

    fun observe(): Flow<List<OwnedPrinting>> = repository.observe()

    suspend fun localPrintings(): List<LocalPrinting> = repository.localPrintings()

    suspend fun setQuantity(key: HoldingKey, quantity: Int): InventoryResult =
        withQuantity(quantity) { repository.setQuantity(key, it) }

    suspend fun editIdentity(
        source: HoldingKey,
        destination: IdentityDestination
    ): InventoryResult = repository.editIdentity(source, destination)

    suspend fun delete(key: HoldingKey): InventoryResult = repository.delete(key)

    suspend fun previewMerge(source: HoldingKey, destination: HoldingKey): InventoryResult =
        repository.previewMerge(source, destination)

    suspend fun confirmMerge(preview: MergePreview): InventoryResult =
        repository.confirmMerge(preview)

    private suspend inline fun withQuantity(
        value: Int,
        operation: (Quantity) -> InventoryResult
    ): InventoryResult {
        if (value <= 0) return InventoryResult.InvalidQuantity
        return operation(Quantity(value))
    }
}
