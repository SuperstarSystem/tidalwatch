package dev.alinanova.tidalwatch.widget

import dev.alinanova.tidalwatch.core.model.DayLog
import dev.alinanova.tidalwatch.core.model.FlowLevel
import dev.alinanova.tidalwatch.core.model.History
import dev.alinanova.tidalwatch.core.model.Settings
import dev.alinanova.tidalwatch.core.model.SharkWeek
import dev.alinanova.tidalwatch.ui.home.HomeStatus
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

private val TODAY = LocalDate.parse("2024-03-20")

private fun day(days: Long) = TODAY.plusDays(days)

/** Starts 28 days apart, the last one [until] days short of the next guess. */
private fun regular(until: Long) =
    History(listOf(SharkWeek(day(until - 56), null), SharkWeek(day(until - 28), null)))

private fun shown(history: History) =
    widgetState(history, Settings(), locked = false, today = TODAY) as WidgetState.Shown

class WidgetStateTest {
  @Test
  fun `a shark week that is on shows its day, and the button ends it`() {
    val state = shown(History(listOf(SharkWeek(day(-2), null))))

    assertEquals(HomeStatus.Active(3, day(-2)), state.status)
    assertEquals(WidgetButton.ENDED, state.button)
  }

  @Test
  fun `each guess shows as Home words it, and the button starts one`() {
    val expected =
        mapOf(
            regular(9) to HomeStatus.Ahead(9, 7, 11),
            regular(0) to HomeStatus.MaybeToday,
            regular(-1) to HomeStatus.Late,
            regular(-15) to HomeStatus.LongAgo,
            History(listOf(SharkWeek(day(-11), null))) to HomeStatus.NeedMore,
            History() to HomeStatus.NoStart,
        )

    for ((history, status) in expected) {
      val state = shown(history)
      assertEquals(status, state.status)
      assertEquals(WidgetButton.STARTED, state.button)
    }
  }

  @Test
  fun `today's flow is shown, and a carried one says so`() {
    val own = DayLog(TODAY, FlowLevel.MEDIUM, emptyList(), "")
    val carried = own.copy(carried = true)

    assertEquals(FlowLevel.MEDIUM, shown(History(logs = mapOf(TODAY to own))).flow)
    assertEquals(false, shown(History(logs = mapOf(TODAY to own))).carried)
    assertEquals(true, shown(History(logs = mapOf(TODAY to carried))).carried)
  }

  @Test
  fun `a day with no log has no flow and nothing carried`() {
    val yesterday = DayLog(day(-1), FlowLevel.HEAVY, emptyList(), "", carried = true)

    val state = shown(History(logs = mapOf(day(-1) to yesterday)))

    assertEquals(null, state.flow)
    assertEquals(false, state.carried)
  }

  @Test
  fun `a day with symptoms and no flow has no flow`() {
    val log = DayLog(TODAY, null, listOf("cramps"), "")

    assertEquals(null, shown(History(logs = mapOf(TODAY to log))).flow)
  }

  @Test
  fun `with the lock on, or anything unread, nothing is shown`() {
    val history = History()

    assertEquals(WidgetState.Hidden, widgetState(history, Settings(), true, TODAY))
    assertEquals(WidgetState.Hidden, widgetState(null, Settings(), false, TODAY))
    assertEquals(WidgetState.Hidden, widgetState(history, null, false, TODAY))
    assertEquals(WidgetState.Hidden, widgetState(history, Settings(), null, TODAY))
  }
}
