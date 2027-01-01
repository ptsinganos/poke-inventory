package io.github.ptsinganos.pokeinventory.domain

enum class BrowseSort { NAME, SET, QUANTITY, RECENT }

data class BrowseOptions(
    val query: String = "",
    val set: String? = null,
    val language: Language? = null,
    val variant: Variant? = null,
    val condition: Condition? = null,
    val sort: BrowseSort = BrowseSort.NAME
)

/** A snapshot of owned holdings; browse options never affect its totals or filter choices. */
class CollectionBrowsing(private val owned: List<OwnedPrinting>) {
    val uniquePrintings = owned.mapTo(HashSet()) { it.printing.id }.size
    val physicalCards = owned.sumOf { it.holding.quantity.value.toLong() }
    val sets = owned.map { it.printing.details.set }.distinct()
        .sortedWith(String.CASE_INSENSITIVE_ORDER.then(naturalOrder()))

    fun results(options: BrowseOptions): List<OwnedPrinting> {
        val query = options.query.trim()
        return owned.asSequence().filter { row ->
            val details = row.printing.details
            (options.set == null || options.set == details.set) &&
                (options.language == null || options.language == details.language) &&
                (options.variant == null || options.variant in details.variants) &&
                (options.condition == null || options.condition == row.holding.key.condition) &&
                (
                    query.isEmpty() || row.card.name.contains(query, ignoreCase = true) ||
                        details.set.contains(query, ignoreCase = true) ||
                        details.collectorNumber.contains(query, ignoreCase = true)
                    )
        }.sortedWith(order(options.sort)).toList()
    }

    private fun order(sort: BrowseSort): Comparator<OwnedPrinting> {
        val primary = when (sort) {
            BrowseSort.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { row: OwnedPrinting ->
                row.card.name
            }

            BrowseSort.SET -> compareBy(String.CASE_INSENSITIVE_ORDER) { row: OwnedPrinting ->
                row.printing.details.set
            }

            BrowseSort.QUANTITY -> compareByDescending { row: OwnedPrinting ->
                row.holding.quantity.value
            }

            BrowseSort.RECENT -> compareBy(nullsLast(reverseOrder<Long>())) { row: OwnedPrinting ->
                row.holding.createdAtEpochMillis
            }
        }
        return primary.thenBy { it.holding.key.printingId.value }
            .thenBy { it.holding.key.condition.name }
    }
}
