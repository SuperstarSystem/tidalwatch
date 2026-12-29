package dev.alinanova.tidalwatch.widget

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.alinanova.tidalwatch.TidalWatchApp
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runInterruptible

internal const val WIDGET_DAY_WORK_NAME = "widget-day"

/** Just after midnight, so that the new date has surely come when the job runs. */
private val AFTER_MIDNIGHT = Duration.ofSeconds(30)

private const val HOURS_BETWEEN_RUNS = 24L

/**
 * The one place that schedules the job of the day change: it exists exactly while a widget is
 * placed. With the phone asleep over midnight nothing else would redraw the widget, and "day 3"
 * left up on the next day is a wrong statement. No alarm, no permission: see "The home-screen
 * widget" in android/CONSTRAINTS.md.
 *
 * As with the reminder job, WorkManager counts a period from the last run as it really happened, so
 * each run ends by aiming the next one at midnight again ([aimNextRun]). [workManager] is asked
 * only when a job is to be changed, as getting it opens its database. [now] is the phone's date,
 * time and zone.
 */
internal class WidgetDayScheduler(
    private val workManager: () -> WorkManager,
    private val now: () -> ZonedDateTime,
) {
  /** Keeps a job that is there, so that opening the app does not push its next run back. */
  suspend fun schedule() {
    val time = now()
    val wait = Duration.between(time, nextMidnightAim(time)).toMillis()
    val request = daily().setInitialDelay(wait, TimeUnit.MILLISECONDS).build()
    runInterruptible(Dispatchers.IO) {
      workManager()
          .enqueueUniquePeriodicWork(
              WIDGET_DAY_WORK_NAME,
              ExistingPeriodicWorkPolicy.KEEP,
              request,
          )
          .result
          .get()
    }
  }

  /** Takes the job away, and returns when that is stored. */
  suspend fun cancel() {
    runInterruptible(Dispatchers.IO) {
      workManager().cancelUniqueWork(WIDGET_DAY_WORK_NAME).result.get()
    }
  }

  /**
   * Sets the run after the one of the job [id], which is running, to the next midnight. This
   * updates the job by its id and never enqueues, so a job that was cancelled meanwhile stays
   * cancelled.
   */
  suspend fun aimNextRun(id: UUID) {
    val next = nextMidnightAim(now()).toInstant().toEpochMilli()
    val request = daily().setId(id).setNextScheduleTimeOverride(next).build()
    runInterruptible(Dispatchers.IO) { workManager().updateWork(request).get() }
  }

  /**
   * After the clock, the zone or the language changed: aims the job that is there at the next
   * midnight of the new clock, or schedules one if none is.
   */
  suspend fun reaim() {
    val id =
        runInterruptible(Dispatchers.IO) {
          workManager()
              .getWorkInfosForUniqueWork(WIDGET_DAY_WORK_NAME)
              .get()
              .firstOrNull { !it.state.isFinished }
              ?.id
        }
    if (id == null) schedule() else aimNextRun(id)
  }

  /** No constraints: the redraw needs no network and no charger. */
  private fun daily(): PeriodicWorkRequest.Builder =
      PeriodicWorkRequestBuilder<WidgetDayWorker>(HOURS_BETWEEN_RUNS, TimeUnit.HOURS)
}

/** The first midnight after [time], on the clock of its zone, and 30 seconds. */
internal fun nextMidnightAim(time: ZonedDateTime): ZonedDateTime {
  val today = time.toLocalDate().atStartOfDay(time.zone).plus(AFTER_MIDNIGHT)
  return if (today.isAfter(time)) today
  else time.toLocalDate().plusDays(1).atStartOfDay(time.zone).plus(AFTER_MIDNIGHT)
}

/**
 * The job of the day change: finishes a delete that was cut short, carries the flow into the new
 * day so that the widget never shows a carried day that is not written, draws the widget again, and
 * aims the next run. It always reports success, as WorkManager writes what a worker throws to the
 * system log, and the next midnight is the retry.
 *
 * The one exception, as for the reminder job: while the phone backs the app up or restores it the
 * process has no [TidalWatchApp], and the job asks to be run again later.
 */
class WidgetDayWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {
  override suspend fun doWork(): Result {
    val container = (applicationContext as? TidalWatchApp)?.container ?: return Result.retry()
    quietly {
      // First, so that nothing is decided from logs that the user asked to delete.
      container.finishCutShortDelete()
      // Inside the queue, as CarryFlow asks; a failure is dropped inside it, as CarryWatch does.
      container.writes.write { quietly { container.carryFlow.carry(LocalDate.now()) } }.join()
      container.widget.redrawIfPlaced()
    }
    quietly { container.widget.day.aimNextRun(id) }
    return Result.success()
  }
}

/** Runs [step] and drops everything it fails with, except being stopped. */
// Nothing may be thrown out of the worker, and there is no log to write it to.
internal suspend fun quietly(step: suspend () -> Unit) {
  try {
    step()
  } catch (expected: Throwable) {
    currentCoroutineContext().ensureActive()
  }
}
