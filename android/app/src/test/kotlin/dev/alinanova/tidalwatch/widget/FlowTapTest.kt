package dev.alinanova.tidalwatch.widget

import android.app.Application
import androidx.glance.action.actionParametersOf
import dev.alinanova.tidalwatch.TidalWatchApp
import dev.alinanova.tidalwatch.core.lock.PinRecord
import dev.alinanova.tidalwatch.core.lock.Tries
import dev.alinanova.tidalwatch.core.model.DayLog
import dev.alinanova.tidalwatch.core.model.FlowLevel
import dev.alinanova.tidalwatch.core.repo.FakeLogRepository
import dev.alinanova.tidalwatch.di.AppContainer
import dev.alinanova.tidalwatch.keys.SoftwareSecretKeys
import dev.alinanova.tidalwatch.lock.FakeBiometricGate
import dev.alinanova.tidalwatch.lock.FakePinHasher
import dev.alinanova.tidalwatch.lock.LockRecord
import dev.alinanova.tidalwatch.tips.HandClient
import dev.alinanova.tidalwatch.tips.HandModelsClient
import dev.alinanova.tidalwatch.ui.common.FailingLogs
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

private val TODAY = LocalDate.parse("2024-03-20")

private val PIN = PinRecord("c2FsdA==", 600_000, "aGFzaA==")

/** A tap on a flow level of the widget, through the container as the app makes it. */
@RunWith(RobolectricTestRunner::class)
class FlowTapTest {
  private val app = RuntimeEnvironment.getApplication() as TidalWatchApp
  private val logs = FailingLogs(FakeLogRepository())
  private lateinit var container: AppContainer

  @Before
  fun start() {
    // The application's own container has opened nothing, and gives way to one with these logs.
    runBlocking { app.container.close() }
    container =
        AppContainer(
            app,
            SoftwareSecretKeys(),
            HandClient(),
            modelsClient = HandModelsClient(),
            pinHasher = FakePinHasher(),
            biometricGate = FakeBiometricGate(),
            logsInstead = logs,
        )
    app.container = container
  }

  @After fun close() = runBlocking { container.close() }

  private suspend fun tap(level: FlowLevel, day: LocalDate = TODAY) =
      FlowTap()
          .onAction(
              app,
              Unused,
              actionParametersOf(LEVEL_KEY to level.name, DAY_KEY to day.toEpochDay()),
          )

  private suspend fun flowOf(day: LocalDate = TODAY) = logs.read().logs[day]

  @Test
  fun `a tap sets today's flow`() = runBlocking {
    writeFlowTap(container, TODAY, FlowLevel.LIGHT) { TODAY }

    assertEquals(DayLog(TODAY, FlowLevel.LIGHT, emptyList(), ""), flowOf())
  }

  @Test
  fun `the callback reads the level and the day from the tap`() = runBlocking {
    // The day is today's own: the callback checks it against the clock.
    val today = LocalDate.now()
    tap(FlowLevel.HEAVY, today)

    assertEquals(FlowLevel.HEAVY, flowOf(today)?.flow)
  }

  @Test
  fun `a tap of the chosen level clears it`() = runBlocking {
    writeFlowTap(container, TODAY, FlowLevel.LIGHT) { TODAY }
    writeFlowTap(container, TODAY, FlowLevel.LIGHT) { TODAY }

    assertNull(flowOf()?.flow)
  }

  @Test
  fun `the first tap of a carried level keeps it and clears the mark, the next clears it`() =
      runBlocking {
        logs.updateDay(TODAY) { DayLog(TODAY, FlowLevel.MEDIUM, emptyList(), "", carried = true) }

        writeFlowTap(container, TODAY, FlowLevel.MEDIUM) { TODAY }
        assertEquals(DayLog(TODAY, FlowLevel.MEDIUM, emptyList(), ""), flowOf())

        writeFlowTap(container, TODAY, FlowLevel.MEDIUM) { TODAY }
        assertNull(flowOf()?.flow)
      }

  @Test
  fun `a tap while the app is locked writes nothing`() = runBlocking {
    container.lockStore.write(
        LockRecord(pin = PIN, biometric = false, hide = false, tries = Tries())
    )

    writeFlowTap(container, TODAY, FlowLevel.LIGHT) { TODAY }

    assertNull(flowOf())
  }

  @Test
  fun `a tap for a day that is no longer today writes nothing`() = runBlocking {
    writeFlowTap(container, TODAY, FlowLevel.LIGHT) { TODAY.plusDays(1) }

    assertNull(flowOf())
    assertNull(flowOf(TODAY.plusDays(1)))
  }

  @Test
  fun `a redraw that fails does not throw out of the callback, and the write stays`() =
      runBlocking {
        val today = LocalDate.now()
        val parameters =
            actionParametersOf(LEVEL_KEY to FlowLevel.LIGHT.name, DAY_KEY to today.toEpochDay())

        FlowTap().tapFlow(app, parameters) { error("the widgets cannot be drawn") }

        assertEquals(FlowLevel.LIGHT, flowOf(today)?.flow)
      }

  @Test
  fun `a container that fails throws nothing out of the callback`() = runBlocking {
    container.close()
    var redrawn = false
    val parameters =
        actionParametersOf(
            LEVEL_KEY to FlowLevel.LIGHT.name,
            DAY_KEY to LocalDate.now().toEpochDay(),
        )

    FlowTap().tapFlow(app, parameters) { redrawn = true }

    assertTrue(redrawn)
  }

  @Test
  fun `a day that is not a date throws nothing out of the callback`() = runBlocking {
    val parameters =
        actionParametersOf(LEVEL_KEY to FlowLevel.LIGHT.name, DAY_KEY to Long.MAX_VALUE)

    FlowTap().tapFlow(app, parameters) {}
  }

  @Test
  fun `a save that fails writes nothing and says nothing`() = runBlocking {
    logs.failSaves = true

    writeFlowTap(container, TODAY, FlowLevel.LIGHT) { TODAY }

    assertNull(flowOf())
    assertNull(container.failures.waiting.value)
  }
}

/** With no container, as in the phone's own backup, a tap does nothing. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class FlowTapInBackupTest {
  @Test
  fun `with Android's plain Application a tap does nothing and does not crash`() = runBlocking {
    FlowTap()
        .onAction(
            RuntimeEnvironment.getApplication(),
            Unused,
            actionParametersOf(LEVEL_KEY to FlowLevel.LIGHT.name, DAY_KEY to TODAY.toEpochDay()),
        )
  }
}
