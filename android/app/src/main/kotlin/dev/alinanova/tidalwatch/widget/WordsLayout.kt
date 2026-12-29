package dev.alinanova.tidalwatch.widget

import android.content.Context
import android.view.View
import androidx.compose.ui.unit.LayoutDirection
import androidx.glance.text.TextAlign
import dev.alinanova.tidalwatch.R
import dev.alinanova.tidalwatch.words.directionOf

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
internal fun isolated(context: Context, text: String): String {
  val wordsRtl = directionOf(context.getString(R.string.tab_home)) == LayoutDirection.Rtl
  val layout = WordsLayout.of(context)
  if (!layout.reversed) return text
  return (if (wordsRtl) RTL_ISOLATE else LTR_ISOLATE) + text + POP_ISOLATE
}

private const val LTR_ISOLATE = "\u2066"
private const val RTL_ISOLATE = "\u2067"
private const val POP_ISOLATE = "\u2069"
