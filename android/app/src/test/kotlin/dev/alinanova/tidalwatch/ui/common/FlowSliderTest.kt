package dev.alinanova.tidalwatch.ui.common

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.LayoutDirection
import dev.alinanova.tidalwatch.core.model.DayLog
import dev.alinanova.tidalwatch.core.model.FlowLevel
import dev.alinanova.tidalwatch.core.model.ThemeName
import dev.alinanova.tidalwatch.ui.theme.TidalTheme
import dev.alinanova.tidalwatch.ui.theme.fontSizeRule
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val TRACK = "Flow"

/** The flow slider on a 360 dp phone, where its five words sit under their stops. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rUS-w360dp-h800dp-420dpi")
class FlowSliderTest {
  @get:Rule val compose = createComposeRule()

  private val picks = mutableListOf<FlowLevel>()
  private var keeps = 0
  private var flow by mutableStateOf<FlowLevel?>(null)
  private var carried by mutableStateOf(false)

  private fun show(direction: LayoutDirection = LayoutDirection.Ltr) {
    compose.setContent {
      CompositionLocalProvider(LocalLayoutDirection provides direction) {
        TidalTheme(ThemeName.CLASSIC) { FlowSlider(flow, carried, { picks += it }, { keeps++ }) }
      }
    }
  }

  private fun track() = compose.onNodeWithContentDescription(TRACK)

  /** Where the stop of [level] is on the track: under its word. */
  private fun stop(level: FlowLevel, rtl: Boolean = false): Offset {
    val bounds = track().fetchSemanticsNode().boundsInRoot
    val cell = bounds.width / FlowLevel.entries.size
    val index = if (rtl) FlowLevel.entries.lastIndex - level.ordinal else level.ordinal
    return Offset(cell * (index + 0.5f), bounds.height / 2)
  }

  private fun tapStop(level: FlowLevel) = track().performTouchInput { click(stop(level)) }

  @Test
  fun `every stop is reached by a tap on the track`() {
    show()
    for (level in FlowLevel.entries) tapStop(level)

    assertEquals(FlowLevel.entries, picks)
  }

  @Test
  fun `every word picks its level`() {
    show()
    for (level in FlowLevel.entries) compose.onNodeWithText(level.key).performClick()

    assertEquals(FlowLevel.entries, picks)
  }

  @Test
  fun `a drag sends one pick, when it ends`() {
    flow = FlowLevel.NONE
    show()
    val ends = stop(FlowLevel.HEAVY)
    track().performTouchInput {
      down(stop(FlowLevel.NONE))
      moveTo(stop(FlowLevel.LIGHT))
      moveTo(stop(FlowLevel.MEDIUM))
      assertTrue(picks.isEmpty())
      moveTo(ends)
      assertTrue(picks.isEmpty())
      up()
    }

    assertEquals(listOf(FlowLevel.HEAVY), picks)
  }

  @Test
  fun `a swipe from stop to stop is one pick`() {
    show()
    track().performTouchInput { swipe(stop(FlowLevel.NONE), stop(FlowLevel.LIGHT)) }

    assertEquals(listOf(FlowLevel.LIGHT), picks)
  }

  @Test
  fun `a drag back to where it began picks nothing`() {
    flow = FlowLevel.LIGHT
    show()
    track().performTouchInput {
      down(stop(FlowLevel.LIGHT))
      moveTo(stop(FlowLevel.HEAVY))
      moveTo(stop(FlowLevel.LIGHT))
      up()
    }

    assertTrue(picks.isEmpty())
  }

  @Test
  fun `none is chosen from not logged by its word, the first stop and a drag to it`() {
    show()
    compose.onNodeWithText("none").performClick()
    tapStop(FlowLevel.NONE)
    track().performTouchInput { swipe(stop(FlowLevel.HEAVY), stop(FlowLevel.NONE)) }

    assertEquals(List(3) { FlowLevel.NONE }, picks)
  }

  @Test
  fun `the chosen word again sends the same level`() {
    flow = FlowLevel.MEDIUM
    show()
    compose.onNodeWithText("medium").performClick()
    tapStop(FlowLevel.MEDIUM)

    assertEquals(listOf(FlowLevel.MEDIUM, FlowLevel.MEDIUM), picks)
  }

  @Test
  fun `the chosen word is selected, and none is when nothing is chosen`() {
    flow = FlowLevel.LIGHT
    show()

    compose.onNodeWithText("light").assertIsSelected()
    compose.onNodeWithText("none").assertIsNotSelected()

    flow = null
    compose.waitForIdle()
    for (level in FlowLevel.entries) compose.onNodeWithText(level.key).assertIsNotSelected()
  }

  @Test
  fun `a screen reader hears the word, and no number`() {
    flow = FlowLevel.HEAVY
    show()

    fun state() =
        track().fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)
    assertEquals("heavy", state())
    flow = null
    compose.waitForIdle()
    assertEquals("Nothing chosen", state())

    val ranges =
        compose
            .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
            .fetchSemanticsNodes(atLeastOneRootRequired = false)
    assertTrue(ranges.isEmpty())
    val setProgress =
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
    assertTrue(setProgress.fetchSemanticsNodes(atLeastOneRootRequired = false).isEmpty())
  }

  @Test
  fun `the actions step to the next word`() {
    flow = FlowLevel.LIGHT
    show()
    val actions = track().fetchSemanticsNode().config[SemanticsActions.CustomActions]

    assertEquals(listOf("Lighter", "Heavier"), actions.map { it.label })
    compose.runOnIdle {
      actions[0].action()
      actions[1].action()
    }
    assertEquals(listOf(FlowLevel.SPOTTING, FlowLevel.MEDIUM), picks)
  }

  @Test
  fun `none is at the start side, which is the right in a right-to-left language`() {
    show(LayoutDirection.Rtl)

    val none = compose.onNodeWithText("none").fetchSemanticsNode().boundsInRoot
    val heavy = compose.onNodeWithText("heavy").fetchSemanticsNode().boundsInRoot
    assertTrue(none.left > heavy.left)
  }

  @Test
  fun `in a right-to-left language a tap on a stop picks the word under it`() {
    show(LayoutDirection.Rtl)
    for (level in FlowLevel.entries) track().performTouchInput { click(stop(level, rtl = true)) }

    assertEquals(FlowLevel.entries, picks)
  }

  @Test
  fun `the carried sentence and Keep it show only when carried`() {
    show()
    compose.onNodeWithText("Keep it").assertDoesNotExist()
    compose
        .onNodeWithText("Same as yesterday. Change it if today is different, or keep it.")
        .assertDoesNotExist()

    flow = FlowLevel.MEDIUM
    carried = true
    compose.waitForIdle()
    compose
        .onNodeWithText("Same as yesterday. Change it if today is different, or keep it.")
        .assertExists()
    compose.onNodeWithText("Keep it").performClick()

    assertEquals(1, keeps)
    assertTrue(picks.isEmpty())
  }

  @Test
  fun `with the picking rule, a second tap clears the flow and a carried one is kept first`() {
    var log =
        DayLog(LocalDate.parse("2024-03-20"), FlowLevel.MEDIUM, emptyList(), "", carried = true)
    compose.setContent {
      TidalTheme(ThemeName.CLASSIC) {
        FlowSlider(log.flow, log.carried, { log = picked(log, it) }, {})
      }
    }

    compose.onNodeWithText("medium").performClick()
    assertEquals(DayLog(log.date, FlowLevel.MEDIUM, emptyList(), ""), log)
    compose.onNodeWithText("medium").performClick()
    assertNull(log.flow)
    compose.onNodeWithText("none").performClick()
    assertEquals(FlowLevel.NONE, log.flow)
  }
}

/** At the largest font on a 360 dp phone the words no longer fit under their stops. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rUS-w360dp-h2000dp-420dpi")
class FlowSliderLargeFontTest {
  @get:Rule(order = 0) val fontSize = fontSizeRule { true }

  @get:Rule(order = 1) val compose = createComposeRule()

  @Test
  fun `the words wrap below the track, whole, apart, and each one picks its level`() {
    val picks = mutableListOf<FlowLevel>()
    compose.setContent {
      TidalTheme(ThemeName.CLASSIC) { FlowSlider(FlowLevel.LIGHT, false, { picks += it }, {}) }
    }

    val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
    val words =
        FlowLevel.entries.map { compose.onNodeWithText(it.key).fetchSemanticsNode().boundsInRoot }
    for (word in words) assertTrue(
        "$word is inside $root",
        word.left >= 0f && word.right <= root.right,
    )
    for ((i, a) in words.withIndex()) {
      for (b in words.drop(i + 1)) assertFalse("$a and $b overlap", a.overlaps(b))
    }
    for (level in FlowLevel.entries) compose.onNodeWithText(level.key).performClick()
    assertEquals(FlowLevel.entries, picks)
  }
}
