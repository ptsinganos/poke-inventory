package io.github.ptsinganos.pokeinventory

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import dagger.hilt.EntryPoints
import io.github.ptsinganos.pokeinventory.data.inventory.RoomCollectionLayoutRepository
import io.github.ptsinganos.pokeinventory.data.inventory.RoomEntryPreferencesRepository
import io.github.ptsinganos.pokeinventory.data.inventory.RoomInventoryRepository
import io.github.ptsinganos.pokeinventory.database.InventoryDatabase
import io.github.ptsinganos.pokeinventory.domain.CollectionLayout
import io.github.ptsinganos.pokeinventory.domain.Condition
import io.github.ptsinganos.pokeinventory.domain.DeletionUndo
import io.github.ptsinganos.pokeinventory.domain.HoldingKey
import io.github.ptsinganos.pokeinventory.domain.InventoryOperations
import io.github.ptsinganos.pokeinventory.domain.InventoryRepository
import io.github.ptsinganos.pokeinventory.domain.InventoryResult
import io.github.ptsinganos.pokeinventory.domain.Language
import io.github.ptsinganos.pokeinventory.domain.PrintingDetails
import io.github.ptsinganos.pokeinventory.domain.PrintingId
import io.github.ptsinganos.pokeinventory.domain.Variant
import io.github.ptsinganos.pokeinventory.feature.collection.CollectionRoute
import io.github.ptsinganos.pokeinventory.feature.collection.CollectionViewModel
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CollectionBrowsingJourneyTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()
    private val token = UUID.randomUUID().toString().take(8)
    private val alpha = "Alpha $token"
    private val zeta = "Zeta $token"
    private val retired = "Retired $token"
    private val bindings by lazy {
        EntryPoints.get(compose.activity.applicationContext, InventoryTestEntryPoint::class.java)
    }
    private val inventory get() = bindings.inventoryOperations()
    private val layout get() = bindings.layoutRepository()
    private val holdings get() = compose.onNodeWithTag("holdings")
    private val imageFiles = mutableListOf<File>()
    private var previousLayout: CollectionLayout? = null

    @After
    fun removeFixtures() = runBlocking {
        inventory.read().filter { it.card.name in setOf(alpha, zeta, retired) }
            .forEach { inventory.delete(it.holding.key) }
        imageFiles.forEach { it.delete() }
        previousLayout?.let { layout.save(it) }
        Unit
    }

    @Test
    fun browseOwnedHoldingsWithStableTotalsAndLocalImages() {
        val baseline = runBlocking {
            previousLayout = layout.read()
            layout.save(CollectionLayout.LIST)
            inventory.read()
        }
        compose.activityRule.scenario.recreate()
        if (baseline.isEmpty()) awaitText("Your collection is empty.")
        val baselinePrintings = baseline.map { it.printing.id }.distinct().size
        val baselineCards = baseline.sumOf { it.holding.quantity.value.toLong() }
        val alphaSet = "Sky $token"
        val zetaSet = "Ocean $token"
        val alphaKey = runBlocking {
            val first =
                create(alpha, alphaSet, Language.JAPANESE, 2, setOf(Variant.HOLO, Variant.PROMO))
            check(inventory.add(first.copy(condition = Condition.LP), 3) is InventoryResult.Saved)
            val second = create(zeta, zetaSet, Language.ENGLISH, 9)
            val removed = create(retired, zetaSet, Language.JAPANESE, 4)
            inventory.delete(removed)
            imageFile(second.printingId).writeText("Unreadable image")
            first
        }
        // Search first to make the fixture independent of other holdings on the test device.
        awaitText("${baselinePrintings + 2} unique printings")
        assertTotals(baselinePrintings + 2, baselineCards + 14)
        val bitmap = Bitmap.createBitmap(16, 24, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.BLUE)
        try {
            imageFile(alphaKey.printingId).outputStream().use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally {
            bitmap.recycle()
        }
        search(retired)
        awaitText("No holdings match your search and filters.")
        search("  ${token.uppercase()}  ")
        click("Sort: Name A–Z")
        click("Highest quantity")
        holdings.performScrollToIndex(1)
        compose.onNodeWithText(zeta).assertIsDisplayed()
        assertDetail(zeta, hasText("No image available"))
        assertDetail(zeta, hasText("Quantity: 9"))
        runBlocking {
            val zetaKey = inventory.read().single { it.card.name == zeta }.holding.key
            inventory.setQuantity(zetaKey, 10)
        }
        holdings.performScrollToIndex(0)
        awaitText("${baselineCards + 15} physical cards")
        click("Filters")
        chooseFilter("Language: Any", "Japanese")
        chooseFilter("Variant: Any", "Promo")
        chooseFilter("Condition: Any", "Lightly Played (LP)")
        click("Done")
        holdings.performScrollToIndex(1)
        assertDetail(alpha, hasText("Condition: Lightly Played (LP)"))
        assertDetail(alpha, hasText("Variants: Holo, Promo"))
        assertDetail(alpha, hasText("Verification: Pending (provisional)"))
        assertDetail(alpha, hasContentDescription("Card image for $alpha"))
        holdings.performScrollToIndex(0)
        assertTotals(baselinePrintings + 2, baselineCards + 15)
        click("Filters (3 active)")
        chooseFilter("Set: Any", zetaSet)
        click("Done")
        holdings.performScrollToNode(hasText("No holdings match your search and filters."))
        compose.onNodeWithText("No holdings match your search and filters.").assertIsDisplayed()
        holdings.performScrollToNode(hasText("Clear search and filters"))
        click("Clear search and filters")
        holdings.performScrollToIndex(0)
        search(alphaSet)
        click("Grid layout")
        compose.onNodeWithTag("collection-grid").assertIsSelected()
        assertDetail(alpha, hasText("Language: Japanese"), condition = "Near Mint (NM)")
        assertDetail(alpha, hasText("$alphaSet · #123"), condition = "Near Mint (NM)")
        compose.waitUntil(5_000) { runBlocking { layout.read() == CollectionLayout.GRID } }
        compose.activityRule.scenario.recreate()
        holdings.performScrollToIndex(0)
        compose.onNodeWithTag("collection-grid").assertIsSelected()
    }

    @Test
    fun selectedSetRemainsVisibleAfterLastHoldingIsDeletedAndUndone() {
        val selectedSet = "Sky $token"
        runBlocking {
            create(alpha, selectedSet, Language.ENGLISH, 1)
            create(zeta, "Ocean $token", Language.ENGLISH, 1)
        }
        awaitText("Filters")
        search(token)
        click("Filters")
        chooseFilter("Set: Any", selectedSet)
        click("Done")
        val delete = hasContentDescription("Delete $alpha, Near Mint (NM)")
        scrollTo(delete)
        compose.onNode(delete).performClick()
        compose.onNode(hasText("Delete") and hasAnyAncestor(isDialog())).performClick()

        scrollTo(hasText("No holdings match your search and filters."))
        holdings.performScrollToIndex(0)
        click("Filters (1 active)")
        click("Set: $selectedSet")
        compose.onNodeWithText(selectedSet).assertIsSelected()
        click(selectedSet)
        click("Done")

        val undo = hasContentDescription("Undo deletion of $alpha, Near Mint (NM)")
        compose.onNode(undo).performClick()
        scrollTo(hasText(alpha))
        compose.onNodeWithText(alpha).assertIsDisplayed()
        compose.onNodeWithText(zeta).assertDoesNotExist()
    }

    @Test
    fun missingImagePlaceholderKeepsHoldingDetailsAccessible() {
        runBlocking { create(alpha, "Unillustrated", Language.ENGLISH, 1) }
        awaitText("Filters")
        search(alpha)
        assertDetail(alpha, hasText("No image available"))
        assertDetail(alpha, hasContentDescription("Edit $alpha, Near Mint (NM)"))
    }

    @Test
    fun loadingRemainsDistinctFromAnEmptyCollection() {
        val database = Room.inMemoryDatabaseBuilder(
            compose.activity.applicationContext,
            InventoryDatabase::class.java
        ).build()
        val roomInventory = RoomInventoryRepository(database)
        val allowRead = CompletableDeferred<Unit>()
        val gatedInventory = object : InventoryRepository by roomInventory {
            override fun observe() = flow {
                allowRead.await()
                emitAll(roomInventory.observe())
            }
        }
        val store = ViewModelStore()
        try {
            compose.activityRule.scenario.onActivity { activity ->
                val factory = viewModelFactory {
                    initializer {
                        CollectionViewModel(
                            InventoryOperations(gatedInventory),
                            RoomEntryPreferencesRepository(database),
                            DeletionUndo(gatedInventory) { 0L },
                            RoomCollectionLayoutRepository(database)
                        )
                    }
                }
                val viewModel = ViewModelProvider.create(store, factory)[CollectionViewModel::class]
                activity.setContent {
                    MaterialTheme { CollectionRoute(viewModel) }
                }
            }
            compose.onNodeWithText("Loading collection…").assertIsDisplayed()
            compose.onNodeWithText("Your collection is empty.").assertDoesNotExist()
            allowRead.complete(Unit)
            scrollTo(hasText("Your collection is empty."))
            compose.onNodeWithText("Your collection is empty.").assertIsDisplayed()
            compose.onNodeWithText("Loading collection…").assertDoesNotExist()
        } finally {
            compose.runOnIdle { store.clear() }
            database.close()
        }
    }

    private suspend fun create(
        name: String,
        set: String,
        language: Language,
        quantity: Int,
        variants: Set<Variant> = emptySet()
    ): HoldingKey = (
        inventory.create(
            name,
            PrintingDetails(set, "123", language, variants),
            Condition.NM,
            quantity
        ) as InventoryResult.Saved
        ).holding.key

    private fun imageFile(id: PrintingId): File {
        val directory = File(compose.activity.filesDir, "printing-images")
        directory.mkdirs()
        return File(directory, "${Uri.encode(id.value)}.image").also { imageFiles.add(it) }
    }

    private fun chooseFilter(control: String, option: String) {
        click(control)
        click(option)
    }

    private fun click(text: String) {
        compose.onNodeWithText(text).performClick()
    }

    private fun search(value: String) {
        holdings.performScrollToIndex(0)
        compose.onNodeWithTag("collection-search").performTextReplacement(value)
    }

    private fun assertTotals(printings: Int, cards: Long) {
        compose.onNodeWithText("$printings unique printings").assertIsDisplayed()
        compose.onNodeWithText("$cards physical cards").assertIsDisplayed()
    }

    private fun assertDetail(name: String, detail: SemanticsMatcher, condition: String? = null) {
        val row = hasTestTag("holding-row") and hasAnyDescendant(hasText(name))
        val matchingRow = if (condition == null) {
            row
        } else {
            row and hasAnyDescendant(hasText("Condition: $condition"))
        }
        val target = detail and hasAnyAncestor(matchingRow)
        scrollTo(target)
        compose.onNode(target).assertIsDisplayed()
    }

    private fun scrollTo(target: SemanticsMatcher) {
        // The Room query or image decode may still be running.
        compose.waitUntil(5_000) {
            try {
                holdings.performScrollToNode(target)
                true
            } catch (_: AssertionError) {
                false
            }
        }
    }

    private fun awaitText(text: String) {
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
