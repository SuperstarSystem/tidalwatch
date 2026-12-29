package dev.alinanova.tidalwatch.ui.common

import dev.alinanova.tidalwatch.core.model.DayLog
import dev.alinanova.tidalwatch.core.model.FlowLevel
import dev.alinanova.tidalwatch.core.model.History
import dev.alinanova.tidalwatch.core.repo.LogRepository
import java.time.LocalDate

/**
 * A pick of [level] for the flow of [day]: the web app's `toggleFlow`. The chosen level picked
 * again clears the flow, except on a day still marked carried, where the first pick keeps the flow
 * and only clears the mark (the next one clears the flow). Any pick means the user has looked at
 * the flow, so the day is not carried afterwards.
 */
suspend fun LogRepository.toggleFlow(day: LocalDate, level: FlowLevel) =
    updateDay(day) { picked(it ?: blankDay(day), level) }

/** [log] after the user picked [level]; see [toggleFlow]. */
internal fun picked(log: DayLog, level: FlowLevel): DayLog =
    when {
      level != log.flow -> log.copy(flow = level, carried = false)
      log.carried -> log.copy(carried = false)
      else -> log.copy(flow = null, carried = false)
    }

/** "Keep it": the flow of [day] stays as it is, and is no longer marked carried. */
suspend fun LogRepository.keepFlow(day: LocalDate) = updateDay(day) { it?.copy(carried = false) }

/** A tap on a symptom chip: the web app's `toggleSym`. */
suspend fun LogRepository.toggleSymptom(day: LocalDate, name: String) =
    updateDay(day) {
      val log = it ?: blankDay(day)
      val had = name in log.symptoms
      log.copy(symptoms = if (had) log.symptoms - name else log.symptoms + name)
    }

/** Logs a symptom for the day, or leaves it logged: it is never taken off. */
suspend fun LogRepository.addSymptom(day: LocalDate, name: String) =
    updateDay(day) {
      val log = it ?: blankDay(day)
      if (name in log.symptoms) log else log.copy(symptoms = log.symptoms + name)
    }

/** Keeps the note as typed, and the rest of the day as it is. */
suspend fun LogRepository.saveNote(day: LocalDate, note: String) =
    updateDay(day) { (it ?: blankDay(day)).copy(note = note) }

/**
 * What follows a change to [day], in the same place in the queue of saves: a splash if the day is
 * still logged. Gives the history with the change in it.
 */
suspend fun LogRepository.afterTap(day: LocalDate, splashes: Splashes): History {
  val history = readAfterSave()
  if (day in history.logs) splashes.show()
  return history
}

private fun blankDay(day: LocalDate) = DayLog(day, null, emptyList(), "")
