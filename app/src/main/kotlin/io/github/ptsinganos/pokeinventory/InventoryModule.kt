package io.github.ptsinganos.pokeinventory

import android.content.Context
import android.os.SystemClock
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.ptsinganos.pokeinventory.data.inventory.RoomCollectionLayoutRepository
import io.github.ptsinganos.pokeinventory.data.inventory.RoomEntryPreferencesRepository
import io.github.ptsinganos.pokeinventory.data.inventory.RoomInventoryRepository
import io.github.ptsinganos.pokeinventory.database.InventoryDatabase
import io.github.ptsinganos.pokeinventory.domain.CollectionLayoutRepository
import io.github.ptsinganos.pokeinventory.domain.DeletionUndo
import io.github.ptsinganos.pokeinventory.domain.EntryPreferencesRepository
import io.github.ptsinganos.pokeinventory.domain.InventoryOperations
import io.github.ptsinganos.pokeinventory.domain.InventoryRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object InventoryModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): InventoryDatabase =
        Room.databaseBuilder(context, InventoryDatabase::class.java, "inventory.db").build()

    @Provides
    fun inventory(database: InventoryDatabase): InventoryRepository =
        RoomInventoryRepository(database)

    @Provides
    fun preferences(database: InventoryDatabase): EntryPreferencesRepository =
        RoomEntryPreferencesRepository(database)

    @Provides
    fun layouts(database: InventoryDatabase): CollectionLayoutRepository =
        RoomCollectionLayoutRepository(database)

    @Provides
    fun operations(repository: InventoryRepository): InventoryOperations =
        InventoryOperations(repository)

    @Provides
    fun deletionUndo(repository: InventoryRepository): DeletionUndo =
        DeletionUndo(repository, SystemClock::elapsedRealtime)
}
