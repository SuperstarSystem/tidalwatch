package dev.alinanova.tidalwatch.ui.home

import android.content.Context
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

private val STARTED = LocalDate.parse("2024-03-18")

/** The status words, with a [Context] only, as the widget has it. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-rUS")
class StatusWordsTest {
  private val context: Context = RuntimeEnvironment.getApplication()

  private fun words(status: HomeStatus) = StatusWords(context).of(status)

  @Test
  fun `a shark week that is on`() {
    assertEquals(
        "Shark week day 3" to "Started Mon, Mar 18.",
        words(HomeStatus.Active(3, STARTED)),
    )
  }

  @Test
  fun `days to the guess, with the range around it`() {
    val sub = "(maybe %s–%s days). Only a guess from what you have logged."

    assertEquals(
        "About 9 days until the next shark week" to sub.format(7, 11),
        words(HomeStatus.Ahead(9, 7, 11)),
    )
    assertEquals(
        "About 1 day until the next shark week" to sub.format(0, 3),
        words(HomeStatus.Ahead(1, 0, 3)),
    )
  }

  @Test
  fun `each of the others has its own two lines`() {
    assertEquals(
        "Shark week might start today" to "Only a guess. Log it when it really starts.",
        words(HomeStatus.MaybeToday),
    )
    assertEquals(
        "A little later than the guess" to
            "It could start any day. Only a guess from what you have logged.",
        words(HomeStatus.Late),
    )
    assertEquals(
        "Not sure about the next one yet." to
            "It has been a while since the last logged shark week. " +
                "Log when the next one starts and the app will adjust.",
        words(HomeStatus.LongAgo),
    )
    assertEquals(
        "Not enough info yet." to
            "Log when the next shark week starts and the app will start to learn.",
        words(HomeStatus.NeedMore),
    )
    assertEquals(
        "Not enough info yet." to "Log when shark week starts and the app will learn.",
        words(HomeStatus.NoStart),
    )
  }

  @Test
  @Config(qualifiers = "fa")
  fun `numbers and dates are in the digits of the phone's locale`() {
    val (status, sub) = words(HomeStatus.Active(3, STARTED))

    assertTrue(status, status.contains('۳'))
    assertTrue(sub, sub.contains('۱') && sub.contains('۸'))
  }
}
