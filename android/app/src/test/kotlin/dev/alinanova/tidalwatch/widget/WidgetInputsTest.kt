package dev.alinanova.tidalwatch.widget

import dev.alinanova.tidalwatch.core.lock.PinRecord
import dev.alinanova.tidalwatch.core.lock.Tries
import dev.alinanova.tidalwatch.core.model.History
import dev.alinanova.tidalwatch.core.model.Settings
import dev.alinanova.tidalwatch.core.repo.FakeLogRepository
import dev.alinanova.tidalwatch.core.repo.FakeSettingsRepository
import dev.alinanova.tidalwatch.core.repo.LogRepository
import dev.alinanova.tidalwatch.core.repo.SettingsRepository
import dev.alinanova.tidalwatch.lock.LOCK_FILE_NAME
import dev.alinanova.tidalwatch.lock.LockRecord
import dev.alinanova.tidalwatch.lock.LockStore
import dev.alinanova.tidalwatch.ui.home.HomeStatus
import java.io.File
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

private val TODAY = LocalDate.parse("2024-03-20")

private val PIN = PinRecord("c2FsdA==", 600_000, "aGFzaA==")

private fun record(pin: PinRecord? = null, biometric: Boolean = false) =
    LockRecord(pin = pin, biometric = biometric, hide = false, tries = Tries())

@RunWith(RobolectricTestRunner::class)
class WidgetInputsTest {
  private val app = RuntimeEnvironment.getApplication()
  private val store = LockStore(app, Dispatchers.Unconfined)

  @Test
  fun `with nothing set the app is not locked`() = runTest { assertFalse(widgetLocked(store)) }

  @Test
  fun `a PIN or a fingerprint or face locks`() = runTest {
    store.write(record(pin = PIN))
    assertTrue(widgetLocked(store))

    store.write(record(biometric = true))
    assertTrue(widgetLocked(store))
  }

  @Test
  fun `a record with nothing on does not lock`() = runTest {
    store.write(record())

    assertFalse(widgetLocked(store))
  }

  @Test
  fun `the mark alone locks`() = runTest {
    store.mark()

    assertTrue(widgetLocked(store))
  }

  @Test
  fun `a file that cannot be read locks`() = runTest {
    File(app.noBackupFilesDir, LOCK_FILE_NAME).writeText("not a lock")

    assertTrue(widgetLocked(store))
  }

  @Test
  fun `a read that fails locks`() = runTest {
    // A folder where the file should be: reading it is an I/O failure.
    File(app.noBackupFilesDir, LOCK_FILE_NAME).mkdirs()

    assertTrue(widgetLocked(store))
  }

  @Test
  fun `reading changes nothing`() = runTest {
    store.write(record())
    store.mark()

    widgetLocked(store)

    assertTrue(store.marked())
  }

  @Test
  fun `the state is read from what is stored`() = runTest {
    val state = readWidgetState(FakeLogRepository(), FakeSettingsRepository(), store, TODAY)

    assertEquals(WidgetState.Shown(HomeStatus.NoStart, null, false, WidgetButton.STARTED), state)
  }

  @Test
  fun `logs that cannot be read hide the widget`() = runTest {
    val logs =
        object : LogRepository by FakeLogRepository() {
          override suspend fun read(): History = throw IOException("damaged")
        }

    assertEquals(
        WidgetState.Hidden,
        readWidgetState(logs, FakeSettingsRepository(), store, TODAY),
    )
  }

  @Test
  fun `settings that cannot be read hide the widget`() = runTest {
    val settings =
        object : SettingsRepository by FakeSettingsRepository() {
          override val settings: Flow<Settings> = flow { throw IOException("damaged") }
        }

    assertEquals(WidgetState.Hidden, readWidgetState(FakeLogRepository(), settings, store, TODAY))
  }

  @Test
  fun `a cancelled read is not taken for an unreadable one`() = runTest {
    val logs =
        object : LogRepository by FakeLogRepository() {
          override suspend fun read(): History = throw CancellationException("gone")
        }

    try {
      readWidgetState(logs, FakeSettingsRepository(), store, TODAY)
      fail("the cancellation was swallowed")
    } catch (_: CancellationException) {}
  }
}
