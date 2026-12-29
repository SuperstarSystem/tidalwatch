package dev.alinanova.tidalwatch.core.model

import java.time.LocalDate

/**
 * What was logged for one day. [flow] is null when it was not logged. [carried] is true only for a
 * flow the app copied from yesterday and that the user has not yet changed or kept.
 */
data class DayLog(
    val date: LocalDate,
    val flow: FlowLevel?,
    val symptoms: List<String>,
    val note: String,
    val carried: Boolean = false,
) {
  val hasFlow: Boolean
    get() = flow != null && flow != FlowLevel.NONE

  /**
   * True when nothing at all is logged. Such a day is not kept. [FlowLevel.NONE] is something
   * logged, and so is a note of spaces.
   */
  val isEmpty: Boolean
    get() = flow == null && symptoms.isEmpty() && note.isEmpty()

  /**
   * True when the user looked at this day: it has symptoms, a note, or a flow that was not only
   * copied by the app. A day with just a carried flow is still kept, but it was not looked at.
   */
  val countsAsLogged: Boolean
    get() = symptoms.isNotEmpty() || note.isNotEmpty() || (flow != null && !carried)
}
