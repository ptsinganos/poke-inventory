package io.github.ptsinganos.pokeinventory.data.inventory

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.ptsinganos.pokeinventory.database.InventoryDatabase
import io.github.ptsinganos.pokeinventory.domain.Condition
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
        assertEquals(newDetails, after.getValue(moved).printing.details)
        assertEquals(Verification.PENDING, after.getValue(moved).printing.verification)

        val hp = HoldingKey(nm.printingId, Condition.HP)
        assertEquals(hp, saved(operations.editIdentity(lp, IdentityDestination.Existing(hp))))
        assertEquals(mapOf(hp to 2, moved to 4), quantities())
    }

    @Test
    fun failedHoldingInsertRollsBackCardAndPrinting() = runBlocking(Dispatchers.IO) {
        val sqlite = database.openHelper.writableDatabase
        val tables = listOf("cards", "printings", "holdings")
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
    fun fileBackedInventoryAndPreferencePairSurviveReopen() = runBlocking {
        val name = "inventory-test-${UUID.randomUUID()}.db"
        fun builder() = Room.databaseBuilder(context, InventoryDatabase::class.java, name).build()
        val first = builder()
        try {
            val inventory = RoomInventoryRepository(first)
            val preferences = RoomEntryPreferencesRepository(first)
            assertNull(preferences.read())
            val pair = EntryPreferences(Language.JAPANESE, Condition.DMG)
            preferences.save(EntryPreferences(Language.ENGLISH, Condition.NM))
            preferences.save(pair)
            saved(InventoryOperations(inventory).create("Charizard", details, Condition.NM, 3))
            val records = inventory.read()
            first.close()

            val reopened = builder()
            try {
                assertEquals(records, RoomInventoryRepository(reopened).read())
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
}
