package dev.alinanova.tidalwatch.ui.home

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import dev.alinanova.tidalwatch.R
import dev.alinanova.tidalwatch.ui.common.niceDate
import dev.alinanova.tidalwatch.ui.common.plural
import java.util.Locale

/**
 * The words of the status, for Home's card and for the home-screen widget: one source, so that they
 * never differ. It reads [context]'s resources at each call, so that the words are in the app's
 * language of that moment; a widget gives it the application context.
 */
class StatusWords(private val context: Context) {
  /** The status line and the line under it. */
  fun of(status: HomeStatus): Pair<String, String> =
      when (status) {
        is HomeStatus.Active ->
            context.getString(R.string.status_active, number(status.day)) to
                context.getString(R.string.status_active_sub, niceDate(status.started, locale()))
        is HomeStatus.Ahead ->
            context.plural(R.plurals.status_ahead, status.days, status.days) to
                context.plural(
                    R.plurals.status_ahead_sub,
                    status.high,
                    number(status.low),
                    number(status.high),
                )
        HomeStatus.MaybeToday -> fixed(R.string.status_today, R.string.status_today_sub)
        HomeStatus.Late -> fixed(R.string.status_late, R.string.status_late_sub)
        HomeStatus.LongAgo -> fixed(R.string.status_long_ago, R.string.status_long_ago_sub)
        HomeStatus.NeedMore -> fixed(R.string.status_not_enough, R.string.status_need_more_sub)
        HomeStatus.NoStart -> fixed(R.string.status_not_enough, R.string.status_no_start_sub)
      }

  private fun fixed(status: Int, sub: Int) = context.getString(status) to context.getString(sub)

  /** As `localNumber` writes it: the phone's locale, with its own digits. */
  private fun number(number: Int): String = String.format(locale(), "%d", number)

  private fun locale(): Locale = context.resources.configuration.locales[0]
}

/** [StatusWords] that follow the screen's configuration, so that a change of language redraws. */
@Composable
internal fun statusWords(): StatusWords {
  // Read so that a change of language draws the words again.
  LocalConfiguration.current
  return StatusWords(LocalContext.current)
}
