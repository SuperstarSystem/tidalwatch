package dev.alinanova.tidalwatch.carry

import dev.alinanova.tidalwatch.core.model.DayLog
import dev.alinanova.tidalwatch.core.predict.carriedFlow
import dev.alinanova.tidalwatch.core.repo.LogRepository
import dev.alinanova.tidalwatch.core.repo.SettingsRepository
import java.time.LocalDate
import kotlinx.coroutines.flow.first

/**
 * Copies yesterday's flow into today during a shark week, marked as carried until the user changes
 * or keeps it. Whether a copy is due is `carriedFlow`'s rule; this adds that it is made at most
 * once a day, and writes it.
 *
 * The day of the last copy is kept in the settings, on this phone only (`Settings.lastCarry`). A
 * flow that the user cleared on a day must not come back, and an empty day is not kept, so the day
 * itself cannot remember that a copy was made. The day is stored only when a copy was made.
 *
 * It does not queue itself. Every caller runs [carry] inside the queue of saves (`Writes.write`),
 * whose lock is not reentrant, and after `AppContainer.finishCutShortDelete`, so that nothing is
 * decided from logs that the user asked to delete. The date watch, the reminder check and the
 * widget do so.
 */
class CarryFlow(private val logs: LogRepository, private val settings: SettingsRepository) {
  /** Copies yesterday's flow into [today] if it is due. Run it as the paragraph above says. */
  suspend fun carry(today: LocalDate) {
    if (settings.settings.first().lastCarry == today) return
    val level = carriedFlow(logs.read(), today) ?: return
    logs.updateDay(today) { day ->
      // The day may have got a flow since it was read.
      when {
        day?.flow != null -> day
        day == null -> DayLog(today, level, emptyList(), "", carried = true)
        else -> day.copy(flow = level, carried = true)
      }
    }
    settings.update { it.copy(lastCarry = today) }
  }
}
