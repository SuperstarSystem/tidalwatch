package dev.alinanova.tidalwatch.widget

import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasText
import dev.alinanova.tidalwatch.core.model.FlowLevel
import dev.alinanova.tidalwatch.core.model.ThemeName
import dev.alinanova.tidalwatch.ui.home.HomeStatus
import java.time.LocalDate
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

private val DAY = LocalDate.parse("2024-03-20")

private fun look(flow: FlowLevel?) =
    WidgetLook(
        WidgetState.Shown(HomeStatus.NoStart, flow, false, WidgetButton.STARTED),
        DAY,
        ThemeName.CLASSIC,
    )

private val LOCKED = WidgetLook(WidgetState.Hidden, DAY, ThemeName.CLASSIC)

/**
 * A request for a drawing while Glance's session is alive: the content reads the stores again. The
 * stores are a variable here, and the request is the counter. The looks are tested as a flow, as
 * Glance's test library composes once and does not recompose when a state changes afterwards. That
 * the content draws the look it is given is `WidgetContentTest`'s.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-rUS")
class WidgetRedrawTest {
  private val count = MutableStateFlow(0)
  @Volatile private var stored = look(FlowLevel.LIGHT)
  private val reads = CopyOnWriteArrayList<LocalDate>()

  private fun read(today: LocalDate): WidgetLook {
    reads += today
    return stored.copy(today = today)
  }

  /** Collects the looks while [steps] runs, and returns them when [n] have come. */
  private fun looks(n: Int, steps: suspend () -> Unit): List<WidgetLook> = runBlocking {
    val seen = CopyOnWriteArrayList<WidgetLook>()
    val job = launch {
      looksOf(stored, 0, count, ::read).collect { seen += it }
    }
    delay(50.milliseconds)
    steps()
    withTimeout(10.seconds) {
      while (seen.size < n) delay(10.milliseconds)
    }
    job.cancel()
    seen.toList()
  }

  @Test
  fun `a request after the lock is set shows the hidden content`() {
    val seen =
        looks(2) {
          stored = LOCKED
          count.value = 1
        }

    assertEquals(WidgetState.Hidden, seen.last().state)
  }

  @Test
  fun `a request after a flow change shows the new flow`() {
    val seen =
        looks(2) {
          stored = look(FlowLevel.HEAVY)
          count.value = 1
        }

    assertEquals(look(FlowLevel.HEAVY).state, seen.last().state)
  }

  @Test
  fun `nothing is read before a request comes, and the first look is the one given`() {
    val seen = CopyOnWriteArrayList<WidgetLook>()
    runBlocking {
      val job = launch { looksOf(look(FlowLevel.LIGHT), 0, count, ::read).collect { seen += it } }
      delay(300.milliseconds)
      job.cancel()
    }

    assertEquals(listOf(look(FlowLevel.LIGHT)), seen.toList())
    assertEquals(emptyList<LocalDate>(), reads.toList())
  }

  @Test
  fun `a request that came while the first read was under way is not lost`() {
    count.value = 1
    stored = LOCKED

    val seen = looks(1) {}

    assertEquals(WidgetState.Hidden, seen.last().state)
  }

  @Test
  fun `the date is read again with each request`() {
    val seen = looks(2) { count.value = 1 }

    assertEquals(DAY, seen.first().today)
    assertEquals(LocalDate.now(), seen.last().today)
  }

  @Test
  fun `the content that the flow feeds draws what it is given`() {
    runGlanceAppWidgetUnitTest {
      setContext(RuntimeEnvironment.getApplication())
      setAppWidgetSize(DpSize(250.dp, 170.dp))
      provideComposable {
        val now by liveLook(LOCKED, 0, count) { read(it) }
        WidgetContent(now)
      }

      onNode(hasText("Open to see")).assertExists()
    }
  }

  @Test
  fun `each request from the app raises the count`() = runBlocking {
    val before = WidgetRedraw.count.value

    WidgetRedraw.all(RuntimeEnvironment.getApplication())

    assertEquals(before + 1, WidgetRedraw.count.value)
  }
}
