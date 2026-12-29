package dev.alinanova.tidalwatch.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import dev.alinanova.tidalwatch.core.model.FlowLevel
import dev.alinanova.tidalwatch.core.model.ThemeName
import dev.alinanova.tidalwatch.ui.theme.NAMED_THEMES
import dev.alinanova.tidalwatch.ui.theme.SCREENSHOT_DEVICE
import dev.alinanova.tidalwatch.ui.theme.TidalTheme
import dev.alinanova.tidalwatch.ui.theme.captureGuarded
import dev.alinanova.tidalwatch.ui.theme.fontSizeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The flow slider in every named set, light and dark: nothing chosen, a level, and a carried flow
 * with its sentence and "Keep it". Two of them again with the largest font, where the words wrap.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = SCREENSHOT_DEVICE)
class FlowSliderScreenshotTest(private val shot: Shot) {
  class Shot(val theme: ThemeName, val dark: Boolean, val largeFont: Boolean = false) {
    override fun toString() =
        "flow-slider-" +
            theme.key +
            (if (dark) "-dark" else "-light") +
            (if (largeFont) "-large-font" else "")
  }

  @get:Rule(order = 0) val fontSize = fontSizeRule { shot.largeFont }

  @get:Rule(order = 1) val compose = createComposeRule()

  @Test
  fun picture() {
    compose.setContent {
      TidalTheme(shot.theme, shot.dark) {
        Surface(color = MaterialTheme.colorScheme.background) {
          Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(28.dp)) {
            FlowSlider(null, carried = false, {}, {})
            FlowSlider(FlowLevel.NONE, carried = false, {}, {})
            FlowSlider(FlowLevel.LIGHT, carried = false, {}, {})
            FlowSlider(FlowLevel.HEAVY, carried = true, {}, {})
          }
        }
      }
    }

    compose.captureGuarded("$shot.png")
  }

  companion object {
    @JvmStatic
    @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
    fun shots(): List<Shot> =
        NAMED_THEMES.flatMap { listOf(Shot(it, dark = false), Shot(it, dark = true)) } +
            Shot(ThemeName.CLASSIC, dark = false, largeFont = true) +
            Shot(ThemeName.TRANS, dark = true, largeFont = true)
  }
}
