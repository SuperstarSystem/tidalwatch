package dev.alinanova.tidalwatch.widget

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.state.GlanceStateDefinition
import dev.alinanova.tidalwatch.R
import dev.alinanova.tidalwatch.TidalWatchApp
import java.time.LocalDate

/** The status line alone: under 250 dp wide or under 110 dp tall. */
internal val SMALL = DpSize(110.dp, 40.dp)

/** From 250 by 110 dp: the flow row under the status line. */
internal val MEDIUM = DpSize(250.dp, 110.dp)

/** From 250 by 170 dp: the button in a third row. */
internal val LARGE = DpSize(250.dp, 170.dp)

/**
 * The home-screen widget: the status, today's flow in one tap, and the way to "started" or "ended".
 * It keeps no state of its own: each drawing reads the stores, as the process may have been killed
 * since the last tap, and so does each request for a drawing ([WidgetRedraw]). If Glance cannot
 * draw it, the layout shows the app's name only, never a sentence about the failure.
 */
class TidalWidget : GlanceAppWidget(errorUiLayout = R.layout.widget_error) {
  override val sizeMode = SizeMode.Responsive(setOf(SMALL, MEDIUM, LARGE))

  /** None: Glance's own state file would hold nothing that this widget uses. */
  override val stateDefinition: GlanceStateDefinition<*>? = null

  override suspend fun provideGlance(context: Context, id: GlanceId) {
    // With no TidalWatchApp, as during the phone's own backup, there is nothing to read.
    val container = (context.applicationContext as? TidalWatchApp)?.container
    // Before the read: a request that comes during it is then seen as a change.
    val firstRedraw = WidgetRedraw.count.value
    val first = readWidgetLook(container, LocalDate.now())
    provideContent {
      val look by
          liveLook(first, firstRedraw, WidgetRedraw.count) { today ->
            readWidgetLook(container, today)
          }
      WidgetContent(look)
    }
  }
}
