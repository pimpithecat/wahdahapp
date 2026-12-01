package world.taqwa.app.mushaf

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import java.io.File
import world.taqwa.app.mushaf.db.AyahInfoDatabase
import world.taqwa.app.settings.appContext

actual fun createAyahInfoDriver(databasePath: String): SqlDriver {
    val file = File(databasePath)
    require(file.isFile) { "AyahInfo database is missing: $databasePath" }
    return AndroidSqliteDriver(
        schema = AyahInfoDatabase.Schema,
        context = appContext,
        // Context.getDatabasePath accepts an absolute path and returns it unchanged.
        name = file.absolutePath,
        callback = object : SupportSQLiteOpenHelper.Callback(AyahInfoDatabase.Schema.version.toInt()) {
            // The downloaded file already has the glyphs table; opening it must not run DDL.
            override fun onCreate(db: SupportSQLiteDatabase) = Unit
            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            override fun onDowngrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        },
    )
}
