package dev.alinanova.tidalwatch.core.remind

import dev.alinanova.tidalwatch.core.model.CheckinMode
import dev.alinanova.tidalwatch.core.model.DayLog
import dev.alinanova.tidalwatch.core.model.FlowLevel
import dev.alinanova.tidalwatch.core.model.History
import dev.alinanova.tidalwatch.core.model.Settings
import dev.alinanova.tidalwatch.core.model.SharkWeek
import dev.alinanova.tidalwatch.core.predict.day
import dev.alinanova.tidalwatch.core.predict.logsOf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class CheckinDueTest {
  private val today = day("2025-06-15")
  private val settings = Settings(checkin = CheckinMode.SHARK)
  private val active = listOf(SharkWeek(day("2025-06-13"), end = null))

  private fun due(history: History): Checkin? =
      checkinDue(history, settings, today, hour = 12, random = 0.9)

  @Test
  fun noneWhenTodayIsTheLatestLoggedDay() {
    assertNull(due(History(active, logsOf(today to listOf("cramps")))))
  }

  private fun logged(flow: FlowLevel?, carried: Boolean, symptoms: List<String> = emptyList()) =
      History(active, mapOf(today to DayLog(today, flow, symptoms, "", carried)))

  @Test
  fun aCarriedFlowAloneDoesNotStopTheCheckin() {
    assertEquals(Checkin.SHARK, due(logged(FlowLevel.MEDIUM, carried = true)))
  }

  @Test
  fun aCarriedDayWithASymptomStopsTheCheckin() {
    assertNull(due(logged(FlowLevel.MEDIUM, carried = true, symptoms = listOf("cramps"))))
  }

  @Test
  fun aFlowThatIsNotCarriedStopsTheCheckin() {
    assertNull(due(logged(FlowLevel.MEDIUM, carried = false)))
  }

  /** As in the web app, which looks at the latest logged day only. */
  @Test
  fun aLaterLoggedDayHidesThatTodayIsLogged() {
    val logs = logsOf(today to listOf("cramps"), day("2025-06-16") to listOf("cramps"))

    assertEquals(Checkin.SHARK, due(History(active, logs)))
  }

  /** The list follows the start and end, which reaches further than "active" does. */
  @Test
  fun aLongOpenSharkWeekStillUsesItsOwnList() {
    val history = History(listOf(SharkWeek(day("2025-05-01"), end = null)))
    val more = Settings(checkin = CheckinMode.MORE)

    assertEquals(Checkin.SHARK, checkinDue(history, more, today, hour = 12, random = 0.1))
    assertNull(due(history))
  }
}
