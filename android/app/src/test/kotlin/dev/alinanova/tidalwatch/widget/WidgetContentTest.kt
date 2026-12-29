package dev.alinanova.tidalwatch.widget

import android.content.Context
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.testing.unit.GlanceAppWidgetUnitTest
import androidx.glance.appwidget.testing.unit.hasRunCallbackClickAction
import androidx.glance.appwidget.testing.unit.hasStartActivityClickAction
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasContentDescription
import androidx.glance.testing.unit.hasText
import dev.alinanova.tidalwatch.MainActivity
import dev.alinanova.tidalwatch.core.model.FlowLevel
import dev.alinanova.tidalwatch.core.model.ThemeName
import dev.alinanova.tidalwatch.ui.home.HomeStatus
import dev.alinanova.tidalwatch.ui.home.StatusWords
import java.time.LocalDate
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

private val TODAY = LocalDate.parse("2024-03-20")

/** Every status the widget can say, by Home's rule. */
private val ACTIVE = HomeStatus.Active(3, LocalDate.parse("2024-03-18"))

private val SMALL_SIZE = DpSize(249.dp, 170.dp)
private val SHORT_SIZE = DpSize(250.dp, 109.dp)
private val ROW_SIZE = DpSize(250.dp, 110.dp)
private val BUTTON_SIZE = DpSize(250.dp, 170.dp)

private fun shown(
    status: HomeStatus = ACTIVE,
    flow: FlowLevel? = null,
    carried: Boolean = false,
    button: WidgetButton = WidgetButton.ENDED,
) = WidgetLook(WidgetState.Shown(status, flow, carried, button), TODAY, ThemeName.CLASSIC)

private val HIDDEN = WidgetLook(WidgetState.Hidden, TODAY, ThemeName.CLASSIC)

/** A tap carries the level and the day the widget was drawn for. */
private fun tapOf(level: FlowLevel) =
    actionParametersOf(LEVEL_KEY to level.name, DAY_KEY to TODAY.toEpochDay())

private val LEVELS = listOf("none", "spotting", "light", "medium", "heavy")

/** What the widget draws and where a tap on it leads, at each size, in English. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-rUS")
class WidgetContentTest {
  private val context: Context = RuntimeEnvironment.getApplication()

  private fun on(size: DpSize, look: WidgetLook, check: GlanceAppWidgetUnitTest.() -> Unit) =
      runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(size)
        provideComposable { WidgetContent(look) }
        check()
      }

  private val sizes = listOf(SMALL_SIZE, SHORT_SIZE, ROW_SIZE, BUTTON_SIZE)

  // Hidden

  @Test
  fun `hidden shows only the name and Open to see, at every size`() {
    for (size in sizes) {
      on(size, HIDDEN) {
        onNode(hasText("Tidal Watch")).assertExists()
        onNode(hasText("Open to see")).assertExists()
        for (level in LEVELS) onNode(hasText(level)).assertDoesNotExist()
        onNode(hasText("Shark week started")).assertDoesNotExist()
        onNode(hasText("Shark week ended")).assertDoesNotExist()
        for (level in FlowLevel.entries) onNode(hasRunCallbackClickAction<FlowTap>(tapOf(level)))
            .assertDoesNotExist()
        onNode(hasStartActivityClickAction(MainActivity.comeForwardIntent(context))).assertExists()
      }
    }
  }

  // The status line

  @Test
  fun `a shark week that is on is said as Home says it`() =
      on(SMALL_SIZE, shown(ACTIVE)) { onNode(hasText("Shark week day 3")).assertExists() }

  @Test
  fun `a guess is worded as a guess, as Home words it`() {
    val ahead = HomeStatus.Ahead(9, 7, 11)

    on(SMALL_SIZE, shown(ahead, button = WidgetButton.STARTED)) {
      onNode(hasText("About 9 days until the next shark week")).assertExists()
    }
    for (status in listOf(HomeStatus.MaybeToday, HomeStatus.Late, HomeStatus.LongAgo)) {
      val line = StatusWords(context).of(status).first
      on(SMALL_SIZE, shown(status, button = WidgetButton.STARTED)) {
        onNode(hasText(line)).assertExists()
      }
    }
  }

  @Test
  fun `the status line opens the app`() =
      on(SMALL_SIZE, shown()) {
        onNode(hasStartActivityClickAction(MainActivity.comeForwardIntent(context))).assertExists()
      }

  // The flow row

  @Test
  fun `the status line alone under 250 by 110`() {
    for (size in listOf(SMALL_SIZE, SHORT_SIZE)) {
      on(size, shown(flow = FlowLevel.LIGHT, carried = true)) {
        onNode(hasText("Shark week day 3")).assertExists()
        for (level in LEVELS) onNode(hasText(level)).assertDoesNotExist()
        for (level in FlowLevel.entries) onNode(hasRunCallbackClickAction<FlowTap>(tapOf(level)))
            .assertDoesNotExist()
        onNode(hasText("Same as yesterday")).assertDoesNotExist()
        onNode(hasText("Shark week ended")).assertDoesNotExist()
      }
    }
  }

  @Test
  fun `from 250 by 110 there are five targets and no button`() =
      on(ROW_SIZE, shown(flow = FlowLevel.LIGHT)) {
        for (level in LEVELS) onNode(hasText(level)).assertExists()
        for (level in FlowLevel.entries) {
          onNode(hasRunCallbackClickAction<FlowTap>(tapOf(level))).assertExists()
        }
        onNode(hasText("Shark week ended")).assertDoesNotExist()
      }

  @Test
  fun `the chosen level says selected`() =
      on(ROW_SIZE, shown(flow = FlowLevel.LIGHT)) {
        onNode(hasContentDescription("light, selected")).assertExists()
        onNode(hasContentDescription("none")).assertExists()
        onNode(hasContentDescription("heavy")).assertExists()
        onNode(hasContentDescription("light, selected, same as yesterday")).assertDoesNotExist()
        onNode(hasText("Same as yesterday")).assertDoesNotExist()
      }

  @Test
  fun `no flow today has no level selected`() =
      on(ROW_SIZE, shown(flow = null)) {
        for (level in LEVELS) onNode(hasContentDescription(level)).assertExists()
      }

  @Test
  fun `a carried level says so to a screen reader and in a line of its own`() =
      on(ROW_SIZE, shown(flow = FlowLevel.MEDIUM, carried = true)) {
        onNode(hasContentDescription("medium, selected, same as yesterday")).assertExists()
        onNode(hasText("Same as yesterday")).assertExists()
      }

  // The button

  @Test
  fun `from 250 by 170 the button says ended during a shark week`() =
      on(BUTTON_SIZE, shown(button = WidgetButton.ENDED)) {
        onNode(hasText("Shark week ended")).assertExists()
        onNode(hasText("Shark week started")).assertDoesNotExist()
        onNode(hasStartActivityClickAction(MainActivity.openStartOrEndIntent(context)))
            .assertExists()
      }

  @Test
  fun `and started between shark weeks`() =
      on(BUTTON_SIZE, shown(HomeStatus.NoStart, button = WidgetButton.STARTED)) {
        onNode(hasText("Shark week started")).assertExists()
        onNode(hasText("Shark week ended")).assertDoesNotExist()
      }

  @Test
  fun `the wallpaper theme draws as well`() = runGlanceAppWidgetUnitTest {
    setContext(context)
    setAppWidgetSize(BUTTON_SIZE)
    provideComposable { WidgetContent(shown().copy(theme = ThemeName.WALLPAPER)) }
    onNode(hasText("Shark week day 3")).assertExists()
  }
}
