package dev.alinanova.tidalwatch.lock

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HeldForUnlockTest {
  @Test
  fun `a tap on the widget's button is held until it is taken, and taken once`() {
    val held = HeldForUnlock()
    assertFalse(held.takeStartOrEnd())

    held.openStartOrEnd()
    assertTrue(held.startOrEndAsked.value)

    assertTrue(held.takeStartOrEnd())
    assertFalse(held.takeStartOrEnd())
    assertFalse(held.startOrEndAsked.value)
  }

  @Test
  fun `a second tap while the first is held is still one`() {
    val held = HeldForUnlock()

    held.openStartOrEnd()
    held.openStartOrEnd()

    assertTrue(held.takeStartOrEnd())
    assertFalse(held.takeStartOrEnd())
  }
}
