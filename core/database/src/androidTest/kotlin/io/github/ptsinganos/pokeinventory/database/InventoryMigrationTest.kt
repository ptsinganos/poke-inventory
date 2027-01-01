package io.github.ptsinganos.pokeinventory.database

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InventoryMigrationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @get:Rule
    val migrationHelper = MigrationTestHelper(instrumentation, InventoryDatabase::class.java)

    @After
    fun deleteFixture() {
        context.deleteDatabase(DATABASE_NAME)
    }

    @Test
    fun legacyHoldingsSurviveMigration() {
        val card = CardEntity("card", "Pikachu")
        val printing =
            PrintingEntity(
                "printing",
                card.id,
                "Base",
                "58",
                "JAPANESE",
                "HOLO,PROMO",
                "REQUIRES_REVIEW"
            )
        val nearMint = HoldingEntity(printing.id, "NM", 3)
        val lightlyPlayed = HoldingEntity(printing.id, "LP", 7)

        context.openOrCreateDatabase(DATABASE_NAME, Context.MODE_PRIVATE, null).use { legacy ->
            legacy.setForeignKeyConstraintsEnabled(true)
            legacy.execSQL("CREATE TABLE cards (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL)")
            legacy.execSQL(
                """
                CREATE TABLE printings (
                    id TEXT NOT NULL PRIMARY KEY,
                    cardId TEXT NOT NULL REFERENCES cards(id),
                    `set` TEXT NOT NULL,
                    collectorNumber TEXT NOT NULL,
                    language TEXT NOT NULL,
                    variants TEXT NOT NULL,
                    verification TEXT NOT NULL
                )
                """.trimIndent()
            )
            legacy.execSQL(
                """
                CREATE TABLE holdings (
                    printingId TEXT NOT NULL REFERENCES printings(id),
                    condition TEXT NOT NULL,
                    quantity INTEGER NOT NULL,
                    PRIMARY KEY (printingId, condition)
                )
                """.trimIndent()
            )
            legacy.execSQL("INSERT INTO cards VALUES (?, ?)", arrayOf(card.id, card.name))
            legacy.execSQL(
                "INSERT INTO printings VALUES (?, ?, ?, ?, ?, ?, ?)",
                arrayOf(
                    printing.id,
                    printing.cardId,
                    printing.set,
                    printing.collectorNumber,
                    printing.language,
                    printing.variants,
                    printing.verification
                )
            )
            legacy.execSQL(
                "INSERT INTO holdings VALUES (?, ?, ?), (?, ?, ?)",
                arrayOf<Any>(
                    nearMint.printingId,
                    nearMint.condition,
                    nearMint.quantity,
                    lightlyPlayed.printingId,
                    lightlyPlayed.condition,
                    lightlyPlayed.quantity
                )
            )
            legacy.version = 1
        }

        val preferences = PreferencesEntity(1, "JAPANESE", "DMG")
        migrationHelper.runMigrationsAndValidate(DATABASE_NAME, 2, true, FIXTURE_MIGRATION)
            .use { versionTwo ->
                versionTwo.execSQL(
                    "INSERT INTO preferences VALUES (?, ?, ?)",
                    arrayOf<Any>(preferences.id, preferences.language, preferences.condition)
                )
            }
        val database = Room.databaseBuilder(
            context,
            InventoryDatabase::class.java,
            DATABASE_NAME
        ).build()
        try {
            runBlocking {
                val dao = database.inventoryDao()
                val printingWithCard = PrintingWithCard(printing, card)
                assertEquals(
                    setOf(
                        OwnedHoldingEntity(nearMint, printingWithCard),
                        OwnedHoldingEntity(lightlyPlayed, printingWithCard)
                    ),
                    dao.ownedHoldings().toSet()
                )
                assertEquals(preferences, dao.preferences())
                assertNull(dao.collectionLayout())
            }
        } finally {
            database.close()
        }
    }

    private companion object {
        const val DATABASE_NAME = "inventory-migration-test.db"

        val FIXTURE_MIGRATION =
            object : Migration(1, 2) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE INDEX index_printings_cardId ON printings (cardId)")
                    db.execSQL(
                        """
                        CREATE TABLE preferences (
                            id INTEGER NOT NULL PRIMARY KEY,
                            language TEXT NOT NULL,
                            condition TEXT NOT NULL
                        )
                        """.trimIndent()
                    )
                }
            }
    }
}
