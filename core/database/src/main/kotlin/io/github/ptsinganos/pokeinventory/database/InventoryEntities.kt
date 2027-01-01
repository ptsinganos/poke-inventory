package io.github.ptsinganos.pokeinventory.database

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "cards")
data class CardEntity(@PrimaryKey val id: String, val name: String)

@Entity(
    tableName = "printings",
    foreignKeys = [
        ForeignKey(
            entity = CardEntity::class,
            parentColumns = ["id"],
            childColumns = ["cardId"]
        )
    ],
    indices = [Index("cardId")]
)
data class PrintingEntity(
    @PrimaryKey val id: String,
    val cardId: String,
    val set: String,
    val collectorNumber: String,
    val language: String,
    val variants: String,
    val verification: String
)

@Entity(
    tableName = "holdings",
    primaryKeys = ["printingId", "condition"],
    foreignKeys = [
        ForeignKey(
            entity = PrintingEntity::class,
            parentColumns = ["id"],
            childColumns = ["printingId"]
        )
    ]
)
data class HoldingEntity(
    val printingId: String,
    val condition: String,
    val quantity: Int,
    val createdAtEpochMillis: Long? = null
)

@Entity(tableName = "preferences")
data class PreferencesEntity(@PrimaryKey val id: Int, val language: String, val condition: String)

@Entity(tableName = "collection_layout")
data class CollectionLayoutEntity(@PrimaryKey val id: Int, val layout: String)

data class PrintingWithCard(
    @Embedded val printing: PrintingEntity,
    @Relation(parentColumn = "cardId", entityColumn = "id") val card: CardEntity
)

data class OwnedHoldingEntity(
    @Embedded val holding: HoldingEntity,
    @Relation(parentColumn = "printingId", entityColumn = "id", entity = PrintingEntity::class)
    val printing: PrintingWithCard
)
