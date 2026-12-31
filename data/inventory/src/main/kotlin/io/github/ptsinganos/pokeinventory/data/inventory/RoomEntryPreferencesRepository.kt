package io.github.ptsinganos.pokeinventory.data.inventory

import io.github.ptsinganos.pokeinventory.database.InventoryDatabase
import io.github.ptsinganos.pokeinventory.database.PreferencesEntity
import io.github.ptsinganos.pokeinventory.domain.Condition
import io.github.ptsinganos.pokeinventory.domain.EntryPreferences
import io.github.ptsinganos.pokeinventory.domain.EntryPreferencesRepository
import io.github.ptsinganos.pokeinventory.domain.Language

class RoomEntryPreferencesRepository(database: InventoryDatabase) : EntryPreferencesRepository {
    private val dao = database.inventoryDao()

    override suspend fun read(): EntryPreferences? = dao.preferences()?.let {
        EntryPreferences(Language.valueOf(it.language), Condition.valueOf(it.condition))
    }

    override suspend fun save(preferences: EntryPreferences) {
        dao.savePreferences(
            PreferencesEntity(1, preferences.language.name, preferences.condition.name)
        )
    }
}
