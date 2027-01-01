package io.github.ptsinganos.pokeinventory.data.inventory

import io.github.ptsinganos.pokeinventory.database.HoldingEntity
import io.github.ptsinganos.pokeinventory.database.OwnedHoldingEntity
import io.github.ptsinganos.pokeinventory.database.PrintingEntity
import io.github.ptsinganos.pokeinventory.database.PrintingWithCard
import io.github.ptsinganos.pokeinventory.domain.Card
import io.github.ptsinganos.pokeinventory.domain.CardId
import io.github.ptsinganos.pokeinventory.domain.Condition
import io.github.ptsinganos.pokeinventory.domain.HoldingKey
import io.github.ptsinganos.pokeinventory.domain.InventoryHolding
import io.github.ptsinganos.pokeinventory.domain.Language
import io.github.ptsinganos.pokeinventory.domain.LocalPrinting
import io.github.ptsinganos.pokeinventory.domain.OwnedPrinting
import io.github.ptsinganos.pokeinventory.domain.Printing
import io.github.ptsinganos.pokeinventory.domain.PrintingDetails
import io.github.ptsinganos.pokeinventory.domain.PrintingId
import io.github.ptsinganos.pokeinventory.domain.Quantity
import io.github.ptsinganos.pokeinventory.domain.Variant
import io.github.ptsinganos.pokeinventory.domain.Verification

internal fun HoldingEntity.toDomain(): InventoryHolding = InventoryHolding(
    HoldingKey(PrintingId(printingId), Condition.valueOf(condition)),
    Quantity(quantity),
    createdAtEpochMillis
)

internal fun InventoryHolding.toEntity(): HoldingEntity =
    HoldingEntity(key.printingId.value, key.condition.name, quantity.value, createdAtEpochMillis)

internal fun Printing.toEntity(): PrintingEntity = PrintingEntity(
    id.value,
    cardId.value,
    details.set,
    details.collectorNumber,
    details.language.name,
    details.variants.map { it.name }.sorted().joinToString(","),
    verification.name
)

private fun PrintingEntity.toDomain(): Printing = Printing(
    PrintingId(id),
    CardId(cardId),
    PrintingDetails(
        set,
        collectorNumber,
        Language.valueOf(language),
        if (variants.isEmpty()) emptySet() else variants.split(',').map(Variant::valueOf).toSet()
    ),
    Verification.valueOf(verification)
)

internal fun OwnedHoldingEntity.toDomain(): OwnedPrinting = OwnedPrinting(
    Card(CardId(printing.card.id), printing.card.name),
    printing.printing.toDomain(),
    holding.toDomain()
)

internal fun PrintingWithCard.toDomain(): LocalPrinting =
    LocalPrinting(Card(CardId(card.id), card.name), printing.toDomain())
