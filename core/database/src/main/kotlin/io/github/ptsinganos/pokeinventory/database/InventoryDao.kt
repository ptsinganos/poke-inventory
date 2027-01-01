package io.github.ptsinganos.pokeinventory.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface InventoryDao {
    @Insert
    suspend fun insertCard(card: CardEntity)

    @Insert
    suspend fun insertPrinting(printing: PrintingEntity)

    @Insert
    suspend fun insertHolding(holding: HoldingEntity)

    @Query("SELECT * FROM printings WHERE id = :id")
    suspend fun printing(id: String): PrintingEntity?

    @Query("SELECT * FROM holdings WHERE printingId = :printingId AND condition = :condition")
    suspend fun holding(printingId: String, condition: String): HoldingEntity?

    @Query("SELECT * FROM holdings")
    suspend fun holdings(): List<HoldingEntity>

    @Transaction
    @Query("SELECT * FROM holdings")
    suspend fun ownedHoldings(): List<OwnedHoldingEntity>

    @Transaction
    @Query("SELECT * FROM holdings")
    fun observeOwnedHoldings(): Flow<List<OwnedHoldingEntity>>

    @Transaction
    @Query("SELECT * FROM holdings WHERE printingId = :printingId AND condition = :condition")
    suspend fun ownedHolding(printingId: String, condition: String): OwnedHoldingEntity?

    @Transaction
    @Query("SELECT * FROM printings")
    suspend fun localPrintings(): List<PrintingWithCard>

    @Transaction
    @Query("SELECT * FROM printings WHERE id = :id")
    suspend fun localPrinting(id: String): PrintingWithCard?

    @Query(
        "UPDATE holdings SET quantity = :quantity WHERE printingId = :printingId AND condition = :condition"
    )
    suspend fun updateQuantity(printingId: String, condition: String, quantity: Int)

    @Query("DELETE FROM holdings WHERE printingId = :printingId AND condition = :condition")
    suspend fun deleteHolding(printingId: String, condition: String)

    @Query("SELECT * FROM preferences WHERE id = 1")
    suspend fun preferences(): PreferencesEntity?

    @Upsert
    suspend fun savePreferences(preferences: PreferencesEntity)

    @Query("SELECT * FROM collection_layout WHERE id = 1")
    suspend fun collectionLayout(): CollectionLayoutEntity?

    @Upsert
    suspend fun saveCollectionLayout(layout: CollectionLayoutEntity)
}
