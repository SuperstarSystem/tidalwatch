package dev.alinanova.tidalwatch.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.alinanova.tidalwatch.R
import dev.alinanova.tidalwatch.core.model.FlowLevel
import dev.alinanova.tidalwatch.words.flowLabel

private val WORD_MIN = 48.dp
private val WORD_SIDE = 4.dp
private val GAP = 8.dp

/** How far in from the sides the track starts when the words are not under its stops. */
private val THUMB_REACH = 16.dp

/** The stops of the track, from "none" at one end to "heavy" at the other. */
private val LEVELS = FlowLevel.entries

/**
 * The flow of a day as a slider with a stop for each [FlowLevel], and its five words under it. A
 * [flow] of null, "not logged", shows no stop chosen. A tap on a stop or a word, or a drag that
 * ends on a stop, calls [onPick] once; the level of the chosen stop is picked again by a tap on it.
 * What a pick does is not for the slider to say: see `toggleFlow`.
 *
 * A [carried] flow shows a sentence under the slider and "Keep it", which calls [onKeep].
 *
 * The words sit under their stops when they fit one to a fifth of the width. At a large font they
 * wrap below the track instead, each as a button, so that none is cut.
 */
@Composable
fun FlowSlider(
    flow: FlowLevel?,
    carried: Boolean,
    onPick: (FlowLevel) -> Unit,
    onKeep: () -> Unit,
    modifier: Modifier = Modifier,
) {
  Column(modifier, verticalArrangement = Arrangement.spacedBy(GAP)) {
    BoxWithConstraints {
      val cell = maxWidth / LEVELS.size
      val underStops = wordsFit(cell)
      Column {
        FlowTrack(flow, if (underStops) cell / 2 else THUMB_REACH, onPick)
        if (underStops) {
          Row {
            for (level in LEVELS) {
              FlowWord(level, level == flow, Modifier.weight(1f)) { onPick(level) }
            }
          }
        } else {
          ChipRow {
            for (level in LEVELS) FlowWord(level, level == flow, Modifier) { onPick(level) }
          }
        }
      }
    }
    if (carried) CarriedLine(onKeep)
  }
}

/** Whether every word fits on one line in a cell, in its heaviest weight. */
@Composable
private fun wordsFit(cell: Dp): Boolean {
  val measurer = rememberTextMeasurer()
  val style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
  val words = LEVELS.map { flowLabel(it) }
  val room = with(LocalDensity.current) { (cell - WORD_SIDE * 2).roundToPx() }
  return words.all { measurer.measure(it, style, softWrap = false).size.width <= room }
}

/** One word of the slider, a button that picks its level. The chosen one is bold and underlined. */
@Composable
internal fun FlowWord(
    level: FlowLevel,
    chosen: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
  Column(
      modifier
          .heightIn(min = WORD_MIN)
          .widthIn(min = WORD_MIN)
          .clickable(role = Role.Button, onClick = onClick)
          .semantics { selected = chosen }
          .padding(horizontal = WORD_SIDE),
      verticalArrangement = Arrangement.Center,
      horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
        flowLabel(level),
        textAlign = TextAlign.Center,
        fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal,
        textDecoration = if (chosen) TextDecoration.Underline else null,
        style = MaterialTheme.typography.bodyMedium,
    )
  }
}

@Composable
private fun CarriedLine(onKeep: () -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(GAP)) {
    Text(
        stringResource(R.string.flow_carried),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
    TidalOutlinedButton(onKeep) { Text(stringResource(R.string.flow_keep)) }
  }
}
