package dev.alinanova.tidalwatch.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import androidx.work.WorkManager
import java.time.ZonedDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch

/**
 * What the widget takes from the phone: whether one is placed, and the drawing of all of them.
 * Tests give their own, to count the calls.
 */
internal class WidgetSources(
    context: Context,
    val placed: suspend () -> Boolean = {
      GlanceAppWidgetManager(context.applicationContext)
          .getGlanceIds(TidalWidget::class.java)
          .isNotEmpty()
    },
    val redraw: suspend () -> Unit = { TidalWidget().updateAll(context.applicationContext) },
)

/**
 * Keeps the widget true to what is stored, and runs nothing while none is placed. Building it
 * touches no file.
 *
 * It is told of every change by [follow]: the queue of saves counts each finished block, which
 * covers the logs and the settings; "Delete everything" and a restored backup say so on their own,
 * and so does the app lock, whose files are not saved through the queue. The phone's language is
 * the app's, so a change of it comes with the broadcast of [clockChanged].
 */
internal class WidgetRefresh(
    private val sources: WidgetSources,
    workManager: () -> WorkManager,
    now: () -> ZonedDateTime,
    private val scope: CoroutineScope,
) {
  /** The job of the day change. */
  val day = WidgetDayScheduler(workManager, now)

  private var following: Job? = null

  /**
   * Draws the widget again after each signal in [changes], and not for each of a burst: a signal
   * that comes while a drawing is under way brings one more drawing after it. Calling it again does
   * nothing while that works. A drawing that fails is dropped; the next change tries again.
   */
  fun follow(changes: Flow<Unit>) {
    if (following?.isActive == true) return
    following = scope.launch { changes.conflate().collect { quietly { redrawIfPlaced() } } }
  }

  /** Draws every placed widget again, or does nothing when none is placed. */
  suspend fun redrawIfPlaced() {
    if (sources.placed()) sources.redraw()
  }

  /**
   * When the app is opened: the job is there exactly while a widget is placed, so one left by a
   * change that was cut short is taken away, and a missing one is made.
   */
  suspend fun reconcile() {
    if (sources.placed()) day.schedule() else day.cancel()
  }

  /** The first widget was placed. [done] is called when this has ended, and always. */
  fun enabled(done: () -> Unit) = run(done) { day.schedule() }

  /** The last widget was removed. [done] as for [enabled]. */
  fun disabled(done: () -> Unit) = run(done) { day.cancel() }

  /**
   * The clock, the zone or the language changed: the next midnight is somewhere else and the words
   * may be other ones. [done] as for [enabled].
   */
  fun clockChanged(done: () -> Unit) =
      run(done) {
        if (sources.placed()) {
          quietly { day.reaim() }
          sources.redraw()
        }
      }

  /** Runs [step] in the app's scope, quietly, and then calls [done]. */
  private fun run(done: () -> Unit, step: suspend () -> Unit) {
    scope.launch {
      try {
        quietly(step)
      } finally {
        done()
      }
    }
  }
}
