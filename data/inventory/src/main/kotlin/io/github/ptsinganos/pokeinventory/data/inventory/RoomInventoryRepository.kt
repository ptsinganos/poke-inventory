package io.github.ptsinganos.pokeinventory.data.inventory

import androidx.room.withTransaction
import io.github.ptsinganos.pokeinventory.database.CardEntity
import io.github.ptsinganos.pokeinventory.database.InventoryDatabase
import io.github.ptsinganos.pokeinventory.domain.CardId
import io.github.ptsinganos.pokeinventory.domain.Condition
import io.github.ptsinganos.pokeinventory.domain.HoldingKey
import io.github.ptsinganos.pokeinventory.domain.IdentityDestination
import io.github.ptsinganos.pokeinventory.domain.InventoryHolding
import io.github.ptsinganos.pokeinventory.domain.InventoryRepository
import io.github.ptsinganos.pokeinventory.domain.InventoryResult
import io.github.ptsinganos.pokeinventory.domain.OwnedPrinting
import io.github.ptsinganos.pokeinventory.domain.Printing
import io.github.ptsinganos.pokeinventory.domain.PrintingDetails
import io.github.ptsinganos.pokeinventory.domain.PrintingId
import io.github.ptsinganos.pokeinventory.domain.Quantity

class RoomInventoryRepository(private val database: InventoryDatabase) : InventoryRepository {
    private val dao = database.inventoryDao()

    override suspend fun create(
        cardName: String,
        details: PrintingDetails,
        condition: Condition,
        quantity: Quantity
    ): InventoryResult = database.withTransaction {
        val cardId = CardId.new()
        val printing = Printing(PrintingId.new(), cardId, details)
        dao.insertCard(CardEntity(cardId.value, cardName))
        dao.insertPrinting(printing.toEntity())
        insert(HoldingKey(printing.id, condition), quantity)
    }

    override suspend fun add(key: HoldingKey, quantity: Quantity): InventoryResult =
        database.withTransaction {
            val existing = find(key)
            if (existing == null) {
                if (dao.printing(key.printingId.value) ==
                    null
                ) {
                    return@withTransaction InventoryResult.MissingPrinting
                }
                return@withTransaction insert(key, quantity)
            }
            val total =
                existing.quantity.plusOrNull(quantity)
                    ?: return@withTransaction InventoryResult.Overflow
            replaceQuantity(key, total)
        }

    override suspend fun read(): List<OwnedPrinting> = dao.ownedHoldings().map { it.toDomain() }

    override suspend fun setQuantity(key: HoldingKey, quantity: Quantity): InventoryResult =
        database.withTransaction {
            if (find(key) == null) return@withTransaction InventoryResult.MissingHolding
            replaceQuantity(key, quantity)
        }

    override suspend fun editIdentity(
        source: HoldingKey,
        destination: IdentityDestination
    ): InventoryResult = database.withTransaction {
        val holding = find(source) ?: return@withTransaction InventoryResult.MissingHolding
        val target = when (destination) {
            is IdentityDestination.Existing -> {
                find(destination.key)?.let {
                    return@withTransaction InventoryResult.Collision(it)
                }
                if (dao.printing(destination.key.printingId.value) == null) {
                    return@withTransaction InventoryResult.MissingPrinting
                }
                destination.key
            }

            is IdentityDestination.NewPrinting -> {
                val original = checkNotNull(dao.printing(source.printingId.value))
                val printing =
                    Printing(PrintingId.new(), CardId(original.cardId), destination.details)
                dao.insertPrinting(printing.toEntity())
                HoldingKey(printing.id, destination.condition)
            }
        }
        val result = insert(target, holding.quantity)
        dao.deleteHolding(source.printingId.value, source.condition.name)
        result
    }

    override suspend fun delete(key: HoldingKey): InventoryResult = database.withTransaction {
        if (find(key) == null) return@withTransaction InventoryResult.MissingHolding
        dao.deleteHolding(key.printingId.value, key.condition.name)
        InventoryResult.Deleted
    }

    private suspend fun find(key: HoldingKey): InventoryHolding? =
        dao.holding(key.printingId.value, key.condition.name)?.toDomain()

    private suspend fun insert(key: HoldingKey, quantity: Quantity): InventoryResult.Saved {
        val holding = InventoryHolding(key, quantity)
        dao.insertHolding(holding.toEntity())
        return InventoryResult.Saved(holding)
    }

    private suspend fun replaceQuantity(
        key: HoldingKey,
        quantity: Quantity
    ): InventoryResult.Saved {
        dao.updateQuantity(key.printingId.value, key.condition.name, quantity.value)
        return InventoryResult.Saved(InventoryHolding(key, quantity))
    }
}
