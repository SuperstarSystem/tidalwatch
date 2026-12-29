package dev.alinanova.tidalwatch.carry

import dev.alinanova.tidalwatch.ui.common.Writes
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Carries the flow into each new day while the app is in use: at once for today, and again when the
 * date changes. Once started it is never stopped, so it also carries at midnight while the process
 * lives in the background (harmless: the reminder job would carry anyway).
 *
 * It is started when the app is first opened, not with the process: the date flow emits with no
 * screen, and the work of a closed app is the reminder check's. [finish] is what must be over
 * before logs are read, a delete that was cut short. Each date goes through [writes], as
 * [CarryFlow] asks.
 *
 * Nobody asked for the copy, so a carry that fails says nothing: it is not a save of the user's
 * that was lost, and the screens have their own words for logs that cannot be read.
 */
internal class CarryWatch(
    private val carry: CarryFlow,
    private val today: Flow<LocalDate>,
    private val writes: Writes,
    private val finish: suspend () -> Unit,
    private val scope: CoroutineScope,
) {
  private val job =
      scope.launch(start = CoroutineStart.LAZY) {
        today.distinctUntilChanged().collect { date ->
          finish()
          writes.write { quietly { carry.carry(date) } }
        }
      }

  /** Starts the watch; later calls do nothing. */
  fun start() {
    job.start()
  }
}

/** Runs [step], and drops what it fails with, unless it is the watch itself that is stopped. */
private suspend fun quietly(step: suspend () -> Unit) {
  try {
    step()
  } catch (expected: Exception) {
    currentCoroutineContext().ensureActive()
  }
}
