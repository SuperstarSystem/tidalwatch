package dev.alinanova.tidalwatch.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import dev.alinanova.tidalwatch.TidalWatchApp
import dev.alinanova.tidalwatch.core.model.FlowLevel
import dev.alinanova.tidalwatch.di.AppContainer
import dev.alinanova.tidalwatch.ui.common.toggleFlow
import java.time.LocalDate
import kotlinx.coroutines.CancellationException

/** The flow level of a tap, by its name. */
internal val LEVEL_KEY = ActionParameters.Key<String>("level")

/** The day the widget was drawn for, as an epoch day. */
internal val DAY_KEY = ActionParameters.Key<Long>("day")

/**
 * A tap on one of the widget's flow levels. It sets that day's flow at once, by the slider's rule,
 * and then draws the widget again, whatever came of it. A process with no container, as during the
 * phone's own backup, does nothing.
 */
class FlowTap : ActionCallback {
  override suspend fun onAction(
      context: Context,
      glanceId: GlanceId,
      parameters: ActionParameters,
  ) = tapFlow(context, parameters, WidgetRedraw::all)

  /** The tap, with [redraw] as the way to draw the widget again, which a test may replace. */
  internal suspend fun tapFlow(
      context: Context,
      parameters: ActionParameters,
      redraw: suspend (Context) -> Unit,
  ) {
    val container = (context.applicationContext as? TidalWatchApp)?.container ?: return
    // Each step quietly: Glance logs what a callback throws, and the log would say what was tapped.
    quietly {
      val day = parameters[DAY_KEY]?.let(LocalDate::ofEpochDay)
      val level = FlowLevel.entries.firstOrNull { it.name == parameters[LEVEL_KEY] }
      if (day != null && level != null) writeFlowTap(container, day, level)
    }
    quietly { redraw(context) }
  }
}

/**
 * Sets the flow of [day] to [level], as the slider does, unless the app is locked now or [day] is
 * no longer [today]: then nothing is written. It waits for its turn in the save queue. A failure
 * writes nothing and says nothing; the widget is drawn again from what is stored.
 */
internal suspend fun writeFlowTap(
    container: AppContainer,
    day: LocalDate,
    level: FlowLevel,
    today: () -> LocalDate = LocalDate::now,
) {
  container.finishCutShortDelete()
  container.writes
      .write {
        // Read again: the lock may have been set, or the day may have changed, since the drawing.
        try {
          if (!widgetLocked(container.lockStore) && today() == day) {
            container.logs.toggleFlow(day, level)
          }
        } catch (e: CancellationException) {
          throw e
        } catch (_: Exception) {
          // Nothing is said: the next drawing shows what is stored.
        }
      }
      .join()
}
