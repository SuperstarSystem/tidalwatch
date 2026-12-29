package dev.alinanova.tidalwatch.widget

import dev.alinanova.tidalwatch.core.model.FlowLevel
import dev.alinanova.tidalwatch.core.model.History
import dev.alinanova.tidalwatch.core.model.Settings
import dev.alinanova.tidalwatch.ui.home.HomeStatus
import dev.alinanova.tidalwatch.ui.home.homeStatus
import java.time.LocalDate

/** The one button of the widget, by Home's rule: "ended" while a shark week is on. */
internal enum class WidgetButton {
  STARTED,
  ENDED,
}

/**
 * What the home-screen widget draws, with no Android in it. A widget sits where others can see it,
 * so it shows nothing of the user's data when the app lock is on or something cannot be read.
 */
internal sealed interface WidgetState {
  /** Only the app's name and "Open to see". The reason is not kept: the widget does not tell. */
  data object Hidden : WidgetState

  /** [flow] is today's, and [carried] says it came over from yesterday. */
  data class Shown(
      val status: HomeStatus,
      val flow: FlowLevel?,
      val carried: Boolean,
      val button: WidgetButton,
  ) : WidgetState
}

/**
 * The widget's state for [today]. A null [history], [settings] or [locked] could not be read, and
 * hides everything, as does a lock. Nothing shown depends on the settings yet: they are read so
 * that a phone whose settings cannot be read says nothing, as the app's own screens would not draw.
 */
internal fun widgetState(
    history: History?,
    settings: Settings?,
    locked: Boolean?,
    today: LocalDate,
): WidgetState {
  if (history == null || settings == null || locked != false) return WidgetState.Hidden
  val status = homeStatus(history, today)
  val log = history.logs[today]
  return WidgetState.Shown(
      status = status,
      flow = log?.flow,
      carried = log?.carried == true,
      button = if (status is HomeStatus.Active) WidgetButton.ENDED else WidgetButton.STARTED,
  )
}
