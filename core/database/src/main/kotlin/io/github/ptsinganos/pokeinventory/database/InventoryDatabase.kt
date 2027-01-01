package io.github.ptsinganos.pokeinventory.database

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        CardEntity::class,
        PrintingEntity::class,
        HoldingEntity::class,
        PreferencesEntity::class,
        CollectionLayoutEntity::class
    ],
    version = 3,
    autoMigrations = [AutoMigration(from = 2, to = 3)],
    exportSchema = true
)
abstract class InventoryDatabase : RoomDatabase() {
    abstract fun inventoryDao(): InventoryDao
}
