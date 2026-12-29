package dev.alinanova.tidalwatch.ui.common

import dev.alinanova.tidalwatch.core.model.DayLog
import dev.alinanova.tidalwatch.core.model.FlowLevel
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

private val DAY = LocalDate.parse("2024-03-20")

private fun log(flow: FlowLevel?, carried: Boolean = false) =
    DayLog(DAY, flow, listOf("tired"), "a note", carried)

/** What a pick of a flow level does to a day, and to the mark that the flow was carried over. */
class PickedFlowTest {
  @Test
  fun `a pick of another level sets it and clears the mark`() {
    assertEquals(
        log(FlowLevel.HEAVY),
        picked(log(FlowLevel.LIGHT, carried = true), FlowLevel.HEAVY),
    )
    assertEquals(log(FlowLevel.HEAVY), picked(log(FlowLevel.LIGHT), FlowLevel.HEAVY))
    assertEquals(log(FlowLevel.NONE), picked(log(null), FlowLevel.NONE))
  }

  @Test
  fun `the chosen level picked again clears the flow`() {
    assertEquals(log(null), picked(log(FlowLevel.LIGHT), FlowLevel.LIGHT))
  }

  @Test
  fun `on a carried day the first pick of the chosen level keeps it and the next clears it`() {
    val kept = picked(log(FlowLevel.LIGHT, carried = true), FlowLevel.LIGHT)

    assertEquals(log(FlowLevel.LIGHT), kept)
    assertEquals(log(null), picked(kept, FlowLevel.LIGHT))
  }
}
