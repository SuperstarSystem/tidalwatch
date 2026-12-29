package dev.alinanova.tidalwatch.widget

import dev.alinanova.tidalwatch.TidalWatchApp
import dev.alinanova.tidalwatch.core.lock.PinRecord
import dev.alinanova.tidalwatch.core.lock.Tries
import dev.alinanova.tidalwatch.core.model.FlowLevel
import dev.alinanova.tidalwatch.core.model.Settings
import dev.alinanova.tidalwatch.core.model.ThemeName
import dev.alinanova.tidalwatch.core.repo.FakeLogRepository
import dev.alinanova.tidalwatch.di.AppContainer
import dev.alinanova.tidalwatch.keys.SoftwareSecretKeys
import dev.alinanova.tidalwatch.lock.FakeBiometricGate
import dev.alinanova.tidalwatch.lock.FakePinHasher
import dev.alinanova.tidalwatch.lock.LockRecord
import dev.alinanova.tidalwatch.tips.HandClient
import dev.alinanova.tidalwatch.tips.HandModelsClient
import dev.alinanova.tidalwatch.ui.home.HomeStatus
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

private val TODAY = LocalDate.parse("2024-03-20")

/** What one drawing reads, over the container's stores. */
@RunWith(RobolectricTestRunner::class)
class WidgetLookTest {
  private val app = RuntimeEnvironment.getApplication() as TidalWatchApp
  private lateinit var container: AppContainer

  @Before
  fun start() {
    runBlocking { app.container.close() }
    container =
        AppContainer(
            app,
            SoftwareSecretKeys(),
            HandClient(),
            modelsClient = HandModelsClient(),
            pinHasher = FakePinHasher(),
            biometricGate = FakeBiometricGate(),
            logsInstead = FakeLogRepository(),
        )
    app.container = container
  }

  @After fun close() = runBlocking { container.close() }

  @Test
  fun `with no container the widget is hidden, in the default theme`() = runBlocking {
    assertEquals(
        WidgetLook(WidgetState.Hidden, TODAY, Settings().theme),
        readWidgetLook(null, TODAY),
    )
  }

  @Test
  fun `what is stored is shown in the chosen theme`() = runBlocking {
    container.settings.update { it.copy(theme = ThemeName.OCEAN) }
    container.writes.write { container.logs.updateDay(TODAY) { null } }.join()

    val look = readWidgetLook(container, TODAY)

    assertEquals(
        WidgetLook(
            WidgetState.Shown(HomeStatus.NoStart, null, false, WidgetButton.STARTED),
            TODAY,
            ThemeName.OCEAN,
        ),
        look,
    )
  }

  @Test
  fun `a lock hides it, and the chosen theme stays unread`() = runBlocking {
    container.settings.update { it.copy(theme = ThemeName.OCEAN) }
    container.lockStore.write(
        LockRecord(
            pin = PinRecord("c2FsdA==", 600_000, "aGFzaA=="),
            biometric = false,
            hide = false,
            tries = Tries(),
        )
    )

    assertEquals(
        WidgetLook(WidgetState.Hidden, TODAY, Settings().theme),
        readWidgetLook(container, TODAY),
    )
  }

  @Test
  fun `today's flow and its mark are read from the logs`() = runBlocking {
    container.logs.updateDay(TODAY) {
      dev.alinanova.tidalwatch.core.model.DayLog(TODAY, FlowLevel.LIGHT, emptyList(), "", true)
    }

    val state = readWidgetLook(container, TODAY).state as WidgetState.Shown

    assertEquals(FlowLevel.LIGHT, state.flow)
    assertEquals(true, state.carried)
  }
}
