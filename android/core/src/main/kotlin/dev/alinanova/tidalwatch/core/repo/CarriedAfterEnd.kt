package dev.alinanova.tidalwatch.core.repo

import dev.alinanova.tidalwatch.core.model.DayLog
import dev.alinanova.tidalwatch.core.model.SharkWeek
import java.time.LocalDate

/**
 * The days that a shark week with the end [end] leaves with a flow nobody logged: those of [days]
 * after [end] that are still marked carried, up to the start of the next shark week in [weeks], if
 * there is one (a carried day in that one is its own). [weeks] are the other shark weeks, not the
 * one that ends.
 */
fun carriedAfterEnd(
    days: Collection<DayLog>,
    weeks: List<SharkWeek>,
    end: LocalDate,
): List<DayLog> {
  val next = weeks.map { it.start }.filter { it > end }.minOrNull()
  return days.filter { it.carried && it.date > end && (next == null || it.date < next) }
}

/** The day with its carried flow taken away: what else is on it stays. */
fun DayLog.withoutCarriedFlow(): DayLog = copy(flow = null, carried = false)
