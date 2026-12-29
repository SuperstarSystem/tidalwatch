package dev.alinanova.tidalwatch.widget

import dev.alinanova.tidalwatch.core.model.Settings
import dev.alinanova.tidalwatch.core.model.ThemeName
import dev.alinanova.tidalwatch.core.repo.SettingsRepository
import dev.alinanova.tidalwatch.di.AppContainer
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/** What one drawing of the widget needs: the [state], the [today] it is for, and the colors. */
internal data class WidgetLook(
    val state: WidgetState,
    val today: LocalDate,
    val theme: ThemeName,
)

/**
 * The widget's look for [today], read from what is stored now. With no [container], as in the
 * process of the phone's own backup, it is hidden. A hidden widget has the default theme, as the
 * lock screen has: the chosen one is in the settings, which stay unread while the widget hides.
 */
internal suspend fun readWidgetLook(container: AppContainer?, today: LocalDate): WidgetLook {
  val hidden = WidgetLook(WidgetState.Hidden, today, Settings().theme)
  if (container == null) return hidden
  val state =
      try {
        // First, so that nothing is shown from logs that the user asked to delete.
        container.finishCutShortDelete()
        readWidgetState(container.logs, container.settings, container.lockStore, today)
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        WidgetState.Hidden
      }
  return if (state is WidgetState.Shown) {
    WidgetLook(state, today, chosenTheme(container.settings) ?: hidden.theme)
  } else {
    hidden
  }
}

/** The theme chosen in Settings, or null when the settings cannot be read. */
private suspend fun chosenTheme(settings: SettingsRepository): ThemeName? =
    try {
      settings.settings.first().theme
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      null
    }
