package dev.alinanova.tidalwatch.carry

import dev.alinanova.tidalwatch.ui.common.Writes
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Carries the flow into each new day while the app is in use: at once for today, and again when the
 * date changes, also at midnight with the app in front.
 *
 * It is started when the app is first opened, not with the process: the date flow emits with no
 * screen, and the work of a closed app is the reminder check's. [finish] is what must be over
 * before logs are read, a delete that was cut short. Each date goes through [writes], as
 * [CarryFlow] asks.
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
          writes.write { carry.carry(date) }
        }
      }

  /** Starts the watch; later calls do nothing. */
  fun start() {
    job.start()
  }
}
