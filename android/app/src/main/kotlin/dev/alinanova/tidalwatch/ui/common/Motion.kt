package dev.alinanova.tidalwatch.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.MotionDurationScale

/**
 * True when the phone's "remove animations" setting is on. Compose watches the setting and hands it
 * to every composition as its duration scale, so a change is seen at once.
 */
@Composable
internal fun animationsRemoved(): Boolean =
    rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor == 0f

/** The dimmest a pulsing mark gets. It never fades out: it only breathes. */
internal const val PULSE_LOW = 0.35f

/** One way of the pulse, from full to dim. A whole breath is twice this. */
internal const val PULSE_MILLIS = 1_600

/**
 * The alpha of a mark that pulses slowly, from 1 down to [PULSE_LOW] and back, a breath every 3.2
 * seconds. While the phone's animations are removed it stays at 1 and nothing is animated. Read the
 * state in a draw or layer block, so that a frame of it composes nothing.
 */
@Composable
internal fun pulseAlpha(): State<Float> {
  val removed = animationsRemoved()
  val alpha = remember { Animatable(1f) }
  LaunchedEffect(removed) {
    if (removed) {
      alpha.snapTo(1f)
    } else {
      val spec = tween<Float>(PULSE_MILLIS, easing = FastOutSlowInEasing)
      alpha.animateTo(PULSE_LOW, infiniteRepeatable(spec, RepeatMode.Reverse))
    }
  }
  return alpha.asState()
}
