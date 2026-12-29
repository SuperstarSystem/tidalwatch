package dev.alinanova.tidalwatch.data

import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The fingerprints of the tables of each version. If the test that reads the latest fails, an
 * entity has changed: raise the version of [AppDatabase], add a migration and a test of it, and pin
 * the new version's hash beside these. Never replace a hash; a phone may already hold those tables.
 */
private const val VERSION_1_HASH = "5a7b75c3976f2160f7697b5aa8e4178d"
private const val VERSION_2_HASH = "5470c6fc84697b35fd034edf39613ed7"

private const val READ_HASH = "SELECT identity_hash FROM room_master_table"

/** The exported schemas are what a migration test starts from, so they must be readable here. */
@RunWith(RobolectricTestRunner::class)
class SchemaTest {
  private val instrumentation = InstrumentationRegistry.getInstrumentation()

  @get:Rule
  val helper =
      MigrationTestHelper(
          instrumentation = instrumentation,
          file = instrumentation.targetContext.getDatabasePath("migration-test.db"),
          driver = AndroidSQLiteDriver(),
          databaseClass = AppDatabase::class,
      )

  @Test
  fun `a database is made from the exported schema of version 1`() = runBlocking {
    helper.createDatabase(1).use { connection ->
      val hash =
          connection.prepare(READ_HASH).use {
            it.step()
            it.getText(0)
          }
      assertEquals(VERSION_1_HASH, hash)
    }
  }

  /**
   * The export is written again on every build, so it alone would follow a changed entity. This
   * asks the compiled classes.
   */
  @Test
  fun `the tables of version 2 have not changed`() = runBlocking {
    withDatabase { assertEquals(listOf(listOf(VERSION_2_HASH)), it.raw(READ_HASH)) }
  }

  @Test
  fun `a log of version 1 is not carried after the migration to version 2`() = runBlocking {
    helper.createDatabase(1).use {
      it.execSQL("INSERT INTO day_log (date, flow, note) VALUES ('2025-03-01', 'heavy', 'kept')")
    }

    helper.runMigrationsAndValidate(2, listOf(MIGRATION_1_2)).use { connection ->
      val row =
          connection.prepare("SELECT date, flow, note, carried FROM day_log").use {
            it.step()
            List(4) { column -> it.getText(column) }
          }
      assertEquals(listOf("2025-03-01", "heavy", "kept", "0"), row)
    }
  }
}
