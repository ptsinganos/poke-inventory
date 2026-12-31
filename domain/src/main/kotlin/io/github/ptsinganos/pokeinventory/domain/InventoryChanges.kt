package io.github.ptsinganos.pokeinventory.domain

/** A read-only proposal representing both persisted rows at the time of confirmation. */
data class MergePreview(
    val source: OwnedPrinting,
    val destination: OwnedPrinting,
    val total: Quantity
) {
    companion object {
        fun calculate(source: OwnedPrinting, destination: OwnedPrinting): InventoryResult {
            if (source.holding.key == destination.holding.key ||
                !LocalPrinting(
                    destination.card,
                    destination.printing
                ).isCompatibleWith(source.printing)
            ) {
                return InventoryResult.InvalidDetails
            }
            val total = source.holding.quantity.plusOrNull(destination.holding.quantity)
                ?: return InventoryResult.Overflow
            return InventoryResult.MergeRequired(MergePreview(source, destination, total))
        }
    }
}

fun interface MonotonicClock {
    fun nowMillis(): Long
}

/** Process-local, one-shot restoration of a successfully deleted holding. */
class DeletionUndo(private val repository: InventoryRepository, private val clock: MonotonicClock) {
    sealed interface Deletion {
        data class Offered(val ticket: Ticket) : Deletion
        data class Rejected(val result: InventoryResult) : Deletion
    }

    class Ticket internal constructor(
        internal val holding: InventoryHolding,
        val deadlineMillis: Long
    ) {
        private var consumed = false

        @Synchronized
        internal fun claim(clock: MonotonicClock): Boolean {
            if (consumed || clock.nowMillis() >= deadlineMillis) return false
            consumed = true
            return true
        }
    }

    suspend fun delete(key: HoldingKey): Deletion =
        when (val result = repository.deleteForUndo(key)) {
            is InventoryResult.DeletedWithSnapshot ->
                Deletion.Offered(Ticket(result.holding, clock.nowMillis() + WINDOW_MILLIS))

            else -> Deletion.Rejected(result)
        }

    suspend fun restore(ticket: Ticket): InventoryResult = if (ticket.claim(
            clock
        )
    ) {
        repository.restore(ticket.holding)
    } else {
        InventoryResult.UndoUnavailable
    }

    fun remainingMillis(ticket: Ticket): Long =
        (ticket.deadlineMillis - clock.nowMillis()).coerceAtLeast(0)

    companion object {
        const val WINDOW_MILLIS = 10_000L
    }
}
