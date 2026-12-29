package dev.alinanova.tidalwatch.widget

import android.content.Context
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.RowScope
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.material3.ColorProviders
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dev.alinanova.tidalwatch.MainActivity
import dev.alinanova.tidalwatch.R
import dev.alinanova.tidalwatch.core.model.FlowLevel
import dev.alinanova.tidalwatch.core.model.ThemeName
import dev.alinanova.tidalwatch.ui.home.StatusWords
import dev.alinanova.tidalwatch.ui.theme.FixedFlowColors
import dev.alinanova.tidalwatch.ui.theme.colorSchemeFor
import dev.alinanova.tidalwatch.words.directionOf
import dev.alinanova.tidalwatch.words.flowLabel
import java.time.LocalDate

/** Wide enough for the flow row, and for the button below it. */
private val ROW_WIDTH = 250.dp

/** Tall enough for the flow row under the status line. */
private val ROW_HEIGHT = 110.dp

/** Tall enough for the button under the flow row. */
private val BUTTON_HEIGHT_NEEDED = 170.dp

/** The smallest a target may be (DESIGN.md). Five of them fit 250 dp with this little padding. */
private val TARGET = 48.dp

/** Beside the targets: little, so that five of them fit 250 dp. */
private val SIDE = 5.dp

/** The status line is 7 dp further in, so that its text lines up with the words below. */
private val TEXT_SIDE = 7.dp

private val GAP = 2.dp

/**
 * Everything the widget draws, for [look]. Hidden: only the app's name and "Open to see". Shown:
 * the status line, then by the size the flow row and the button.
 */
@Composable
internal fun WidgetContent(look: WidgetLook) {
  WidgetTheme(look.theme) {
    val context = LocalContext.current
    when (val state = look.state) {
      WidgetState.Hidden -> HiddenContent(context)
      is WidgetState.Shown -> ShownContent(context, state, look.today)
    }
  }
}

/** The app's colors: the theme chosen in Settings, or the phone's, for "Match my wallpaper". */
@Composable
private fun WidgetTheme(theme: ThemeName, content: @Composable () -> Unit) {
  if (theme == ThemeName.WALLPAPER) {
    // Glance's own default: the colors that the phone takes from its wallpaper.
    GlanceTheme(content = content)
  } else {
    val colors =
        remember(theme) {
          ColorProviders(colorSchemeFor(theme, false), colorSchemeFor(theme, true))
        }
    GlanceTheme(colors, content)
  }
}

/**
 * How the words lie. Glance's rows and texts follow the phone's direction, but the app lays out in
 * the direction of its words (CONSTRAINTS.md, "Languages"), and a phone in a right-to-left language
 * the app does not ship has English words. When the two differ, the row is turned around
 * ([reversed]) and a text is aligned to an absolute side ([align]), which brings back the direction
 * of the words. Every padding of the widget is the same on both sides, so none needs it.
 */
internal data class WordsLayout(val reversed: Boolean, val align: TextAlign) {
  companion object {
    /** The layout for the words of [context] on the phone of [context]. */
    fun of(context: Context): WordsLayout {
      val wordsRtl = directionOf(context.getString(R.string.tab_home)) == LayoutDirection.Rtl
      val phoneRtl = context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
      return when {
        wordsRtl == phoneRtl -> WordsLayout(false, TextAlign.Start)
        wordsRtl -> WordsLayout(true, TextAlign.Right)
        else -> WordsLayout(true, TextAlign.Left)
      }
    }
  }
}

/**
 * [text] for a [Text], wrapped in an isolate of the words' direction when that is not the phone's.
 * The TextView takes its paragraph direction from the phone, so without it a number would lie at
 * the wrong end of a line of words. Whatever else the line holds stays inside.
 */
private fun isolated(context: Context, text: String): String {
  val wordsRtl = directionOf(context.getString(R.string.tab_home)) == LayoutDirection.Rtl
  val layout = WordsLayout.of(context)
  if (!layout.reversed) return text
  return (if (wordsRtl) RTL_ISOLATE else LTR_ISOLATE) + text + POP_ISOLATE
}

private const val LTR_ISOLATE = "\u2066"
private const val RTL_ISOLATE = "\u2067"
private const val POP_ISOLATE = "\u2069"

private fun openApp(context: Context): Action =
    actionStartActivity(MainActivity.comeForwardIntent(context))

/** The widget's card, which Android rounds and clips to its own radius. */
@Composable
private fun cardModifier(): GlanceModifier =
    GlanceModifier.fillMaxSize()
        .appWidgetBackground()
        .background(GlanceTheme.colors.surface)
        .cornerRadius(android.R.dimen.system_app_widget_background_radius)

@Composable
private fun HiddenContent(context: Context) {
  Column(
      cardModifier().clickable(openApp(context)),
      verticalAlignment = Alignment.CenterVertically,
      horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
        isolated(context, context.getString(R.string.app_name)),
        style = TextStyle(GlanceTheme.colors.onSurface, 16.sp, FontWeight.Bold),
    )
    Text(
        isolated(context, context.getString(R.string.widget_open_to_see)),
        style = TextStyle(GlanceTheme.colors.onSurface, 14.sp),
    )
  }
}

@Composable
private fun ShownContent(context: Context, state: WidgetState.Shown, today: LocalDate) {
  val size = LocalSize.current
  val withRow = size.width >= ROW_WIDTH && size.height >= ROW_HEIGHT
  val withButton = withRow && size.height >= BUTTON_HEIGHT_NEEDED
  val words = WordsLayout.of(context)
  Column(cardModifier().padding(start = SIDE, end = SIDE, top = 6.dp, bottom = 6.dp)) {
    Text(
        isolated(context, StatusWords(context).of(state.status).first),
        GlanceModifier.fillMaxWidth().padding(horizontal = TEXT_SIDE).clickable(openApp(context)),
        style =
            TextStyle(
                GlanceTheme.colors.onSurface,
                14.sp,
                FontWeight.Bold,
                textAlign = words.align,
            ),
        maxLines = 2,
    )
    if (withRow) {
      Spacer(GlanceModifier.height(GAP))
      FlowRow(context, state, today, words)
      if (state.carried) {
        Text(
            isolated(context, context.getString(R.string.widget_carried_line)),
            GlanceModifier.fillMaxWidth().padding(horizontal = TEXT_SIDE),
            style = TextStyle(GlanceTheme.colors.onSurfaceVariant, 11.sp, textAlign = words.align),
            maxLines = 1,
        )
      }
    }
    if (withButton) {
      Spacer(GlanceModifier.height(GAP))
      StateButton(context, state.button)
    }
  }
}

/** Five targets, "none" first at the start side of the words (see [WordsLayout]). */
@Composable
private fun FlowRow(
    context: Context,
    state: WidgetState.Shown,
    today: LocalDate,
    words: WordsLayout,
) {
  Row(GlanceModifier.fillMaxWidth()) {
    for (level in if (words.reversed) FlowLevel.entries.reversed() else FlowLevel.entries) {
      FlowTarget(context, level, level == state.flow, state.carried, today)
    }
  }
}

/**
 * One level: a target of a fifth of the row, at least 48 dp each way. The chosen one is bold and
 * underlined and has an outline of its own, so that it is not marked by color alone.
 */
@Composable
private fun RowScope.FlowTarget(
    context: Context,
    level: FlowLevel,
    chosen: Boolean,
    carried: Boolean,
    today: LocalDate,
) {
  val label = flowLabel(context, level)
  val shade = FixedFlowColors[level]
  val fill = shade?.let { ColorProvider(it.container) } ?: GlanceTheme.colors.surfaceVariant
  val ink = shade?.let { ColorProvider(it.content) } ?: GlanceTheme.colors.onSurface
  val tap =
      actionRunCallback<FlowTap>(
          actionParametersOf(LEVEL_KEY to level.name, DAY_KEY to today.toEpochDay())
      )
  Box(
      GlanceModifier.defaultWeight().height(TARGET).padding(2.dp).clickable(tap).semantics {
        contentDescription = levelDescription(context, label, chosen, carried)
      },
      contentAlignment = Alignment.Center,
  ) {
    Box(
        GlanceModifier.fillMaxSize()
            .background(if (chosen) GlanceTheme.colors.onSurface else fill)
            .cornerRadius(10.dp)
            .padding(if (chosen) 2.dp else 0.dp),
        contentAlignment = Alignment.Center,
    ) {
      Box(
          GlanceModifier.fillMaxSize().background(fill).cornerRadius(8.dp),
          contentAlignment = Alignment.Center,
      ) {
        Text(
            isolated(context, label),
            style =
                TextStyle(
                    color = ink,
                    fontSize = 11.sp,
                    fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    textDecoration = if (chosen) TextDecoration.Underline else null,
                ),
            maxLines = 1,
        )
      }
    }
  }
}

/** What a screen reader says: the level, and "selected" and "same as yesterday" where they hold. */
private fun levelDescription(context: Context, label: String, chosen: Boolean, carried: Boolean) =
    when {
      chosen && carried -> context.getString(R.string.widget_level_selected_carried, label)
      chosen -> context.getString(R.string.widget_level_selected, label)
      else -> label
    }

/** The one main button, which opens the app on the sheet for a start or an end. */
@Composable
private fun StateButton(context: Context, button: WidgetButton) {
  Box(
      GlanceModifier.fillMaxWidth().padding(horizontal = 2.dp),
      contentAlignment = Alignment.Center,
  ) {
    Box(
        GlanceModifier.fillMaxWidth()
            .height(TARGET)
            .background(GlanceTheme.colors.primary)
            .cornerRadius(TARGET / 2)
            .clickable(actionStartActivity(MainActivity.openStartOrEndIntent(context))),
        contentAlignment = Alignment.Center,
    ) {
      Text(
          isolated(
              context,
              context.getString(
                  if (button == WidgetButton.ENDED) R.string.button_ended
                  else R.string.button_started
              ),
          ),
          style = TextStyle(GlanceTheme.colors.onPrimary, 14.sp, FontWeight.Bold),
          maxLines = 1,
      )
    }
  }
}
