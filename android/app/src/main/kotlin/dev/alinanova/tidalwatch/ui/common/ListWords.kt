package dev.alinanova.tidalwatch.ui.common

import android.icu.text.ListFormatter
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import dev.alinanova.tidalwatch.words.wordsLocale

/**
 * [items] as a list in the language of the words: with commas in English ("a, b, c"), and as
 * another language lists short things.
 */
@Composable
fun listedWords(items: List<String>): String {
  val words = LocalContext.current.wordsLocale()
  return ListFormatter.getInstance(words, ListFormatter.Type.UNITS, ListFormatter.Width.SHORT)
      .format(items)
}
