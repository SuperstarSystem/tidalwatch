package dev.alinanova.tidalwatch.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.alinanova.tidalwatch.R
import dev.alinanova.tidalwatch.core.model.FlowLevel
import dev.alinanova.tidalwatch.ui.theme.LocalFlowColors
import dev.alinanova.tidalwatch.words.flowLabel
import kotlin.math.roundToInt

private val TRACK_HEIGHT = 48.dp
private val LINE = 4.dp
private val STOP = 3.dp
private val THUMB = 12.dp
private val RING = 2.dp
private val LAST = FlowLevel.entries.lastIndex

/**
 * The track of [FlowSlider]: [inset] from each side to its first and last stop. The thumb follows a
 * finger while it is down, and the pick is made when it lifts, not on the way: a drag is one write.
 * "None" is at the start side, so at the right in a right-to-left language.
 *
 * Its words for a screen reader are the level's word, never a number: no range is announced.
 */
@Composable
internal fun FlowTrack(
    flow: FlowLevel?,
    inset: Dp,
    onPick: (FlowLevel) -> Unit,
    modifier: Modifier = Modifier,
) {
  val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
  val current by rememberUpdatedState(flow)
  val pick by rememberUpdatedState(onPick)
  // Where the thumb is while a finger drags it, from the start side (0) to the end (1).
  var dragged by remember { mutableStateOf<Float?>(null) }
  val reach = with(LocalDensity.current) { inset.toPx() }
  val look = trackColors()
  val shown = dragged ?: flow?.let { it.ordinal.toFloat() / LAST }
  Canvas(
      modifier
          .fillMaxWidth()
          .height(TRACK_HEIGHT)
          .pointerInput(reach, rtl) {
            detectTapGestures { pick(levelAt(fractionAt(it.x, size.width, reach, rtl))) }
          }
          .pointerInput(reach, rtl) {
            detectHorizontalDragGestures(
                onDragStart = { dragged = fractionAt(it.x, size.width, reach, rtl) },
                onDragEnd = {
                  val level = dragged?.let(::levelAt)
                  dragged = null
                  // Back where it was is no pick: the same level again would clear the flow.
                  if (level != null && level != current) pick(level)
                },
                onDragCancel = { dragged = null },
                onHorizontalDrag = { change, _ ->
                  change.consume()
                  dragged = fractionAt(change.position.x, size.width, reach, rtl)
                },
            )
          }
          .flowSemantics(flow, onPick)
  ) {
    drawTrack(shown, flow != null || dragged != null, reach, rtl, look)
  }
}

private class TrackColors(
    val line: Color,
    val active: Color,
    val ring: Color,
    val hollow: Color,
    val stops: List<Color>,
)

@Composable
private fun trackColors(): TrackColors {
  val scheme = MaterialTheme.colorScheme
  val shades = LocalFlowColors.current
  return TrackColors(
      line = scheme.outline,
      active = scheme.primary,
      ring = scheme.onSurface,
      hollow = scheme.surface,
      stops = FlowLevel.entries.map { shades[it]?.container ?: scheme.primary },
  )
}

private fun DrawScope.drawTrack(
    shown: Float?,
    chosen: Boolean,
    inset: Float,
    rtl: Boolean,
    colors: TrackColors,
) {
  val y = size.height / 2
  val span = size.width - 2 * inset
  fun x(fraction: Float) = inset + span * (if (rtl) 1 - fraction else fraction)
  val line = LINE.toPx()
  drawLine(colors.line, Offset(x(0f), y), Offset(x(1f), y), line, StrokeCap.Round)
  val at = shown ?: 0f
  val stop = (at * LAST).roundToInt()
  if (chosen && at > 0f) {
    drawLine(colors.stops[stop], Offset(x(0f), y), Offset(x(at), y), line, StrokeCap.Round)
  }
  for (i in 0..LAST) drawCircle(colors.line, STOP.toPx(), Offset(x(i.toFloat() / LAST), y))
  val center = Offset(x(at), y)
  // Nothing chosen is a thumb that is not filled.
  drawCircle(if (chosen) colors.stops[stop] else colors.hollow, THUMB.toPx(), center)
  drawCircle(colors.ring, THUMB.toPx(), center, style = Stroke(RING.toPx()))
}

/** The stop nearest to [fraction] of the way along the track. */
private fun levelAt(fraction: Float): FlowLevel = FlowLevel.entries[(fraction * LAST).roundToInt()]

/** How far along the track [x] is, from the start side (0) to the end (1). */
private fun fractionAt(x: Float, width: Int, inset: Float, rtl: Boolean): Float {
  val along = ((x - inset) / (width - 2 * inset)).coerceIn(0f, 1f)
  return if (rtl) 1 - along else along
}

/**
 * What a screen reader gets: the flow's name, and the word of the chosen level as the state, or
 * that none is chosen. No range, so no number or percentage. "Lighter" and "Heavier" step the
 * level.
 */
@Composable
private fun Modifier.flowSemantics(flow: FlowLevel?, onPick: (FlowLevel) -> Unit): Modifier {
  val name = stringResource(R.string.log_flow)
  val state = flow?.let { flowLabel(it) } ?: stringResource(R.string.flow_nothing_chosen)
  val lighter = stringResource(R.string.flow_lighter)
  val heavier = stringResource(R.string.flow_heavier)
  fun step(by: Int): Boolean {
    val next = FlowLevel.entries.getOrNull(((flow?.ordinal ?: -1) + by).coerceAtLeast(0))
    return (next != null && next != flow).also { if (it) onPick(next!!) }
  }
  return clearAndSetSemantics {
    contentDescription = name
    stateDescription = state
    customActions =
        listOf(
            CustomAccessibilityAction(lighter) { step(-1) },
            CustomAccessibilityAction(heavier) { step(1) },
        )
  }
}
