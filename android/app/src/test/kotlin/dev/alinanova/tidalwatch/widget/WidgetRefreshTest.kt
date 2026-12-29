package dev.alinanova.tidalwatch.widget

import android.app.Application
import android.os.Looper
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.testing.TestListenableWorkerBuilder
import dev.alinanova.tidalwatch.TidalWatchApp
import dev.alinanova.tidalwatch.core.backup.BackupData
import dev.alinanova.tidalwatch.core.backup.BackupLooked
import dev.alinanova.tidalwatch.core.lock.PinEntry
import dev.alinanova.tidalwatch.core.model.DayLog
import dev.alinanova.tidalwatch.core.model.FlowLevel
import dev.alinanova.tidalwatch.core.model.History
import dev.alinanova.tidalwatch.core.model.Settings
import dev.alinanova.tidalwatch.core.model.ThemeName
import dev.alinanova.tidalwatch.core.repo.FakeLogRepository
import dev.alinanova.tidalwatch.di.AppContainer
import dev.alinanova.tidalwatch.di.loadBackup
import dev.alinanova.tidalwatch.keys.SoftwareSecretKeys
import dev.alinanova.tidalwatch.lock.FakeBiometricGate
import dev.alinanova.tidalwatch.lock.FakePinHasher
import dev.alinanova.tidalwatch.lock.Phase
import dev.alinanova.tidalwatch.lock.Proving
import dev.alinanova.tidalwatch.remind.ReminderSources
import dev.alinanova.tidalwatch.remind.TestWorkManager
import dev.alinanova.tidalwatch.tips.HandClient
import dev.alinanova.tidalwatch.tips.HandModelsClient
import dev.alinanova.tidalwatch.ui.home.HomeStatus
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

private fun pin(text: String) =
    text.fold(PinEntry()) { entry, digit -> entry.digit(digit.digitToInt()) }

/**
 * What draws the widget and when, through the app's container: each change, each signal, the day
 * job, the broadcasts. The drawing and the "is one placed" check are counted, not real.
 */
@RunWith(RobolectricTestRunner::class)
class WidgetRefreshTest {
  @get:Rule val work = TestWorkManager()

  private val app = RuntimeEnvironment.getApplication() as TidalWatchApp
  private val logs = FakeLogRepository()
  private val drawn = AtomicInteger()
  @Volatile private var placed = true
  @Volatile private var placedFails = false
  private lateinit var container: AppContainer

  @Before
  fun start() {
    // The application's own container has opened nothing, and gives way to one with these parts.
    runBlocking { app.container.close() }
    container =
        AppContainer(
            app,
            SoftwareSecretKeys(),
            HandClient(),
            ReminderSources(app, { java.time.ZonedDateTime.now() }, { work.workManager }),
            HandModelsClient(),
            pinHasher = FakePinHasher(),
            biometricGate = FakeBiometricGate(),
            logsInstead = logs,
            widgetSources =
                WidgetSources(
                    app,
                    { if (placedFails) error("the list of widgets cannot be read") else placed },
                    { drawn.incrementAndGet() },
                ),
        )
    app.container = container
    container.widget.follow(container.widgetChanges)
  }

  @After fun close() = runBlocking { container.close() }

  private suspend fun until(condition: () -> Boolean) =
      withTimeout(10.seconds) {
        while (!condition()) {
          // The app lock works on the main thread.
          shadowOf(Looper.getMainLooper()).idle()
          delay(10.milliseconds)
        }
      }

  /** For what must not happen: long enough for it to have. */
  private suspend fun aMoment() = delay(300.milliseconds)

  /** Waits for one more drawing than there were. */
  private suspend fun drawsAfter(change: suspend () -> Unit) {
    val before = drawn.get()
    change()
    until { drawn.get() > before }
  }

  private fun live() = runBlocking {
    work.workManager.getWorkInfosForUniqueWorkFlow(WIDGET_DAY_WORK_NAME).first()
  }
      .filterNot { it.state.isFinished }

  @Test
  fun `a save of the logs draws the widget`() = runBlocking {
    drawsAfter { container.writes.write { logs.addStart(LocalDate.parse("2024-03-01")) }.join() }
  }

  @Test
  fun `a change of the theme draws the widget`() = runBlocking {
    drawsAfter {
      container.writes
          .write { container.settings.update { it.copy(theme = ThemeName.KELP) } }
          .join()
    }
  }

  @Test
  fun `setting and removing the app lock draws the widget`() = runBlocking {
    container.appLock.start(deleteFailed = false)
    until { container.appLock.phase.value == Phase.OPEN }

    drawsAfter { assertTrue(container.appLock.changes.setPin(pin("123456"), null)) }

    val proof = (container.appLock.changes.provePin(pin("123456")) as Proving.Proven).proof
    drawsAfter { assertTrue(container.appLock.changes.removePin(proof)) }
  }

  @Test
  fun `delete everything draws the widget, and it then reads no start yet`() = runBlocking {
    logs.addStart(LocalDate.parse("2024-03-01"))

    drawsAfter { assertTrue(container.deleteEverything()) }

    val look = readWidgetLook(container, LocalDate.parse("2024-03-20"))
    val state = look.state as WidgetState.Shown
    assertEquals(HomeStatus.NoStart, state.status)
  }

  @Test
  fun `a loaded backup draws the widget`() = runBlocking {
    drawsAfter {
      container.loadBackup(BackupLooked.Holds(BackupData(History(), Settings()), emptyList(), null))
    }
  }

  @Test
  fun `a burst of changes is drawn at least once, and not for each`() = runBlocking {
    drawsAfter { repeat(20) { container.writes.write {} }.also { aMoment() } }
    aMoment()

    assertTrue(drawn.get() in 1..21)
  }

  @Test
  fun `with no widget placed nothing is drawn and nothing is scheduled`() = runBlocking {
    placed = false

    container.writes.write { logs.addStart(LocalDate.parse("2024-03-01")) }.join()
    container.deleteEverything()
    container.widget.reconcile()
    container.widget.clockChanged {}
    aMoment()

    assertEquals(0, drawn.get())
    assertTrue(live().isEmpty())
  }

  @Test
  fun `opening reconciles, making a job when a widget is placed and taking it away when not`() =
      runBlocking {
        container.widget.reconcile()
        assertEquals(1, live().size)

        placed = false
        container.widget.reconcile()

        assertTrue(live().isEmpty())
      }

  @Test
  fun `the receiver's calls schedule and cancel, and say when they are done`() = runBlocking {
    var done = 0

    container.widget.enabled { done++ }
    until { done == 1 }
    assertEquals(1, live().size)

    // The broadcast says the last one went, and the list agrees.
    placed = false
    container.widget.disabled { done++ }
    until { done == 2 }
    assertTrue(live().isEmpty())
  }

  @Test
  fun `a widget list that cannot be read at opening throws nothing and schedules nothing`() =
      runBlocking {
        placedFails = true

        container.widget.reconcile()
        container.widget.disabled {}
        aMoment()

        assertTrue(live().isEmpty())
      }

  @Test
  fun `a broadcast that says the last widget went, while one is placed, keeps the job`() =
      runBlocking {
        container.widget.reconcile()
        var done = false

        container.widget.disabled { done = true }

        until { done }
        assertEquals(1, live().size)
      }

  @Test
  fun `a placed widget that is not listed yet still gets its job`() = runBlocking {
    placed = false
    var done = false

    container.widget.enabled { done = true }

    until { done }
    assertEquals(1, live().size)
  }

  @Test
  fun `each broadcast aims the job again and draws the widget`() = runBlocking {
    val before = drawn.get()
    var done = false

    container.widget.clockChanged { done = true }

    until { done }
    assertEquals(before + 1, drawn.get())
    assertEquals(1, live().size)
  }

  @Test
  fun `the receiver passes a broadcast on to the container`() {
    val intent = android.content.Intent(android.content.Intent.ACTION_TIME_CHANGED)

    WidgetClockReceiver().onReceive(app, intent)

    runBlocking { until { drawn.get() == 1 } }
  }

  private fun yesterday() = LocalDate.now().minusDays(1)

  @Test
  fun `the day job carries the flow, draws the widget and aims the next run`() = runBlocking {
    logs.addStart(LocalDate.now().minusDays(3))
    logs.saveDay(DayLog(yesterday(), FlowLevel.MEDIUM, emptyList(), ""))
    container.widget.day.schedule()
    val id = live().single().id
    val before = drawn.get()

    val result = TestListenableWorkerBuilder<WidgetDayWorker>(app).setId(id).build().doWork()

    assertEquals(ListenableWorker.Result.success(), result)
    val today = logs.read().logs[LocalDate.now()]
    assertEquals(FlowLevel.MEDIUM, today?.flow)
    assertTrue(today!!.carried)
    assertTrue(drawn.get() > before)
    val next = java.time.LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault())
    assertEquals(
        next.plusSeconds(30).toInstant().toEpochMilli(),
        live().single().nextScheduleTimeMillis,
    )
    assertEquals(WorkInfo.State.ENQUEUED, live().single().state)
  }

  @Test
  fun `a failure inside the day job is dropped and it still succeeds`() = runBlocking {
    logs.addStart(LocalDate.now().minusDays(3))
    container.close()

    val result = TestListenableWorkerBuilder<WidgetDayWorker>(app).build().doWork()

    assertEquals(ListenableWorker.Result.success(), result)
  }
}

/** The day job in a process as the phone's own backup starts it: with no `TidalWatchApp`. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class WidgetDayWorkerInBackupTest {
  @Test
  fun `with Android's plain Application the job asks to be run again, and does not crash`() =
      runBlocking {
        val app = RuntimeEnvironment.getApplication()

        val result = TestListenableWorkerBuilder<WidgetDayWorker>(app).build().doWork()

        assertEquals(ListenableWorker.Result.retry(), result)
      }
}
