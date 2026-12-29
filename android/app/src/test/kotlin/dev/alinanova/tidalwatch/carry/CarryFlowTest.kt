package dev.alinanova.tidalwatch.carry

import dev.alinanova.tidalwatch.core.model.DayLog
import dev.alinanova.tidalwatch.core.model.FlowLevel
import dev.alinanova.tidalwatch.core.model.History
import dev.alinanova.tidalwatch.core.model.Settings
import dev.alinanova.tidalwatch.core.model.SharkWeek
import dev.alinanova.tidalwatch.core.repo.FakeLogRepository
import dev.alinanova.tidalwatch.core.repo.FakeSettingsRepository
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private val TODAY = LocalDate.parse("2024-03-20")
private val YESTERDAY = TODAY.minusDays(1)

private fun day(date: LocalDate, flow: FlowLevel?, carried: Boolean = false) =
    DayLog(date, flow, emptyList(), "", carried)

/** Shark week from two days ago, open, and yesterday with a medium flow. */
private fun week(vararg logs: DayLog) =
    History(listOf(SharkWeek(TODAY.minusDays(2), null)), logs.associateBy { it.date })

class CarryFlowTest {
  private val settings = FakeSettingsRepository()

  private suspend fun logs(of: History) = FakeLogRepository(of)

  private suspend fun FakeLogRepository.today() = history.first().logs[TODAY]

  private suspend fun lastCarry() = settings.settings.first().lastCarry

  @Test
  fun `yesterday's flow is copied into today, marked as carried`() = runTest {
    val logs = logs(week(day(YESTERDAY, FlowLevel.MEDIUM)))

    CarryFlow(logs, settings).carry(TODAY)

    assertEquals(day(TODAY, FlowLevel.MEDIUM, carried = true), logs.today())
    assertEquals(TODAY, lastCarry())
  }

  @Test
  fun `today's symptoms and note stay`() = runTest {
    val here = DayLog(TODAY, null, listOf("tired", "achy"), "slept badly")
    val logs = logs(week(day(YESTERDAY, FlowLevel.LIGHT), here))

    CarryFlow(logs, settings).carry(TODAY)

    assertEquals(here.copy(flow = FlowLevel.LIGHT, carried = true), logs.today())
  }

  @Test
  fun `a second call on the same day does nothing`() = runTest {
    val logs = logs(week(day(YESTERDAY, FlowLevel.MEDIUM)))
    val carry = CarryFlow(logs, settings)
    carry.carry(TODAY)
    logs.updateDay(TODAY) { it?.copy(flow = FlowLevel.HEAVY, carried = false) }

    carry.carry(TODAY)

    assertEquals(day(TODAY, FlowLevel.HEAVY), logs.today())
  }

  @Test
  fun `a carried flow that the user cleared does not come back`() = runTest {
    val logs = logs(week(day(YESTERDAY, FlowLevel.MEDIUM)))
    val carry = CarryFlow(logs, settings)
    carry.carry(TODAY)
    logs.updateDay(TODAY) { it?.copy(flow = null, carried = false) }

    carry.carry(TODAY)

    assertNull(logs.today())
  }

  @Test
  fun `the next day carries again`() = runTest {
    val logs = logs(week(day(YESTERDAY, FlowLevel.MEDIUM)))
    val carry = CarryFlow(logs, settings)
    carry.carry(TODAY)
    logs.updateDay(TODAY) { it?.copy(carried = false) }

    carry.carry(TODAY.plusDays(1))

    assertEquals(
        day(TODAY.plusDays(1), FlowLevel.MEDIUM, carried = true),
        logs.history.first().logs[TODAY.plusDays(1)],
    )
  }

  @Test
  fun `nothing is copied on the day the shark week starts`() = runTest {
    val logs =
        FakeLogRepository(
            History(
                listOf(SharkWeek(TODAY, null)),
                mapOf(YESTERDAY to day(YESTERDAY, FlowLevel.MEDIUM)),
            )
        )

    CarryFlow(logs, settings).carry(TODAY)

    assertNull(logs.today())
    assertNull(lastCarry())
  }

  @Test
  fun `a carried day does not chain into the next`() = runTest {
    val logs = logs(week(day(YESTERDAY, FlowLevel.MEDIUM, carried = true)))

    CarryFlow(logs, settings).carry(TODAY)

    assertNull(logs.today())
    assertNull(lastCarry())
  }

  @Test
  fun `the day is stored only when something was copied`() = runTest {
    val logs = logs(week(day(YESTERDAY, null)))

    CarryFlow(logs, settings).carry(TODAY)

    assertNull(lastCarry())
    assertEquals(Settings(), settings.settings.first())
  }

  @Test
  fun `a flow that today already has is left alone`() = runTest {
    val logs = logs(week(day(YESTERDAY, FlowLevel.MEDIUM), day(TODAY, FlowLevel.HEAVY)))

    CarryFlow(logs, settings).carry(TODAY)

    assertEquals(day(TODAY, FlowLevel.HEAVY), logs.today())
    assertNull(lastCarry())
  }
}
