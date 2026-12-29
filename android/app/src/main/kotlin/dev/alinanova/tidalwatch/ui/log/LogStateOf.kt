package dev.alinanova.tidalwatch.ui.log

import dev.alinanova.tidalwatch.core.lists.DEFAULT_SYMPTOMS
import dev.alinanova.tidalwatch.core.model.History
import dev.alinanova.tidalwatch.core.model.Settings
import dev.alinanova.tidalwatch.ui.common.startedQuestion
import java.time.LocalDate

/**
 * The web app's `renderLog`, without the drawing. [typed] is the note being typed, if any, and
 * [asked] the day of the open "did shark week start?", if any.
 */
internal fun logState(
    history: History,
    chosen: Settings,
    days: ShownDays,
    typed: Note?,
    asked: String?,
    resets: Int = 0,
): LogState {
  val log = history.logs[days.shown]
  // A stored name that is in no group and not in the user's own list (after a backup whose
  // settings did not load) is still offered, so that it can be seen and unticked.
  val offered = (DEFAULT_SYMPTOMS + chosen.customSymptoms + log?.symptoms.orEmpty()).distinct()
  val draft = typed?.takeIf { it.day == days.shown }
  return LogState(
      day = days.shown,
      today = days.today,
      flow = log?.flow,
      flowCarried = log?.carried == true,
      symptoms = offered,
      selected = log?.symptoms.orEmpty().toSet(),
      note = draft?.text ?: log?.note.orEmpty(),
      noteUnkept = draft?.unkept == true,
      noteResets = resets,
      question = asked?.let { startedQuestion(history, LocalDate.parse(it)) },
  )
}
