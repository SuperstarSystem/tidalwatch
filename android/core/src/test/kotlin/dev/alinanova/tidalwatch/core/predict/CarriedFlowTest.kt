package dev.alinanova.tidalwatch.core.predict

import dev.alinanova.tidalwatch.core.model.DayLog
import dev.alinanova.tidalwatch.core.model.FlowLevel
import dev.alinanova.tidalwatch.core.model.History
import dev.alinanova.tidalwatch.core.model.SharkWeek
import java.time.LocalDate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class CarriedFlowTest {
  private val start = day("2025-06-13")
  private val yesterday = day("2025-06-14")
  private val today = day("2025-06-15")

  private fun flowOn(date: LocalDate, flow: FlowLevel?, carried: Boolean = false) =
      DayLog(date, flow, symptoms = emptyList(), note = "", carried = carried)

  /** A shark week open since [start], with the given logs. */
  private fun history(vararg logs: DayLog, week: SharkWeek = SharkWeek(start, null)) =
      History(listOf(week), logs.associateBy { it.date })

  private val yesterdaysFlow = flowOn(yesterday, FlowLevel.HEAVY)

  @Test
  fun yesterdaysFlowIsCarriedWhenEverythingHolds() {
    assertEquals(FlowLevel.HEAVY, carriedFlow(history(yesterdaysFlow), today))
  }

  @Test
  fun aTodayWithNoFlowButASymptomStillGetsTheFlow() {
    val symptom = DayLog(today, null, listOf("cramps"), "")

    assertEquals(FlowLevel.HEAVY, carriedFlow(history(yesterdaysFlow, symptom), today))
  }

  @Test
  fun nothingWhenNoSharkWeekIsActive() {
    assertNull(carriedFlow(History(logs = mapOf(yesterday to yesterdaysFlow)), today))
    assertNull(
        carriedFlow(history(yesterdaysFlow, week = SharkWeek(start, day("2025-06-14"))), today)
    )
  }

  @Test
  fun nothingOnTheStartDay() {
    val onStart = history(yesterdaysFlow, week = SharkWeek(today, null))

    assertNull(carriedFlow(onStart, today))
  }

  @Test
  fun nothingWhenTodayHasAFlow() {
    assertNull(carriedFlow(history(yesterdaysFlow, flowOn(today, FlowLevel.LIGHT)), today))
  }

  @Test
  fun nothingWhenTodayHasAFlowOfNone() {
    assertNull(carriedFlow(history(yesterdaysFlow, flowOn(today, FlowLevel.NONE)), today))
  }

  @Test
  fun nothingWhenYesterdayHasNoLog() {
    assertNull(carriedFlow(history(), today))
  }

  @Test
  fun nothingWhenYesterdayHasNoFlow() {
    assertNull(carriedFlow(history(flowOn(yesterday, null)), today))
  }

  @Test
  fun nothingWhenYesterdaysFlowIsNone() {
    assertNull(carriedFlow(history(flowOn(yesterday, FlowLevel.NONE)), today))
  }

  @Test
  fun nothingWhenYesterdaysFlowWasItselfCarried() {
    assertNull(carriedFlow(history(flowOn(yesterday, FlowLevel.HEAVY, carried = true)), today))
  }
}
