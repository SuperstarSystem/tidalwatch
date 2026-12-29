package dev.alinanova.tidalwatch.ui.home

import androidx.lifecycle.SavedStateHandle
import dev.alinanova.tidalwatch.core.model.DayLog
import dev.alinanova.tidalwatch.core.model.FlowLevel
import dev.alinanova.tidalwatch.core.repo.FakeLogRepository
import dev.alinanova.tidalwatch.core.repo.FakeSettingsRepository
import dev.alinanova.tidalwatch.core.repo.LogRepository
import dev.alinanova.tidalwatch.ui.common.Splashes
import dev.alinanova.tidalwatch.ui.common.Writes
import java.time.LocalDate
import kotlin.time.TestTimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private val TODAY = LocalDate.parse("2024-03-20")
private val CARRIED = DayLog(TODAY, FlowLevel.MEDIUM, listOf("tired"), "a note", carried = true)

/** What Home does to a flow that was carried over from yesterday. */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeCarriedTest {
  private val logs = FakeLogRepository()

  @Before fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @After fun resetMain() = Dispatchers.resetMain()

  private fun TestScope.model(repo: LogRepository = logs): HomeViewModel {
    val eager = UnconfinedTestDispatcher(testScheduler)
    val time = TestTimeSource()
    val model =
        HomeViewModel(
            repo,
            FakeSettingsRepository(),
            MutableStateFlow(TODAY),
            Writes(CoroutineScope(eager)),
            Splashes(time),
            SavedStateHandle(),
            time = time,
        )
    backgroundScope.launch(eager) { model.state.collect {} }
    return model
  }

  private suspend fun stored() = logs.history.first().logs[TODAY]

  @Test
  fun `the state says that today's flow is carried`() = runTest {
    logs.saveDay(CARRIED)

    assertTrue(model().state.value!!.quick.flowCarried)

    logs.saveDay(CARRIED.copy(carried = false))
    assertFalse(model().state.value!!.quick.flowCarried)
  }

  @Test
  fun `a pick of another level clears the mark`() = runTest {
    logs.saveDay(CARRIED)

    model().onEvent(HomeEvent.FlowTapped(TODAY, FlowLevel.HEAVY))

    assertEquals(CARRIED.copy(flow = FlowLevel.HEAVY, carried = false), stored())
  }

  @Test
  fun `the chosen level picked keeps the flow, and picked again clears it`() = runTest {
    logs.saveDay(CARRIED)
    val model = model()

    model.onEvent(HomeEvent.FlowTapped(TODAY, FlowLevel.MEDIUM))
    assertEquals(CARRIED.copy(carried = false), stored())

    model.onEvent(HomeEvent.FlowTapped(TODAY, FlowLevel.MEDIUM))
    assertEquals(CARRIED.copy(flow = null, carried = false), stored())
  }

  @Test
  fun `Keep it clears the mark and nothing else`() = runTest {
    logs.saveDay(CARRIED)

    model().onEvent(HomeEvent.KeepFlow(TODAY))

    assertEquals(CARRIED.copy(carried = false), stored())
  }

  @Test
  fun `symptoms and the note leave the mark`() = runTest {
    logs.saveDay(CARRIED)
    val model = model()

    model.onEvent(HomeEvent.SymptomTapped(TODAY, "achy"))
    model.onEvent(HomeEvent.SymptomTapped(TODAY, "tired"))

    assertEquals(CARRIED.copy(symptoms = listOf("achy")), stored())
  }
}
