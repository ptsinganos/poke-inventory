package io.github.ptsinganos.pokeinventory

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dagger.hilt.EntryPoints
import io.github.ptsinganos.pokeinventory.domain.Condition
import io.github.ptsinganos.pokeinventory.domain.InventoryResult
import io.github.ptsinganos.pokeinventory.domain.Language
import io.github.ptsinganos.pokeinventory.domain.PrintingDetails
import io.github.ptsinganos.pokeinventory.domain.Variant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Opt-in fixture for manual scrolling and typing checks on a disposable test install. */
@RunWith(AndroidJUnit4::class)
class CollectionSeedTest {
    @Test
    fun seedCollection() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("seedCollection") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        val inventory = EntryPoints.get(
            context,
            InventoryTestEntryPoint::class.java
        ).inventoryOperations()
        check(inventory.read().isEmpty()) { "Seed only a fresh, disposable test install" }
        repeat(400) { index ->
            val name = if (index % 3 == 0) "ピカチュウ" else "Pikachu"
            val result = inventory.create(
                "$name ${index + 1}",
                PrintingDetails(
                    "Set ${index % 12 + 1}",
                    "${index + 1}/400",
                    if (index % 3 == 0) Language.JAPANESE else Language.ENGLISH,
                    if (index % 2 ==
                        0
                    ) {
                        setOf(Variant.HOLO, Variant.PROMO)
                    } else {
                        setOf(Variant.NORMAL)
                    }
                ),
                Condition.NM,
                index % 5 + 1
            ) as InventoryResult.Saved
            if (index % 4 == 0) {
                check(
                    inventory.add(result.holding.key.copy(condition = Condition.LP), 1)
                        is InventoryResult.Saved
                )
            }
        }
        assertEquals(500, inventory.read().size)
    }
}
