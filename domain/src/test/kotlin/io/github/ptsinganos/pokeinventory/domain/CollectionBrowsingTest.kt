package io.github.ptsinganos.pokeinventory.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class CollectionBrowsingTest {
    private val first = owned("a", "ピカチュウ", "Base", "025/102", Condition.NM, 4, 30L)
    private val second = owned("a", "ピカチュウ", "Base", "025/102", Condition.LP, 1, null)
    private val third = owned("b", "Abra", "Jungle", "016", Condition.NM, 6, 30L)
    private val browse = CollectionBrowsing(listOf(third, first, second))

    @Test
    fun searchesEachFieldAndTreatsBlankAsUnfiltered() {
        for (query in listOf(" ピカ ", " bAsE ", "25/10")) {
            assertEquals(setOf(first, second), browse.results(BrowseOptions(query)).toSet())
        }
        assertEquals(listOf(third), browse.results(BrowseOptions(" ABra ")))
        assertEquals(3, browse.results(BrowseOptions("  ")).size)
    }

    @Test
    fun combinesSearchAndFiltersAndRetainsCollectionTotals() {
        val options = BrowseOptions("025", "Base", Language.JAPANESE, Variant.HOLO, Condition.NM)
        assertEquals(listOf(first), browse.results(options))
        assertEquals(setOf(first, second), browse.results(BrowseOptions(set = "Base")).toSet())
        assertEquals(listOf(third), browse.results(BrowseOptions(language = Language.ENGLISH)))
        assertEquals(
            setOf(first, second),
            browse.results(BrowseOptions(variant = Variant.FIRST_EDITION)).toSet()
        )
        assertEquals(listOf(second), browse.results(BrowseOptions(condition = Condition.LP)))
        assertEquals(emptyList<OwnedPrinting>(), browse.results(options.copy(query = "Abra")))
        assertEquals(3, browse.results(BrowseOptions()).size)
        assertEquals(2, browse.uniquePrintings)
        assertEquals(11L, browse.physicalCards)
        assertEquals(listOf("Base", "Jungle"), browse.sets)
    }

    @Test
    fun sortsByRequestedOrderWithStableKeysAndUnknownDatesLast() {
        assertEquals(
            listOf(third, second, first),
            browse.results(BrowseOptions(sort = BrowseSort.NAME))
        )
        assertEquals(
            listOf(second, first, third),
            browse.results(BrowseOptions(sort = BrowseSort.SET))
        )
        assertEquals(
            listOf(third, first, second),
            browse.results(BrowseOptions(sort = BrowseSort.QUANTITY))
        )
        assertEquals(
            listOf(first, third, second),
            browse.results(BrowseOptions(sort = BrowseSort.RECENT))
        )
        val newer = third.copy(holding = third.holding.copy(createdAtEpochMillis = 50))
        assertEquals(
            listOf(newer, first, second),
            CollectionBrowsing(
                listOf(first, second, newer)
            ).results(BrowseOptions(sort = BrowseSort.RECENT))
        )
    }

    private fun owned(
        id: String,
        name: String,
        set: String,
        number: String,
        condition: Condition,
        quantity: Int,
        createdAt: Long?
    ): OwnedPrinting {
        val card = Card(CardId(id), name)
        val printing = Printing(
            PrintingId(id),
            card.id,
            PrintingDetails(
                set,
                number,
                if (id == "a") Language.JAPANESE else Language.ENGLISH,
                if (id == "a") setOf(Variant.HOLO, Variant.FIRST_EDITION) else setOf(Variant.NORMAL)
            )
        )
        return OwnedPrinting(
            card,
            printing,
            InventoryHolding(HoldingKey(printing.id, condition), Quantity(quantity), createdAt)
        )
    }
}
