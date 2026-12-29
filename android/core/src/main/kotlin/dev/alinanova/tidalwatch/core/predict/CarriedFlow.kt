package dev.alinanova.tidalwatch.core.predict

import dev.alinanova.tidalwatch.core.model.FlowLevel
import dev.alinanova.tidalwatch.core.model.History
import java.time.LocalDate

/**
 * The flow to copy from yesterday into [today], or null when there is none to copy. It is copied
 * only when a shark week is active, today is not its first day, today has no flow yet, yesterday
 * has a flow other than none, and yesterday's was not itself only a copy. The last rule keeps a
 * flow nobody looked at from filling day after day.
 *
 * That a copy was already made today is for the caller to check.
 */
fun carriedFlow(history: History, today: LocalDate): FlowLevel? {
  val start = activeStart(history, today)
  val yesterday = history.logs[today.minusDays(1)]
  val copy =
      start != null &&
          start != today &&
          history.logs[today]?.flow == null &&
          yesterday != null &&
          yesterday.hasFlow &&
          !yesterday.carried
  return if (copy) yesterday?.flow else null
}
