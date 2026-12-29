package dev.alinanova.tidalwatch.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.alinanova.tidalwatch.core.model.FlowLevel
import dev.alinanova.tidalwatch.core.model.ThemeName
import dev.alinanova.tidalwatch.core.predict.factOfDay
import dev.alinanova.tidalwatch.ui.shell.AppShell
import dev.alinanova.tidalwatch.ui.shell.ShellLook
import dev.alinanova.tidalwatch.ui.shell.Tab
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Home fits one screen on a Pixel 6 in every status: 411 x 914 dp at 420 dpi, font scale 1.0, with
 * the app's own top bar and navigation bar around it (the real [AppShell]). Robolectric has no
 * system bars, so they are taken off the room by hand: [STATUS_BAR] and [SYSTEM_NAVIGATION] are the
 * Pixel 6's status bar and its gesture navigation area. The state is the busiest that the rule
 * allows: the flow control showing, three symptoms picked, and no Tips card, start card, heads-up
 * banner, hints or notice. The shark fact is every one of the facts in turn.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-rUS-w411dp-h914dp-420dpi")
class HomeFitsTest {
  @get:Rule val compose = createComposeRule()

  private val statuses =
      listOf(
          HomeStatus.Active(3, HOME_TODAY.minusDays(2)),
          HomeStatus.Ahead(6, 4, 8),
          HomeStatus.MaybeToday,
          HomeStatus.Late,
          HomeStatus.LongAgo,
          HomeStatus.NeedMore,
          HomeStatus.NoStart,
      )

  /** Home with the flow control, whatever the status: a day with a flow logged shows it in any. */
  private fun base(): HomeState {
    val state = homeStateOf(HomeHistories.active)
    return state.copy(
        headsUp = false,
        hintBefore = null,
        hintAfter = null,
        startCard = null,
        sheet = null,
        quick =
            state.quick.copy(
                flows = true,
                flow = FlowLevel.MEDIUM,
                selected = listOf("cramps", "headache", "tiredness"),
            ),
    )
  }

  @Test
  fun `Home is not taller than the room it has, in every status`() {
    var state by mutableStateOf(base())
    lateinit var density: Density
    compose.setContent {
      density = LocalDensity.current
      AppShell(ShellLook(ThemeName.CLASSIC, tide = false, tideLevel = 0.0), Tab.HOME, {}, 0) {
        HomeScreen(state, {})
      }
    }
    val factDays = firstDayOfEachFact()
    val room = with(density) { (STATUS_BAR + SYSTEM_NAVIGATION).roundToPx() }
    var tallest = 0
    var shortest = Int.MAX_VALUE

    for (status in statuses) {
      for (day in factDays) {
        state = base().copy(status = status, today = day)
        compose.waitForIdle()
        val viewport = compose.onNode(hasScrollAction()).fetchSemanticsNode().size.height
        val content = compose.onNodeWithTag(HOME_CONTENT_TAG).fetchSemanticsNode().size.height
        val left = viewport - room - content
        tallest = maxOf(tallest, content)
        shortest = minOf(shortest, left)
        assertTrue("$status on $day: $content px of ${viewport - room} px", left >= 0)
      }
    }
    println("HOME FITS: tallest content $tallest px, least room left $shortest px")
  }

  /** Days, from [HOME_TODAY] on, that between them have each shark fact on Home once. */
  private fun firstDayOfEachFact() =
      generateSequence(HOME_TODAY) { it.plusDays(1) }
          .take(FACT_DAYS)
          .distinctBy { factOfDay(it, FACTS) }
          .toList()

  private companion object {
    val STATUS_BAR = 24.dp
    val SYSTEM_NAVIGATION = 24.dp

    /** The number of facts, and a number of days that reaches every one. */
    const val FACTS = 30
    const val FACT_DAYS = 2_000
  }
}
