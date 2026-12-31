package io.github.ptsinganos.pokeinventory.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        CardEntity::class,
        PrintingEntity::class,
        HoldingEntity::class,
        PreferencesEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class InventoryDatabase : RoomDatabase() {
    abstract fun inventoryDao(): InventoryDao
}
