package dev.alinanova.tidalwatch.widget

import androidx.work.Constraints
import androidx.work.WorkInfo
import androidx.work.WorkManager
import dev.alinanova.tidalwatch.remind.TestWorkManager
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private val BERLIN = ZoneId.of("Europe/Berlin")

private fun at(text: String, zone: ZoneId = BERLIN): ZonedDateTime =
    LocalDateTime.parse(text).atZone(zone)

/** The aim at midnight, and the scheduler that keeps one job while a widget is placed. */
@RunWith(RobolectricTestRunner::class)
class WidgetDayTest {
  private var time = at("2024-03-20T23:59")

  @get:Rule val work = TestWorkManager { time.toInstant().toEpochMilli() }

  private fun manager(): WorkManager = work.workManager

  private val scheduler
    get() = WidgetDayScheduler(::manager) { time }

  private fun jobs(): List<WorkInfo> = runBlocking {
    manager().getWorkInfosForUniqueWorkFlow(WIDGET_DAY_WORK_NAME).first()
  }

  private fun live() = jobs().filterNot { it.state.isFinished }

  @Test
  fun `the aim is 30 seconds after the next midnight, at any time of day`() {
    assertEquals(at("2024-03-21T00:00:30"), nextMidnightAim(at("2024-03-20T12:00")))
    assertEquals(at("2024-03-21T00:00:30"), nextMidnightAim(at("2024-03-20T23:59:59")))
    // At the aim itself the next one is a day away.
    assertEquals(at("2024-03-22T00:00:30"), nextMidnightAim(at("2024-03-21T00:00:30")))
  }

  @Test
  fun `just before the aim it is the same night, and a run that came late aims at the next`() {
    assertEquals(at("2024-03-21T00:00:30"), nextMidnightAim(at("2024-03-21T00:00:29")))
    assertEquals(at("2024-03-21T00:00:30"), nextMidnightAim(at("2024-03-21T00:00:00")))
    assertEquals(at("2024-03-21T00:00:30"), nextMidnightAim(at("2024-03-20T23:59")))
    assertEquals(at("2024-03-22T00:00:30"), nextMidnightAim(at("2024-03-21T03:00")))
  }

  @Test
  fun `midnight stays midnight when the clocks change`() {
    // 23 and 25 hours days.
    assertEquals(at("2024-03-31T00:00:30"), nextMidnightAim(at("2024-03-30T12:00")))
    assertEquals(at("2024-04-01T00:00:30"), nextMidnightAim(at("2024-03-31T12:00")))
    assertEquals(at("2024-10-27T00:00:30"), nextMidnightAim(at("2024-10-26T12:00")))
    assertEquals(at("2024-10-28T00:00:30"), nextMidnightAim(at("2024-10-27T12:00")))
    assertEquals(
        25.hours.inWholeSeconds + 30,
        secondsBetween("2024-10-27T00:00", "2024-10-28T00:00:30"),
    )
  }

  private fun secondsBetween(from: String, to: String) =
      java.time.Duration.between(at(from), at(to)).seconds

  @Test
  fun `a change at midnight itself that skips it still gives the first valid instant`() {
    // Sao Paulo's clocks used to skip midnight: the day began at 01:00.
    val zone = ZoneId.of("America/Sao_Paulo")
    val aim = nextMidnightAim(at("2018-11-03T12:00", zone))

    assertEquals(at("2018-11-04T01:00:30", zone), aim)
  }

  @Test
  fun `zones count their own midnight`() {
    val tokyo = ZoneId.of("Asia/Tokyo")
    // 23:30 in UTC is already the 21st in Tokyo.
    val instant = at("2024-03-20T23:30", ZoneId.of("UTC")).toInstant()

    assertEquals(
        at("2024-03-22T00:00:30", tokyo).toInstant(),
        nextMidnightAim(instant.atZone(tokyo)).toInstant(),
    )
  }

  @Test
  fun `scheduling makes one daily job with no constraints, first run at the aim`() = runBlocking {
    scheduler.schedule()

    val job = live().single()
    assertEquals(24.hours.inWholeMilliseconds, job.periodicityInfo!!.repeatIntervalMillis)
    assertEquals(Constraints.NONE, job.constraints)
    assertEquals(30.seconds.inWholeMilliseconds + 60_000, job.initialDelayMillis)
  }

  @Test
  fun `scheduling again keeps the job that is there`() = runBlocking {
    scheduler.schedule()
    val first = live().single()

    time = at("2024-03-20T18:00")
    scheduler.schedule()

    val second = live().single()
    assertEquals(first.id, second.id)
    assertEquals(first.initialDelayMillis, second.initialDelayMillis)
  }

  @Test
  fun `cancelling takes it away, also when there is none`() = runBlocking {
    scheduler.cancel()
    scheduler.schedule()

    scheduler.cancel()

    assertTrue(live().isEmpty())
  }

  @Test
  fun `aiming moves the next run of the job to the next midnight`() = runBlocking {
    scheduler.schedule()
    val id = live().single().id
    time = at("2024-03-21T00:00:31")

    scheduler.aimNextRun(id)

    assertEquals(
        at("2024-03-22T00:00:30").toInstant().toEpochMilli(),
        live().single().nextScheduleTimeMillis,
    )
  }

  @Test
  fun `aiming a job that was cancelled does not bring it back, and one not there makes none`() {
    runBlocking {
      scheduler.schedule()
      val id = live().single().id
      scheduler.cancel()

      scheduler.aimNextRun(id)
      assertTrue(live().isEmpty())
    }
    assertThrows(Exception::class.java) { runBlocking { scheduler.aimNextRun(UUID.randomUUID()) } }
    assertTrue(live().isEmpty())
  }

  @Test
  fun `re-aiming moves the job that is there and makes one when none is`() = runBlocking {
    scheduler.reaim()
    val id = live().single().id
    time = at("2024-03-25T10:00")

    scheduler.reaim()

    assertEquals(id, live().single().id)
    assertEquals(
        at("2024-03-26T00:00:30").toInstant().toEpochMilli(),
        live().single().nextScheduleTimeMillis,
    )
  }
}
