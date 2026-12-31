package io.github.ptsinganos.pokeinventory.domain

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class InventoryTest {
    private val details = PrintingDetails(
        set = "Base Set",
        collectorNumber = "4",
        language = Language.ENGLISH,
        variants = setOf(Variant.HOLO, Variant.FIRST_EDITION)
    )
    private val key = HoldingKey(PrintingId("printing-1"), Condition.NM)

    @Test
    fun printingDetailsIgnoreVariantOrderButDistinguishLanguageAndVariants() {
        val reordered = details.copy(variants = setOf(Variant.FIRST_EDITION, Variant.HOLO))

        assertEquals(details, reordered)
        assertEquals(details.hashCode(), reordered.hashCode())
        assertNotEquals(details, details.copy(language = Language.JAPANESE))
        assertNotEquals(details, details.copy(variants = setOf(Variant.HOLO, Variant.UNLIMITED)))
    }

    @Test
    fun provisionalPrintingsWithIdenticalDetailsHaveSeparateHoldingKeys() {
        val first = Printing(key.printingId, CardId("card-1"), details)
        val second = first.copy(id = PrintingId("printing-2"))

        assertEquals(Verification.PENDING, first.verification)
        assertEquals(Verification.PENDING, second.verification)
        assertNotEquals(first, second)
        assertNotEquals(key, HoldingKey(second.id, key.condition))
        assertNotEquals(key, key.copy(condition = Condition.LP))
    }

    @Test
    fun printingDetailsSnapshotTheSelectedVariants() {
        val selection = mutableSetOf(Variant.HOLO, Variant.FIRST_EDITION)
        val selectedDetails = details.copy(variants = selection)
        val originalHash = selectedDetails.hashCode()

        selection.clear()
        selection.add(Variant.PROMO)

        assertEquals(details, selectedDetails)
        assertEquals(originalHash, selectedDetails.hashCode())
    }

    @Test
    fun quantitiesMustBePositive() {
        assertThrows(IllegalArgumentException::class.java) { Quantity(0) }
        assertThrows(IllegalArgumentException::class.java) { Quantity(-1) }
        assertEquals(1, Quantity(1).value)
    }

    @Test
    fun quantityAdditionAcceptsTheMaximumAndRejectsOverflow() {
        val nearLimit = Quantity(Int.MAX_VALUE - 1)

        assertEquals(Quantity(Int.MAX_VALUE), nearLimit.plusOrNull(Quantity(1)))
        assertNull(nearLimit.plusOrNull(Quantity(2)))
        assertNull(Quantity(Int.MAX_VALUE).plusOrNull(Quantity(1)))
    }

    @Test
    fun invalidQuantitiesAreRejectedBeforeCallingTheRepository() {
        val operations = InventoryOperations(NoCallsRepository)

        runImmediately {
            for (quantity in listOf(0, -1, Int.MIN_VALUE)) {
                assertEquals(
                    InventoryResult.InvalidQuantity,
                    operations.create("Charizard", details, key.condition, quantity)
                )
                assertEquals(InventoryResult.InvalidQuantity, operations.add(key, quantity))
                assertEquals(InventoryResult.InvalidQuantity, operations.setQuantity(key, quantity))
            }
        }
    }

    @Test
    fun operationsForwardExactKeysAndPreserveRepositoryOutcomes() {
        val destination = HoldingKey(key.printingId, Condition.LP)
        val collision = InventoryResult.Collision(InventoryHolding(destination, Quantity(4)))
        val added = InventoryResult.Saved(InventoryHolding(key, Quantity(5)))
        val replaced = InventoryResult.Saved(InventoryHolding(key, Quantity(1)))
        val repository = object : InventoryRepository by NoCallsRepository {
            override suspend fun add(key: HoldingKey, quantity: Quantity): InventoryResult {
                assertEquals(this@InventoryTest.key, key)
                return when (quantity.value) {
                    3 -> added
                    Int.MAX_VALUE -> InventoryResult.Overflow
                    else -> error("Unexpected add quantity")
                }
            }

            override suspend fun setQuantity(key: HoldingKey, quantity: Quantity): InventoryResult {
                assertEquals(replaced.holding, InventoryHolding(key, quantity))
                return replaced
            }

            override suspend fun editIdentity(
                source: HoldingKey,
                destination: IdentityDestination
            ): InventoryResult {
                assertEquals(key, source)
                assertEquals(IdentityDestination.Existing(collision.destination.key), destination)
                return collision
            }

            override suspend fun delete(key: HoldingKey): InventoryResult {
                assertEquals(this@InventoryTest.key, key)
                return InventoryResult.Deleted
            }
        }
        val operations = InventoryOperations(repository)

        runImmediately {
            assertEquals(added, operations.add(key, 3))
            assertEquals(InventoryResult.Overflow, operations.add(key, Int.MAX_VALUE))
            assertEquals(replaced, operations.setQuantity(key, 1))
            assertEquals(
                collision,
                operations.editIdentity(key, IdentityDestination.Existing(destination))
            )
            assertEquals(InventoryResult.Deleted, operations.delete(key))
        }
    }

    // The repository double never suspends; keep the test independent of coroutine libraries.
    private fun runImmediately(block: suspend () -> Unit) {
        var outcome: Result<Unit>? = null
        block.startCoroutine(object : Continuation<Unit> {
            override val context = EmptyCoroutineContext

            override fun resumeWith(result: Result<Unit>) {
                outcome = result
            }
        })
        checkNotNull(outcome) {
            "Expected the operation to complete without suspending"
        }.getOrThrow()
    }

    private object NoCallsRepository : InventoryRepository {
        override suspend fun create(
            cardName: String,
            details: PrintingDetails,
            condition: Condition,
            quantity: Quantity
        ): InventoryResult = unexpected("create")

        override suspend fun add(key: HoldingKey, quantity: Quantity): InventoryResult =
            unexpected("add")

        override suspend fun read(): List<OwnedPrinting> = unexpected("read")

        override suspend fun setQuantity(key: HoldingKey, quantity: Quantity): InventoryResult =
            unexpected("setQuantity")

        override suspend fun editIdentity(
            source: HoldingKey,
            destination: IdentityDestination
        ): InventoryResult = unexpected("editIdentity")

        override suspend fun delete(key: HoldingKey): InventoryResult = unexpected("delete")

        private fun unexpected(operation: String): Nothing =
            throw AssertionError("Invalid input reached InventoryRepository.$operation")
    }
}
