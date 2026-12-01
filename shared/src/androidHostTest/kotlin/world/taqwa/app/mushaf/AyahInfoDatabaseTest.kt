package world.taqwa.app.mushaf

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import world.taqwa.app.mushaf.db.AyahInfoDatabase

class AyahInfoDatabaseTest {

    private fun database(): Pair<AyahInfoDatabase, SqlDriver> {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        AyahInfoDatabase.Schema.create(driver)
        val db = AyahInfoDatabase(driver)
        driver.execute(
            identifier = null,
            sql = "INSERT INTO glyphs(glyph_id, page_number, line_number, sura_number, ayah_number, position, min_x, min_y, max_x, max_y) VALUES " +
                "(1, 13, 1, 2, 84, 1, 10, 20, 30, 40)," +
                "(2, 13, 1, 2, 84, 2, 40, 15, 90, 45)," +
                "(3, 13, 2, 2, 85, 1, 5, 60, 70, 90)",
            parameters = 0,
        )
        return db to driver
    }

    @Test
    fun pageGlyphsReturnsTheRowsInLineAndPositionOrder() {
        val (db, driver) = database()
        try {
            val rows = db.ayahInfoQueries.pageGlyphs(13).executeAsList()
            assertEquals(3, rows.size)
            assertEquals(listOf(1L, 1L, 2L), rows.map { it.line_number })
            assertEquals(listOf(2L, 2L, 2L), rows.map { it.sura_number })
            assertEquals(listOf(84L, 84L, 85L), rows.map { it.ayah_number })
        } finally {
            driver.close()
        }
    }

    @Test
    fun pageBoundsAreTheUnionOfTheRows() {
        val (db, driver) = database()
        try {
            val bounds = db.ayahInfoQueries.pageBounds(13).executeAsOne()
            assertEquals(5L, bounds.min_x)
            assertEquals(15L, bounds.min_y)
            assertEquals(90L, bounds.max_x)
            assertEquals(90L, bounds.max_y)
        } finally {
            driver.close()
        }
    }

    @Test
    fun aMissingPageHasNoRows() {
        val (db, driver) = database()
        try {
            assertTrue(db.ayahInfoQueries.pageGlyphs(999).executeAsList().isEmpty())
        } finally {
            driver.close()
        }
    }
}
