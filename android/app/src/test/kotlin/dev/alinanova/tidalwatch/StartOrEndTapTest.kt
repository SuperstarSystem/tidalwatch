package dev.alinanova.tidalwatch

import android.content.Intent
import dev.alinanova.tidalwatch.core.model.History
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Test

/** What a tap on the widget's button does to the app: closed, locked, turned or reopened. */
internal class StartOrEndTapTest : LockedAppTest() {
  private fun noSharkWeek() = runBlocking { container.logs.replaceAll(History()) }

  private fun tapped() = MainActivity.openStartOrEndIntent(app)

  private fun startSheetShown() = shown(START)

  private fun endSheetShown() = shown(END)

  @Test
  fun `the closed app opens the start sheet, with no lock`() {
    noSharkWeek()

    launch(tapped())

    waitFor(START)
  }

  @Test
  fun `the closed app opens the end sheet while a shark week is on, with no lock`() {
    launch(tapped())

    waitFor(END)
  }

  @Test
  fun `a lock comes first, with nothing of Home behind it, then the start sheet`() {
    noSharkWeek()
    lock()
    launch(tapped())
    waitFor(LOCKED)
    assertNothingBehind(BEHIND + START + END)

    unlock()

    waitFor(START)
  }

  @Test
  fun `after the lock the end sheet opens while a shark week is on`() {
    lock()
    launch(tapped())
    waitFor(LOCKED)
    assertNothingBehind(BEHIND + START + END)

    unlock()

    waitFor(END)
  }

  @Test
  fun `a tap while locked survives a turned phone`() {
    noSharkWeek()
    lock()
    val launched = launch(MainActivity.comeForwardIntent(app))
    waitFor(LOCKED)
    launched.newIntent(tapped())
    launched.recreate()
    waitFor(LOCKED)

    unlock()

    waitFor(START)
  }

  @Test
  fun `a turned phone does not open the sheet again`() {
    noSharkWeek()
    val launched = launch(tapped())
    waitFor(START)
    tap("Cancel")
    compose.waitUntil(TIMEOUT_MILLIS) { !startSheetShown() }

    launched.recreate()
    waitFor("Home")
    settle()

    assertFalse(startSheetShown())
  }

  @Test
  fun `reopened from recents, the app does not open the sheet`() {
    noSharkWeek()

    launch(tapped().addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY))
    waitFor("Home")
    settle()

    assertFalse(startSheetShown())
  }

  @Test
  fun `the sheet opens once, and not again after the app was away`() {
    noSharkWeek()
    launch(tapped())
    waitFor(START)
    tap("Cancel")
    compose.waitUntil(TIMEOUT_MILLIS) { !startSheetShown() }

    leaveFor(1)
    settle()

    assertFalse(startSheetShown())
  }

  @Test
  fun `an intent with the extra false, or with none, opens nothing`() {
    noSharkWeek()
    val launched =
        launch(tapped().putExtra("dev.alinanova.tidalwatch.extra.OPEN_START_OR_END", false))
    waitFor("Home")
    launched.newIntent(Intent(app, MainActivity::class.java))
    settle()

    assertFalse(startSheetShown())
    assertFalse(endSheetShown())
  }

  @Test
  fun `a tap on the open app opens the sheet for the state now`() {
    val launched = launch(MainActivity.comeForwardIntent(app))
    waitFor("Home")

    launched.newIntent(tapped())

    waitFor(END)
  }

  private companion object {
    const val START = "When did it start?"
    const val END = "When did it end?"
  }
}
