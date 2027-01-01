package io.github.ptsinganos.pokeinventory

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dagger.hilt.EntryPoints
import io.github.ptsinganos.pokeinventory.domain.CollectionLayout
import io.github.ptsinganos.pokeinventory.domain.Condition
import io.github.ptsinganos.pokeinventory.domain.DeletionUndo
import io.github.ptsinganos.pokeinventory.domain.EntryPreferences
import io.github.ptsinganos.pokeinventory.domain.InventoryResult
import io.github.ptsinganos.pokeinventory.domain.Language
import io.github.ptsinganos.pokeinventory.domain.PrintingDetails
import io.github.ptsinganos.pokeinventory.domain.Variant
import io.github.ptsinganos.pokeinventory.domain.Verification
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Run write and read separately, on a disposable install with networking disabled. */
@RunWith(AndroidJUnit4::class)
class InventoryRestartTest {
    @Test
    fun persistAcrossProcessRestart() = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        val stage = args.getString("restartStage")
        val fixture = args.getString("restartFixture")
        assumeTrue((stage == "write" || stage == "read") && !fixture.isNullOrBlank())
        val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        val entryPoint = EntryPoints.get(context, InventoryTestEntryPoint::class.java)
        val inventory = entryPoint.inventoryOperations()
        val preferences = entryPoint.preferencesRepository()
        val layouts = entryPoint.layoutRepository()
        val pair = EntryPreferences(Language.JAPANESE, Condition.LP)
        val details =
            PrintingDetails("Restart Test", "1", pair.language, setOf(Variant.HOLO, Variant.PROMO))

        if (stage == "write") {
            val created = inventory.create(
                requireNotNull(fixture),
                details,
                pair.condition,
                7
            ) as InventoryResult.Saved
            val deleted = created.holding.key.copy(condition = Condition.DMG)
            check(inventory.add(deleted, 2) is InventoryResult.Saved)
            check(entryPoint.deletionUndo().delete(deleted) is DeletionUndo.Deletion.Offered)
            val previousPair = EntryPreferences(Language.ENGLISH, Condition.NM)
            preferences.save(previousPair)
            assertEquals(previousPair, preferences.read())
            preferences.save(pair)
            layouts.save(CollectionLayout.GRID)
        }

        val record = inventory.read().single { it.card.name == fixture }
        assertEquals(pair, preferences.read())
        assertEquals(CollectionLayout.GRID, layouts.read())
        assertEquals(record.card.id, record.printing.cardId)
        assertEquals(record.printing.id, record.holding.key.printingId)
        assertEquals(pair.condition, record.holding.key.condition)
        assertEquals(details, record.printing.details)
        assertEquals(Verification.PENDING, record.printing.verification)
        assertEquals(7, record.holding.quantity.value)
    }
}
