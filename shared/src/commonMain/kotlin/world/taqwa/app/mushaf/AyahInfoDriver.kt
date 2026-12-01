package world.taqwa.app.mushaf

import app.cash.sqldelight.db.SqlDriver

/**
 * Opens the downloaded `ayahinfo_1260.db` at [databasePath]. The file already carries its schema
 * and its own indexes; the driver must never create or migrate it.
 */
expect fun createAyahInfoDriver(databasePath: String): SqlDriver
