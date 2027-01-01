package io.github.ptsinganos.pokeinventory.data.inventory

import androidx.room.withTransaction
import io.github.ptsinganos.pokeinventory.database.CardEntity
import io.github.ptsinganos.pokeinventory.database.InventoryDatabase
import io.github.ptsinganos.pokeinventory.database.PreferencesEntity
import io.github.ptsinganos.pokeinventory.domain.CardId
import io.github.ptsinganos.pokeinventory.domain.Condition
import io.github.ptsinganos.pokeinventory.domain.HoldingKey
import io.github.ptsinganos.pokeinventory.domain.IdentityDestination
import io.github.ptsinganos.pokeinventory.domain.InventoryHolding
import io.github.ptsinganos.pokeinventory.domain.InventoryRepository
import io.github.ptsinganos.pokeinventory.domain.InventoryResult
import io.github.ptsinganos.pokeinventory.domain.Language
import io.github.ptsinganos.pokeinventory.domain.LocalPrinting
import io.github.ptsinganos.pokeinventory.domain.MergePreview
import io.github.ptsinganos.pokeinventory.domain.OwnedPrinting
import io.github.ptsinganos.pokeinventory.domain.Printing
import io.github.ptsinganos.pokeinventory.domain.PrintingDetails
import io.github.ptsinganos.pokeinventory.domain.PrintingId
import io.github.ptsinganos.pokeinventory.domain.Quantity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomInventoryRepository(private val database: InventoryDatabase) : InventoryRepository {
    private val dao = database.inventoryDao()

    override suspend fun create(
        cardName: String,
        details: PrintingDetails,
        condition: Condition,
        quantity: Quantity
    ): InventoryResult = database.withTransaction {
        if (cardName.isBlank() || details.set.isBlank() || details.collectorNumber.isBlank()) {
            return@withTransaction InventoryResult.InvalidDetails
        }
        val cardId = CardId.new()
        val printing = Printing(PrintingId.new(), cardId, details)
        dao.insertCard(CardEntity(cardId.value, cardName))
        dao.insertPrinting(printing.toEntity())
        remember(details.language, condition)
        insert(HoldingKey(printing.id, condition), quantity)
    }

    override suspend fun add(key: HoldingKey, quantity: Quantity): InventoryResult =
        database.withTransaction { addCopies(key, quantity) }

    override suspend fun addManual(key: HoldingKey, quantity: Quantity): InventoryResult =
        database.withTransaction {
            val printing = dao.printing(key.printingId.value)
                ?: return@withTransaction InventoryResult.MissingPrinting
            val result = addCopies(key, quantity)
            if (result is InventoryResult.Saved) {
                remember(
                    Language.valueOf(printing.language),
                    key.condition
                )
            }
            result
        }

    override suspend fun read(): List<OwnedPrinting> = dao.ownedHoldings().map { it.toDomain() }

    override fun observe(): Flow<List<OwnedPrinting>> =
        dao.observeOwnedHoldings().map { rows -> rows.map { it.toDomain() } }

    override suspend fun localPrintings(): List<LocalPrinting> =
        dao.localPrintings().map { it.toDomain() }

    override suspend fun setQuantity(key: HoldingKey, quantity: Quantity): InventoryResult =
        database.withTransaction {
            val holding = find(key) ?: return@withTransaction InventoryResult.MissingHolding
            replaceQuantity(holding, quantity)
        }

    override suspend fun editIdentity(
        source: HoldingKey,
        destination: IdentityDestination
    ): InventoryResult = database.withTransaction {
        val holding = find(source) ?: return@withTransaction InventoryResult.MissingHolding
        val original = checkNotNull(dao.localPrinting(source.printingId.value)).toDomain().printing
        val target = when (destination) {
            is IdentityDestination.Existing -> {
                val printing = dao.localPrinting(destination.key.printingId.value)?.toDomain()
                    ?: return@withTransaction InventoryResult.MissingPrinting
                if (!printing.isCompatibleWith(
                        original
                    )
                ) {
                    return@withTransaction InventoryResult.InvalidDetails
                }
                find(destination.key)?.let {
                    return@withTransaction InventoryResult.Collision(it)
                }
                destination.key
            }

            is IdentityDestination.NewPrinting -> {
                if (destination.details.set != original.details.set ||
                    destination.details.collectorNumber != original.details.collectorNumber
                ) {
                    return@withTransaction InventoryResult.InvalidDetails
                }
                val printing =
                    Printing(PrintingId.new(), original.cardId, destination.details)
                dao.insertPrinting(printing.toEntity())
                HoldingKey(printing.id, destination.condition)
            }
        }
        val result = insert(holding.copy(key = target))
        dao.deleteHolding(source.printingId.value, source.condition.name)
        result
    }

    override suspend fun previewMerge(
        source: HoldingKey,
        destination: HoldingKey
    ): InventoryResult = database.withTransaction { calculateMerge(source, destination) }

    override suspend fun confirmMerge(preview: MergePreview): InventoryResult =
        database.withTransaction {
            val target = preview.destination.holding.key
            val source = preview.source.holding.key
            val current = calculateMerge(source, target)
            if (current !is InventoryResult.MergeRequired || current.preview != preview) {
                return@withTransaction InventoryResult.StaleMerge
            }
            val result = replaceQuantity(current.preview.destination.holding, current.preview.total)
            dao.deleteHolding(source.printingId.value, source.condition.name)
            result
        }

    override suspend fun delete(key: HoldingKey): InventoryResult =
        when (val result = deleteForUndo(key)) {
            is InventoryResult.DeletedWithSnapshot -> InventoryResult.Deleted
            else -> result
        }

    override suspend fun deleteForUndo(key: HoldingKey): InventoryResult =
        database.withTransaction {
            val holding = find(key) ?: return@withTransaction InventoryResult.MissingHolding
            dao.deleteHolding(key.printingId.value, key.condition.name)
            InventoryResult.DeletedWithSnapshot(holding)
        }

    override suspend fun restore(holding: InventoryHolding): InventoryResult =
        database.withTransaction {
            val key = holding.key
            find(key)?.let { return@withTransaction InventoryResult.Collision(it) }
            if (dao.printing(key.printingId.value) == null) {
                return@withTransaction InventoryResult.MissingPrinting
            }
            insert(holding)
        }

    private suspend fun calculateMerge(
        source: HoldingKey,
        destination: HoldingKey
    ): InventoryResult {
        val from = dao.ownedHolding(source.printingId.value, source.condition.name)?.toDomain()
            ?: return InventoryResult.MissingHolding
        val to =
            dao.ownedHolding(destination.printingId.value, destination.condition.name)?.toDomain()
                ?: return InventoryResult.MissingHolding
        return MergePreview.calculate(from, to)
    }

    private suspend fun addCopies(key: HoldingKey, quantity: Quantity): InventoryResult {
        val existing = find(key)
        if (existing == null) {
            if (dao.printing(key.printingId.value) == null) return InventoryResult.MissingPrinting
            return insert(key, quantity)
        }
        val total = existing.quantity.plusOrNull(quantity) ?: return InventoryResult.Overflow
        return replaceQuantity(existing, total)
    }

    private suspend fun remember(language: Language, condition: Condition) {
        dao.savePreferences(PreferencesEntity(1, language.name, condition.name))
    }

    private suspend fun find(key: HoldingKey): InventoryHolding? =
        dao.holding(key.printingId.value, key.condition.name)?.toDomain()

    private suspend fun insert(key: HoldingKey, quantity: Quantity): InventoryResult.Saved =
        insert(InventoryHolding(key, quantity, System.currentTimeMillis()))

    private suspend fun insert(holding: InventoryHolding): InventoryResult.Saved {
        dao.insertHolding(holding.toEntity())
        return InventoryResult.Saved(holding)
    }

    private suspend fun replaceQuantity(
        holding: InventoryHolding,
        quantity: Quantity
    ): InventoryResult.Saved {
        val key = holding.key
        dao.updateQuantity(key.printingId.value, key.condition.name, quantity.value)
        return InventoryResult.Saved(holding.copy(quantity = quantity))
    }
}
