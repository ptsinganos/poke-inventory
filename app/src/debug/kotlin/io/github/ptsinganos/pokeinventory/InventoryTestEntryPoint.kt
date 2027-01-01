package io.github.ptsinganos.pokeinventory

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.ptsinganos.pokeinventory.domain.CollectionLayoutRepository
import io.github.ptsinganos.pokeinventory.domain.DeletionUndo
import io.github.ptsinganos.pokeinventory.domain.EntryPreferencesRepository
import io.github.ptsinganos.pokeinventory.domain.InventoryOperations

/** Debug-only access for validating the app's actual Hilt bindings across process restarts. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface InventoryTestEntryPoint {
    fun inventoryOperations(): InventoryOperations

    fun preferencesRepository(): EntryPreferencesRepository

    fun layoutRepository(): CollectionLayoutRepository

    fun deletionUndo(): DeletionUndo
}
