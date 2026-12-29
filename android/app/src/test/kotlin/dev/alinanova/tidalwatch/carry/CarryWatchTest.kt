package dev.alinanova.tidalwatch.carry

import dev.alinanova.tidalwatch.core.model.DayLog
import dev.alinanova.tidalwatch.core.model.FlowLevel
import dev.alinanova.tidalwatch.core.model.History
import dev.alinanova.tidalwatch.core.model.SharkWeek
import dev.alinanova.tidalwatch.core.repo.FakeLogRepository
import dev.alinanova.tidalwatch.core.repo.FakeSettingsRepository
import dev.alinanova.tidalwatch.core.repo.LogRepository
import dev.alinanova.tidalwatch.ui.common.Failures
import dev.alinanova.tidalwatch.ui.common.Writes
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private val TODAY = LocalDate.parse("2024-03-20")

@OptIn(ExperimentalCoroutinesApi::class)
class CarryWatchTest {
  private val logs =
      FakeLogRepository(
          History(
              listOf(SharkWeek(TODAY.minusDays(2), null)),
              mapOf(
                  TODAY.minusDays(1) to
                      DayLog(TODAY.minusDays(1), FlowLevel.MEDIUM, emptyList(), "")
              ),
          )
      )
  private val settings = FakeSettingsRepository()
  private val dates = MutableSharedFlow<LocalDate>(replay = 1)

  private suspend fun carriedOn(date: LocalDate) = logs.history.first().logs[date]?.carried

  @Test
  fun `nothing happens until it is started, and a second start changes nothing`() = runTest {
    val watch =
        CarryWatch(
            CarryFlow(logs, settings),
            dates,
            Writes(backgroundScope),
            {},
            backgroundScope,
        )
    dates.emit(TODAY)
    runCurrent()
    assertNull(carriedOn(TODAY))

    watch.start()
    watch.start()
    runCurrent()

    assertEquals(true, carriedOn(TODAY))
  }

  @Test
  fun `each new date is carried into, and nothing runs before the finish has`() = runTest {
    val finished = CompletableDeferred<Unit>()
    val watch =
        CarryWatch(
            CarryFlow(logs, settings),
            dates,
            Writes(backgroundScope),
            { finished.await() },
            backgroundScope,
        )
    dates.emit(TODAY)
    watch.start()
    runCurrent()
    assertNull(carriedOn(TODAY))

    finished.complete(Unit)
    runCurrent()
    assertEquals(true, carriedOn(TODAY))

    logs.updateDay(TODAY) { it?.copy(carried = false) }
    dates.emit(TODAY.plusDays(1))
    runCurrent()
    assertEquals(true, carriedOn(TODAY.plusDays(1)))
  }

  @Test
  fun `logs that cannot be read are not said to be a save that failed`() = runTest {
    val unreadable =
        object : LogRepository by logs {
          override suspend fun read(): History = throw IOException("made up")
        }
    val failures = Failures()
    val watch =
        CarryWatch(
            CarryFlow(unreadable, settings),
            dates,
            Writes(backgroundScope, failures),
            {},
            backgroundScope,
        )
    dates.emit(TODAY)
    watch.start()
    runCurrent()

    assertNull(failures.waiting.value)
    assertNull(carriedOn(TODAY))
  }
}
