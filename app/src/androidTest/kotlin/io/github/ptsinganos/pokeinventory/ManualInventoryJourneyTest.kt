package io.github.ptsinganos.pokeinventory

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.SystemClock
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import dagger.hilt.EntryPoints
import io.github.ptsinganos.pokeinventory.domain.Condition
import io.github.ptsinganos.pokeinventory.domain.EntryPreferences
import io.github.ptsinganos.pokeinventory.domain.Language
import io.github.ptsinganos.pokeinventory.domain.PrintingDetails
import io.github.ptsinganos.pokeinventory.domain.Variant
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ManualInventoryJourneyTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()
    private val name = "Manual test ${UUID.randomUUID().toString().take(8)}"
    private val bindings by lazy {
        EntryPoints.get(compose.activity.applicationContext, InventoryTestEntryPoint::class.java)
    }

    @Before
    fun setRememberedDefaults() = runBlocking {
        bindings.preferencesRepository().save(EntryPreferences(Language.ENGLISH, Condition.NM))
    }

    @After
    fun removeFixtureHoldings() = runBlocking {
        val inventory = bindings.inventoryOperations()
        inventory.read().filter {
            it.card.name == name
        }.forEach { inventory.delete(it.holding.key) }
    }

    @Test
    fun createEditCancelDeletionAndUndoAcrossRecreation() {
        compose.onNodeWithText("Add holding").performClick()
        type("name", name)
        type("set", "Base Set")
        type("number", "4")
        compose.onNodeWithText("English").performScrollTo().assertIsSelected()
        clickInForm("Japanese")
        clickInForm("Holo")
        clickInForm("First Edition")
        compose.onNodeWithText("Near Mint (NM)").performScrollTo().assertIsSelected()
        clickInForm("Lightly Played (LP)")
        clickInForm("Save holding")
        awaitRow(2_000)
        assertFixtureDisplays("Verification: Pending (provisional)")

        clickRowAction("Edit $name, Lightly Played (LP)")
        type("quantity", "5")
        clickInForm("Save quantity")
        awaitRow(2_000)
        assertEquals(5, fixtureQuantity())

        val delete = "Delete $name, Lightly Played (LP)"
        clickRowAction(delete)
        clickInDialog("Cancel")
        assertEquals(5, fixtureQuantity())

        clickRowAction(delete)
        clickInDialog("Delete")
        val undo = "Undo deletion of $name, Lightly Played (LP)"
        compose.waitUntil(2_000) {
            compose.onAllNodes(hasContentDescription(undo)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.activityRule.scenario.recreate()
        compose.onNodeWithContentDescription(undo).performClick()
        awaitRow(2_000)
        assertFixtureDisplays("Quantity: 5")
        runBlocking {
            val row = bindings.inventoryOperations().read().single { it.card.name == name }
            assertEquals(Language.JAPANESE, row.printing.details.language)
            assertEquals(setOf(Variant.HOLO, Variant.FIRST_EDITION), row.printing.details.variants)
            assertEquals(Condition.LP, row.holding.key.condition)
        }
    }

    @Test
    fun mergePreviewCancelsWithoutChangesAndSavesOnlyThePersistedTotal() {
        val inventory = bindings.inventoryOperations()
        compose.onNodeWithText("Add holding").performClick()
        type("name", name)
        type("set", "Base Set")
        type("number", "4")
        type("quantity", "2")
        clickInForm("Save holding")
        awaitRow(2_000)

        compose.onNodeWithText("Add holding").performClick()
        clickInForm("Choose a local printing")
        compose.onNode(isDialog()).assertExists()
        compose.onNodeWithTag("printing-picker").performScrollToNode(hasText(name))
        clickInDialog(name)
        type("quantity", "3")
        clickInForm("Lightly Played (LP)")
        clickInForm("Add copies to selected printing")
        awaitRow(2_000)

        clickRowAction("Edit $name, Near Mint (NM)")
        type("quantity", "500")
        clickInForm("Lightly Played (LP)")
        clickInForm("Save printing and condition")
        awaitText("Saved copies: 2 + 3. Resulting quantity: 5.")
        clickInDialog("Cancel")
        runBlocking {
            assertEquals(
                listOf(2, 3),
                inventory.read().filter { it.card.name == name }
                    .map { it.holding.quantity.value }.sorted()
            )
        }
        clickInForm("Save printing and condition")
        awaitText("Saved copies: 2 + 3. Resulting quantity: 5.")
        runBlocking {
            val destination = inventory.read().single {
                it.card.name == name && it.holding.key.condition == Condition.LP
            }
            inventory.setQuantity(destination.holding.key, 4)
        }
        clickInDialog("Confirm merge")
        awaitText("Saved copies: 2 + 4. Resulting quantity: 6.")
        runBlocking {
            assertEquals(
                listOf(2, 4),
                inventory.read().filter {
                    it.card.name == name
                }.map { it.holding.quantity.value }.sorted()
            )
        }
        clickInDialog("Confirm merge")
        awaitRow(2_000)
        assertEquals(6, fixtureQuantity())
    }

    @Test
    fun undoExpiresAtTheOriginalDeadlineAfterRotation() {
        runBlocking {
            bindings.inventoryOperations().create(
                name,
                PrintingDetails("Base Set", "4", Language.ENGLISH, emptySet()),
                Condition.NM,
                2
            )
        }
        awaitRow(2_000)
        clickRowAction("Delete $name, Near Mint (NM)")
        clickInDialog("Delete")
        val undo = hasContentDescription("Undo deletion of $name, Near Mint (NM)")
        compose.waitUntil(2_000) { compose.onAllNodes(undo).fetchSemanticsNodes().isNotEmpty() }
        val observed = SystemClock.elapsedRealtime()
        compose.waitUntil(6_000) { SystemClock.elapsedRealtime() >= observed + 4_000 }
        compose.activityRule.scenario.onActivity {
            it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
        compose.waitUntil(2_000) {
            compose.activity.resources.configuration.orientation ==
                Configuration.ORIENTATION_LANDSCAPE
        }
        compose.onNode(undo).assertIsDisplayed()
        compose.waitUntil(7_500) { compose.onAllNodes(undo).fetchSemanticsNodes().isEmpty() }
        check(SystemClock.elapsedRealtime() < observed + 12_000)
        runBlocking {
            check(bindings.inventoryOperations().read().none { it.card.name == name })
        }
    }

    private fun type(tag: String, value: String) {
        compose.onNodeWithTag(tag).performScrollTo().performTextReplacement(value)
    }

    private fun clickInForm(text: String) {
        compose.onNodeWithText(text).performScrollTo().performClick()
    }

    private fun clickInDialog(text: String) {
        val action = hasText(text) and hasAnyAncestor(isDialog())
        compose.waitUntil(2_000) { compose.onAllNodes(action).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(action).performClick()
    }

    private fun awaitText(text: String) {
        compose.waitUntil(2_000) {
            compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun assertFixtureDisplays(text: String) {
        val row = hasTestTag("holding-row") and hasAnyDescendant(hasText(name))
        val value = hasText(text) and hasAnyAncestor(row)
        scrollToHolding(value)
        compose.onNode(value).assertIsDisplayed()
    }

    private fun clickRowAction(description: String) {
        scrollToHolding(hasContentDescription(description))
        compose.onNodeWithContentDescription(description).performClick()
    }

    private fun awaitRow(timeout: Long) {
        compose.waitUntil(timeout) {
            compose.onAllNodes(hasText("Collection")).fetchSemanticsNodes().isNotEmpty() &&
                runBlocking { bindings.inventoryOperations().read().any { it.card.name == name } }
        }
        scrollToHolding(hasText(name))
    }

    private fun scrollToHolding(target: androidx.compose.ui.test.SemanticsMatcher) {
        compose.waitUntil(2_000) {
            try {
                compose.onNodeWithTag("holdings").performScrollToNode(target)
                true
            } catch (_: AssertionError) {
                false
            }
        }
    }

    private fun fixtureQuantity(): Int = runBlocking {
        bindings.inventoryOperations().read().single { it.card.name == name }.holding.quantity.value
    }
}
