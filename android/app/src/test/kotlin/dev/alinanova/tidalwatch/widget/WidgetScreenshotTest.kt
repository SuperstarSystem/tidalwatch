package dev.alinanova.tidalwatch.widget

import android.app.Activity
import android.graphics.Color
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import dev.alinanova.tidalwatch.core.model.FlowLevel
import dev.alinanova.tidalwatch.core.model.ThemeName
import dev.alinanova.tidalwatch.ui.home.HomeStatus
import dev.alinanova.tidalwatch.ui.theme.SCREENSHOT_DEVICE
import dev.alinanova.tidalwatch.ui.theme.captureGuarded
import dev.alinanova.tidalwatch.words.RIGHT_TO_LEFT
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

private val TODAY = LocalDate.parse("2024-03-20")
private val STARTED = LocalDate.parse("2024-03-18")

private val SMALL = DpSize(180.dp, 60.dp)
private val ROW = DpSize(250.dp, 110.dp)
private val BUTTON = DpSize(250.dp, 170.dp)

/**
 * The widget as the launcher draws it: Glance's RemoteViews applied to a view of the widget's own
 * size, on a plain gray backdrop for the wallpaper. Made-up data.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = SCREENSHOT_DEVICE)
class WidgetScreenshotTest internal constructor(private val shot: Shot) {
  internal class Shot(
      val name: String,
      val size: DpSize,
      val state: WidgetState,
      val theme: ThemeName = ThemeName.CLASSIC,
      val dark: Boolean = false,
      val language: String? = null,
  ) {
    override fun toString() = "widget-$name"
  }

  @get:Rule
  val screen =
      object : ExternalResource() {
        override fun before() {
          // A screen of the widget's own size, so that the picture is of the widget alone.
          RuntimeEnvironment.setQualifiers("+w${shot.size.width.value.toInt()}dp")
          RuntimeEnvironment.setQualifiers("+h${shot.size.height.value.toInt()}dp")
          if (shot.dark) RuntimeEnvironment.setQualifiers("+night")
          shot.language?.let(RuntimeEnvironment::setQualifiers)
        }
      }

  @OptIn(ExperimentalGlanceRemoteViewsApi::class)
  @Test
  fun picture() {
    val context = RuntimeEnvironment.getApplication()
    val look = WidgetLook(shot.state, TODAY, shot.theme)
    val result = runBlocking {
      GlanceRemoteViews().compose(context, shot.size) { WidgetContent(look) }
    }
    val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
    val backdrop = FrameLayout(activity).apply { setBackgroundColor(Color.GRAY) }
    backdrop.addView(
        result.remoteViews.apply(activity, backdrop),
        FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT),
    )
    activity.setContentView(backdrop)
    ShadowLooper.idleMainLooper()

    backdrop.captureGuarded("$shot.png")
  }

  companion object {
    private fun shown(
        status: HomeStatus,
        flow: FlowLevel?,
        carried: Boolean = false,
        button: WidgetButton = WidgetButton.STARTED,
    ) = WidgetState.Shown(status, flow, carried, button)

    private val ACTIVE = HomeStatus.Active(3, STARTED)
    private val AHEAD = HomeStatus.Ahead(9, 7, 11)

    @JvmStatic
    @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
    internal fun shots(): List<Shot> =
        listOf(
            Shot("hidden-small", SMALL, WidgetState.Hidden),
            Shot("hidden-button-size", BUTTON, WidgetState.Hidden),
            Shot("small-status", SMALL, shown(AHEAD, FlowLevel.LIGHT)),
            Shot("row-active", ROW, shown(ACTIVE, FlowLevel.LIGHT, button = WidgetButton.ENDED)),
            Shot("row-carried-long-status", ROW, shown(AHEAD, FlowLevel.MEDIUM, carried = true)),
            Shot("button-started", BUTTON, shown(HomeStatus.NoStart, null)),
            Shot(
                "button-ended",
                BUTTON,
                shown(ACTIVE, FlowLevel.HEAVY, button = WidgetButton.ENDED),
            ),
            Shot("button-none-chosen", BUTTON, shown(AHEAD, FlowLevel.NONE)),
            Shot(
                "button-dark",
                BUTTON,
                shown(ACTIVE, FlowLevel.SPOTTING, button = WidgetButton.ENDED),
                dark = true,
            ),
            Shot(
                "button-ocean-dark",
                BUTTON,
                shown(AHEAD, FlowLevel.LIGHT, carried = true),
                theme = ThemeName.OCEAN,
                dark = true,
            ),
            // A phone in a right-to-left language that the app does not ship: the words are
            // English,
            // so the widget is laid out left to right, "none" at the left.
            Shot(
                "button-phone-right-to-left",
                BUTTON,
                shown(ACTIVE, FlowLevel.LIGHT, carried = true, button = WidgetButton.ENDED),
                language = "+ar-rEG-ldrtl",
            ),
            // Android's made-up right-to-left words: laid out right to left, "none" at the right.
            Shot(
                "button-right-to-left-words",
                BUTTON,
                shown(ACTIVE, FlowLevel.LIGHT, carried = true, button = WidgetButton.ENDED),
                language = RIGHT_TO_LEFT,
            ),
        )
  }
}
