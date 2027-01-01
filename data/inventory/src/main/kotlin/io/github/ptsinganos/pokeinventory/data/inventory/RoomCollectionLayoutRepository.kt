package io.github.ptsinganos.pokeinventory.data.inventory

import io.github.ptsinganos.pokeinventory.database.CollectionLayoutEntity
import io.github.ptsinganos.pokeinventory.database.InventoryDatabase
import io.github.ptsinganos.pokeinventory.domain.CollectionLayout
import io.github.ptsinganos.pokeinventory.domain.CollectionLayoutRepository

class RoomCollectionLayoutRepository(database: InventoryDatabase) : CollectionLayoutRepository {
    private val dao = database.inventoryDao()

    override suspend fun read(): CollectionLayout =
        dao.collectionLayout()?.layout?.let(CollectionLayout::valueOf) ?: CollectionLayout.LIST

    override suspend fun save(layout: CollectionLayout) {
        dao.saveCollectionLayout(CollectionLayoutEntity(1, layout.name))
    }
}
