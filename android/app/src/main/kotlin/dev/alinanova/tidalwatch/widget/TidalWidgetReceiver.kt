package dev.alinanova.tidalwatch.widget

import androidx.glance.appwidget.GlanceAppWidgetReceiver

/** Adds the widget to the phone's list of widgets. Nothing is drawn until one is placed. */
class TidalWidgetReceiver : GlanceAppWidgetReceiver() {
  override val glanceAppWidget = TidalWidget()
}
