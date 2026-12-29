package dev.alinanova.tidalwatch.ui.log

import dev.alinanova.tidalwatch.core.lists.DEFAULT_SYMPTOMS
import dev.alinanova.tidalwatch.core.lists.SymptomGroup
import dev.alinanova.tidalwatch.core.lists.groupSymptoms
import dev.alinanova.tidalwatch.core.model.DayLog
import dev.alinanova.tidalwatch.core.model.History
import dev.alinanova.tidalwatch.core.model.Settings
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class LogStateOfTest {
  private val day = LocalDate.of(2026, 3, 10)

  @Test
  fun `a stored name in no group and not in the user's own list is offered under Your own`() {
    val log = DayLog(day, null, listOf("old word"), "")
    val state =
        logState(
            History(logs = mapOf(day to log)),
            Settings(customSymptoms = emptyList()),
            ShownDays(today = day, shown = day),
            typed = null,
            asked = null,
        )

    assertEquals(DEFAULT_SYMPTOMS + "old word", state.symptoms)
    val own =
        groupSymptoms(state.symptoms, state.selected).single { it.group == SymptomGroup.YOUR_OWN }
    assertEquals(listOf("old word"), own.names)
    assertEquals(1, own.picked)
  }
}
