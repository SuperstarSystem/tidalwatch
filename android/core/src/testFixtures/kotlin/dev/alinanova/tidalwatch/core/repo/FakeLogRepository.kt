package dev.alinanova.tidalwatch.core.repo

import dev.alinanova.tidalwatch.core.model.DayLog
import dev.alinanova.tidalwatch.core.model.History
import dev.alinanova.tidalwatch.core.model.SharkWeek
import dev.alinanova.tidalwatch.core.model.asKept
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** A [LogRepository] that keeps everything in memory, starting with [initial]. */
class FakeLogRepository(initial: History = History()) : LogRepository {
  private val state = MutableStateFlow(initial.asKept())

  override val history: Flow<History> = state.asStateFlow()

  override suspend fun read(): History = state.value

  override suspend fun saveDay(log: DayLog) = updateDay(log.date) { log }

  override suspend fun updateDay(date: LocalDate, change: (DayLog?) -> DayLog?) =
      edit(
          logs = { logs ->
            val next = change(logs[date])
            require(next == null || next.date == date) { "A changed day must keep its date" }
            val kept = next?.asKept()
            if (kept == null) logs - date else logs + (date to kept)
          }
      )

  override suspend fun clearDay(date: LocalDate) = edit(logs = { it - date })

  override suspend fun addStart(date: LocalDate) = edit { weeks ->
    if (weeks.any { it.start == date }) weeks else weeks + SharkWeek(date, null)
  }

  override suspend fun setEnd(start: LocalDate, end: LocalDate?) {
    val known = state.value.sharkWeeks.any { it.start == start }
    edit(
        sharkWeeks = { weeks ->
          weeks.map { if (it.start == start) SharkWeek(start, end) else it }
        },
        logs = { logs ->
          if (known && end != null) droppingCarried(logs, setOf(start), end) else logs
        },
    )
  }

  override suspend fun changeSharkWeek(
      oldStart: LocalDate?,
      newStart: LocalDate,
      end: LocalDate?,
  ) =
      edit(
          sharkWeeks = { weeks ->
            weeks.filterNot { it.start == oldStart || it.start == newStart } +
                SharkWeek(newStart, end)
          },
          logs = { logs ->
            if (end != null) droppingCarried(logs, setOfNotNull(oldStart, newStart), end) else logs
          },
      )

  override suspend fun removeSharkWeek(start: LocalDate) = edit { weeks ->
    weeks.filterNot { it.start == start }
  }

  override suspend fun markNotStart(dates: Collection<LocalDate>) = edit(notStart = { it + dates })

  override suspend fun replaceAll(history: History) {
    state.value = history.asKept()
  }

  override suspend fun deleteEverything() = replaceAll(History())

  /**
   * [logs] without the carried flow that the end [end] of the shark week that has one of [starts]
   * leaves.
   */
  private fun droppingCarried(
      logs: Map<LocalDate, DayLog>,
      starts: Set<LocalDate>,
      end: LocalDate,
  ): Map<LocalDate, DayLog> {
    val others = state.value.sharkWeeks.filter { it.start !in starts }
    return carriedAfterEnd(logs.values, others, end).fold(logs) { kept, day ->
      val next = day.withoutCarriedFlow().asKept()
      if (next == null) kept - day.date else kept + (day.date to next)
    }
  }

  /** Changes the parts that are named and keeps the others. */
  private fun edit(
      logs: (Map<LocalDate, DayLog>) -> Map<LocalDate, DayLog> = { it },
      notStart: (Set<LocalDate>) -> Set<LocalDate> = { it },
      sharkWeeks: (List<SharkWeek>) -> List<SharkWeek> = { it },
  ) = state.update { History(sharkWeeks(it.sharkWeeks), logs(it.logs), notStart(it.notStart)) }
}
