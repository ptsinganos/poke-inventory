package io.github.ptsinganos.pokeinventory.data.inventory

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.ptsinganos.pokeinventory.database.InventoryDatabase
import io.github.ptsinganos.pokeinventory.domain.CollectionLayout
import io.github.ptsinganos.pokeinventory.domain.Condition
import io.github.ptsinganos.pokeinventory.domain.DeletionUndo
import io.github.ptsinganos.pokeinventory.domain.EntryPreferences
import io.github.ptsinganos.pokeinventory.domain.HoldingKey
import io.github.ptsinganos.pokeinventory.domain.IdentityDestination
import io.github.ptsinganos.pokeinventory.domain.InventoryOperations
import io.github.ptsinganos.pokeinventory.domain.InventoryResult
import io.github.ptsinganos.pokeinventory.domain.Language
import io.github.ptsinganos.pokeinventory.domain.PrintingDetails
import io.github.ptsinganos.pokeinventory.domain.Variant
import io.github.ptsinganos.pokeinventory.domain.Verification
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomInventoryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val details =
        PrintingDetails("Base", "4", Language.ENGLISH, setOf(Variant.HOLO, Variant.UNLIMITED))
    private lateinit var database: InventoryDatabase
    private lateinit var operations: InventoryOperations

    @Before
    fun open() {
        database = Room.inMemoryDatabaseBuilder(context, InventoryDatabase::class.java).build()
        operations = InventoryOperations(RoomInventoryRepository(database))
    }

    @After
    fun close() {
        database.close()
    }

    @Test
    fun concurrentAddsAndTargetedUpdatesPreserveOtherHoldings() = runBlocking {
        val nm = saved(operations.create("Charizard", details, Condition.NM, 1))
        val lp = HoldingKey(nm.printingId, Condition.LP)
        saved(operations.add(lp, 2))
        val japanese =
            saved(
                operations.create(
                    "Charizard",
                    details.copy(language = Language.JAPANESE),
                    Condition.NM,
                    3
                )
            )
        val promo =
            saved(
                operations.create(
                    "Charizard",
                    details.copy(variants = setOf(Variant.PROMO)),
                    Condition.NM,
                    4
                )
            )
        val sameText = saved(operations.create("Charizard", details, Condition.NM, 5))
        assertNotEquals(nm.printingId, sameText.printingId)

        List(20) { async(Dispatchers.Default) { saved(operations.add(nm, 2)) } }.awaitAll()
        assertEquals(
            mapOf(nm to 41, lp to 2, japanese to 3, promo to 4, sameText to 5),
            quantities()
        )
        saved(operations.setQuantity(nm, Int.MAX_VALUE))
        assertEquals(InventoryResult.Overflow, operations.add(nm, 1))
        assertEquals(InventoryResult.InvalidQuantity, operations.setQuantity(lp, 0))
        assertEquals(
            mapOf(nm to Int.MAX_VALUE, lp to 2, japanese to 3, promo to 4, sameText to 5),
            quantities()
        )

        assertEquals(InventoryResult.Deleted, operations.delete(nm))
        assertEquals(InventoryResult.MissingHolding, operations.delete(nm))
        assertEquals(mapOf(lp to 2, japanese to 3, promo to 4, sameText to 5), quantities())
    }

    @Test
    fun collisionDoesNotWriteAndNewPrintingEditMovesOnlySelectedHolding() = runBlocking {
        val nm = saved(operations.create("Charizard", details, Condition.NM, 4))
        val lp = HoldingKey(nm.printingId, Condition.LP)
        val lpResult = operations.add(lp, 2) as InventoryResult.Saved
        val before = operations.read().associateBy { it.holding.key }

        assertEquals(
            InventoryResult.Collision(before.getValue(nm).holding),
            operations.editIdentity(nm, IdentityDestination.Existing(nm))
        )
        assertEquals(
            InventoryResult.Collision(lpResult.holding),
            operations.editIdentity(nm, IdentityDestination.Existing(lp))
        )
        assertEquals(before, operations.read().associateBy { it.holding.key })

        val newDetails = details.copy(language = Language.JAPANESE, variants = setOf(Variant.PROMO))
        val moved =
            saved(
                operations.editIdentity(
                    nm,
                    IdentityDestination.NewPrinting(newDetails, Condition.MP)
                )
            )
        assertNotEquals(nm.printingId, moved.printingId)
        assertEquals(mapOf(lp to 2, moved to 4), quantities())
        val after = operations.read().associateBy { it.holding.key }
        assertEquals(before[lp], after[lp])
        assertEquals(before.getValue(nm).card, after.getValue(moved).card)
        assertEquals(
            before.getValue(nm).holding.createdAtEpochMillis,
            after.getValue(moved).holding.createdAtEpochMillis
        )
        assertEquals(newDetails, after.getValue(moved).printing.details)
        assertEquals(Verification.PENDING, after.getValue(moved).printing.verification)

        val hp = HoldingKey(nm.printingId, Condition.HP)
        assertEquals(hp, saved(operations.editIdentity(lp, IdentityDestination.Existing(hp))))
        assertEquals(mapOf(hp to 2, moved to 4), quantities())
    }

    @Test
    fun failedHoldingInsertRollsBackCardAndPrinting() = runBlocking(Dispatchers.IO) {
        val sqlite = database.openHelper.writableDatabase
        val tables = listOf("cards", "printings", "holdings", "preferences")
        val counts = tables.associateWith { table ->
            sqlite.query("SELECT COUNT(*) FROM `$table`").use { cursor ->
                cursor.moveToFirst()
                cursor.getInt(0)
            }
        }
        sqlite.execSQL(
            """CREATE TRIGGER reject_holding BEFORE INSERT ON holdings BEGIN
               SELECT RAISE(ABORT, 'test insert failure'); END"""
        )
        try {
            operations.create("Charizard", details, Condition.NM, 2)
            fail("Expected the test trigger to abort the write")
        } catch (_: SQLiteConstraintException) {
            for ((table, count) in counts) {
                sqlite.query("SELECT COUNT(*) FROM `$table`").use { cursor ->
                    cursor.moveToFirst()
                    assertEquals(count, cursor.getInt(0))
                }
            }
        }
    }

    @Test
    fun mergeRequiresCurrentConfirmationAndUsesOnlyPersistedQuantities() = runBlocking {
        val source = saved(operations.create("Charizard", details, Condition.NM, 4))
        val destination = source.copy(condition = Condition.LP)
        saved(operations.addManual(destination, 2))
        val createdAt = checkNotNull(
            operations.read().single {
                it.holding.key == destination
            }.holding.createdAtEpochMillis
        )
        val initial = quantities()

        val collision = operations.editIdentity(source, IdentityDestination.Existing(destination))
        assertEquals(destination, (collision as InventoryResult.Collision).destination.key)
        val unconfirmed = preview(source, destination)
        assertEquals(6, unconfirmed.total.value)
        assertEquals(initial, quantities()) // Dismissing a read-only proposal needs no write.

        val edited = operations.setQuantity(destination, 3) as InventoryResult.Saved
        assertEquals(createdAt, edited.holding.createdAtEpochMillis)
        assertEquals(InventoryResult.StaleMerge, operations.confirmMerge(unconfirmed))
        assertEquals(mapOf(source to 4, destination to 3), quantities())

        val fresh = preview(source, destination)
        assertEquals(7, fresh.total.value)
        val merged = operations.confirmMerge(fresh) as InventoryResult.Saved
        assertEquals(destination, merged.holding.key)
        assertEquals(createdAt, merged.holding.createdAtEpochMillis)
        assertEquals(createdAt, operations.read().single().holding.createdAtEpochMillis)
        assertEquals(mapOf(destination to 7), quantities())
    }

    @Test
    fun overflowAndFailedMergeDeleteLeaveBothRowsUnchanged() = runBlocking(Dispatchers.IO) {
        val source = saved(operations.create("Charizard", details, Condition.NM, Int.MAX_VALUE))
        val destination = source.copy(condition = Condition.LP)
        saved(operations.add(destination, 1))
        assertEquals(InventoryResult.Overflow, operations.previewMerge(source, destination))
        assertEquals(mapOf(source to Int.MAX_VALUE, destination to 1), quantities())

        saved(operations.setQuantity(source, 4))
        val proposal = preview(source, destination)
        database.openHelper.writableDatabase.execSQL(
            """CREATE TRIGGER reject_merge_delete BEFORE DELETE ON holdings BEGIN
               SELECT RAISE(ABORT, 'test delete failure'); END"""
        )
        try {
            operations.confirmMerge(proposal)
            fail("Expected deletion failure after destination update")
        } catch (_: SQLiteConstraintException) {
            assertEquals(mapOf(source to 4, destination to 1), quantities())
        }
    }

    @Test
    fun existingPrintingEditUsesExplicitCompatibleIdEvenWithoutOwnedCopies() = runBlocking {
        val source = saved(operations.create("Charizard", details, Condition.NM, 4))
        val remaining = source.copy(condition = Condition.LP)
        saved(operations.add(remaining, 2))
        val targetDetails = details.copy(
            language = Language.JAPANESE,
            variants = setOf(Variant.PPS)
        )
        val compatible = saved(
            operations.editIdentity(
                source,
                IdentityDestination.NewPrinting(targetDetails, Condition.NM)
            )
        )
        operations.delete(compatible)
        val sameText = saved(operations.create("Charizard", targetDetails, Condition.MP, 9))

        assertEquals(
            InventoryResult.InvalidDetails,
            operations.editIdentity(remaining, IdentityDestination.Existing(sameText))
        )
        assertEquals(mapOf(remaining to 2, sameText to 9), quantities())
        assertEquals(
            targetDetails,
            operations.localPrintings().single {
                it.printing.id == compatible.printingId
            }.printing.details
        )
        assertEquals(
            compatible,
            saved(operations.editIdentity(remaining, IdentityDestination.Existing(compatible)))
        )
        assertEquals(mapOf(compatible to 2, sameText to 9), quantities())
    }

    @Test
    fun undoRestoresExactIdentityAndDoesNotReplaceAnOccupiedDestination() = runBlocking {
        val key = saved(operations.create("Charizard", details, Condition.NM, 4))
        val holding = operations.read().single().holding
        assertTrue(checkNotNull(holding.createdAtEpochMillis) > 0)
        val undo = DeletionUndo(RoomInventoryRepository(database)) { 0L }
        val original = (undo.delete(key) as DeletionUndo.Deletion.Offered).ticket
        assertEquals(emptyMap<HoldingKey, Int>(), quantities())
        assertEquals(key, saved(undo.restore(original)))
        assertEquals(holding, operations.read().single().holding)
        assertEquals(mapOf(key to 4), quantities())

        val occupied = (undo.delete(key) as DeletionUndo.Deletion.Offered).ticket
        saved(operations.add(key, 7))
        assertEquals(
            InventoryResult.Collision(operations.read().single().holding),
            undo.restore(occupied)
        )
        assertEquals(InventoryResult.UndoUnavailable, undo.restore(occupied))
        assertEquals(mapOf(key to 7), quantities())
    }

    @Test
    fun fileBackedInventoryAndPreferencePairSurviveReopen() = runBlocking {
        val name = "inventory-test-${UUID.randomUUID()}.db"
        fun builder() = Room.databaseBuilder(context, InventoryDatabase::class.java, name).build()
        val first = builder()
        try {
            val inventory = RoomInventoryRepository(first)
            val preferences = RoomEntryPreferencesRepository(first)
            val layouts = RoomCollectionLayoutRepository(first)
            assertNull(preferences.read())
            assertEquals(CollectionLayout.LIST, layouts.read())
            layouts.save(CollectionLayout.GRID)
            assertNull(preferences.read())
            val pair = EntryPreferences(Language.JAPANESE, Condition.DMG)
            preferences.save(EntryPreferences(Language.ENGLISH, Condition.NM))
            preferences.save(pair)
            assertEquals(CollectionLayout.GRID, layouts.read())
            val useCases = InventoryOperations(inventory)
            val retained = saved(useCases.create("Charizard", details, Condition.NM, 3))
            val deleted = retained.copy(condition = Condition.LP)
            saved(useCases.add(deleted, 2))
            val undo = DeletionUndo(inventory) { 0L }
            check(undo.delete(deleted) is DeletionUndo.Deletion.Offered)
            assertEquals(EntryPreferences(Language.ENGLISH, Condition.NM), preferences.read())
            preferences.save(pair)
            val records = inventory.read()
            first.close()

            val reopened = builder()
            try {
                val inventoryReopened = RoomInventoryRepository(reopened)
                assertEquals(records, inventoryReopened.read())
                assertEquals(retained, inventoryReopened.read().single().holding.key)
                assertEquals(
                    Verification.PENDING,
                    inventoryReopened.read().single().printing.verification
                )
                assertEquals(pair, RoomEntryPreferencesRepository(reopened).read())
                val reopenedLayouts = RoomCollectionLayoutRepository(reopened)
                assertEquals(CollectionLayout.GRID, reopenedLayouts.read())
                reopenedLayouts.save(CollectionLayout.LIST)
                assertEquals(CollectionLayout.LIST, RoomCollectionLayoutRepository(reopened).read())
                assertEquals(pair, RoomEntryPreferencesRepository(reopened).read())
            } finally {
                reopened.close()
            }
        } finally {
            first.close()
            context.deleteDatabase(name)
        }
        Unit
    }

    private suspend fun quantities() = operations.read().associate {
        it.holding.key to
            it.holding.quantity.value
    }

    private fun saved(result: InventoryResult): HoldingKey =
        (result as InventoryResult.Saved).holding.key

    private suspend fun preview(source: HoldingKey, destination: HoldingKey) =
        (operations.previewMerge(source, destination) as InventoryResult.MergeRequired).preview
}
