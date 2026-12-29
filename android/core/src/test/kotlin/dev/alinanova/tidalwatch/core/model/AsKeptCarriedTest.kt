package dev.alinanova.tidalwatch.core.model

import java.time.LocalDate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AsKeptCarriedTest {
  private val date = LocalDate.parse("2025-06-15")

  private fun log(flow: FlowLevel?, carried: Boolean) =
      DayLog(date, flow, listOf("cramps"), "", carried)

  @Test
  fun aFlowStaysCarried() {
    assertEquals(true, log(FlowLevel.LIGHT, carried = true).asKept()?.carried)
  }

  @Test
  fun noFlowOrNoneIsNeverCarried() {
    assertEquals(false, log(null, carried = true).asKept()?.carried)
    assertEquals(false, log(FlowLevel.NONE, carried = true).asKept()?.carried)
  }
}
