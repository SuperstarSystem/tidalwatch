package dev.alinanova.tidalwatch.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import dev.alinanova.tidalwatch.TidalWatchApp

/** The widget of a process that has the app, or null during the phone's own backup. */
private fun refresh(context: Context): WidgetRefresh? =
    (context.applicationContext as? TidalWatchApp)?.container?.widget

/**
 * Adds the widget to the phone's list of widgets. Nothing is drawn until one is placed. The job of
 * the day change exists from the first widget placed to the last one removed. With no
 * [TidalWatchApp], as during the phone's own backup, it does nothing.
 */
class TidalWidgetReceiver : GlanceAppWidgetReceiver() {
  override val glanceAppWidget = TidalWidget()

  override fun onEnabled(context: Context) {
    super.onEnabled(context)
    val pending = goAsync()
    refresh(context)?.enabled { pending?.finish() } ?: pending?.finish()
  }

  override fun onDisabled(context: Context) {
    super.onDisabled(context)
    val pending = goAsync()
    refresh(context)?.disabled { pending?.finish() } ?: pending?.finish()
  }
}

private val CLOCK_ACTIONS =
    setOf(Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_LOCALE_CHANGED)

/**
 * The clock, the zone or the phone's language changed. The job of the day change would otherwise
 * keep its old midnight, and the widget its old day or words, until the next one. It is not
 * exported: Android sends these broadcasts itself, which a component that is not exported still
 * receives. With no [TidalWatchApp] it does nothing.
 */
class WidgetClockReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    // Whatever else reaches it is ignored, a broadcast from another app included.
    if (intent.action !in CLOCK_ACTIONS) return
    // Null when called other than by a broadcast, as a test does.
    val pending: PendingResult? = goAsync()
    refresh(context)?.clockChanged { pending?.finish() } ?: pending?.finish()
  }
}
