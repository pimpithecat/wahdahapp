package world.taqwa.app.mushaf

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import co.touchlab.sqliter.DatabaseConfiguration
import okio.Path.Companion.toPath
import world.taqwa.app.mushaf.db.AyahInfoDatabase

actual fun createAyahInfoDriver(databasePath: String): SqlDriver {
    val file = databasePath.toPath()
    return NativeSqliteDriver(
        DatabaseConfiguration(
            name = file.name,
            version = AyahInfoDatabase.Schema.version.toInt(),
            // The downloaded file already has the glyphs table; opening it must not run DDL.
            create = { },
            upgrade = { _, _, _ -> },
            extendedConfig = DatabaseConfiguration.Extended(basePath = file.parent?.toString() ?: "."),
        ),
    )
}
