package dev.alinanova.tidalwatch.widget

import dev.alinanova.tidalwatch.core.repo.LogRepository
import dev.alinanova.tidalwatch.core.repo.SettingsRepository
import dev.alinanova.tidalwatch.lock.LockStore
import dev.alinanova.tidalwatch.lock.StoredLock
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/**
 * Whether the widget must hide what it knows: the lock's file holds a lock, or the mark says that
 * the logs came back without it (the app locks then), or either cannot be read. Read only: unlike
 * `LockKeeper.read`, it changes no mark and no note.
 */
internal suspend fun widgetLocked(store: LockStore): Boolean =
    try {
      when (val stored = store.read()) {
        is StoredLock.Holds -> stored.record.on || store.marked()
        StoredLock.Absent -> store.marked()
        StoredLock.Unreadable -> true
      }
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      true
    }

/**
 * The widget's state for [today], read from what is stored now (the container's `logs`, `settings`
 * and `lockStore`). The logs are read once, not watched: the history flow may wait for ever. A
 * failure is not said: it hides the widget.
 */
internal suspend fun readWidgetState(
    logs: LogRepository,
    settings: SettingsRepository,
    lock: LockStore,
    today: LocalDate,
): WidgetState =
    widgetState(
        history = unreadable { logs.read() },
        settings = unreadable { settings.settings.first() },
        locked = widgetLocked(lock),
        today = today,
    )

private suspend fun <T : Any> unreadable(read: suspend () -> T): T? =
    try {
      read()
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      null
    }
