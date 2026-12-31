# Inventory database schema

Room exports the schema to `schemas/` when `:core:database:assembleDebug` runs.
Commit the generated JSON alongside schema changes so Room and migration tests
can validate upgrades.

Version 2 is the first production schema. Version 1 is an instrumentation-only
fixture with cards, printings, and holdings. The fixture migration adds the
printing-to-card index and the preferences table. `InventoryMigrationTest`
validates against the exported version 2 schema and reopens the migrated database
with the production Room class to verify the records and relationships.

The fixture migration is only registered with `MigrationTestHelper`. For future
production upgrades, increment the version, keep the previous schema JSON,
register the explicit migration in the application’s Room builder, and test it
with representative existing records using `:core:database:connectedDebugAndroidTest`.
