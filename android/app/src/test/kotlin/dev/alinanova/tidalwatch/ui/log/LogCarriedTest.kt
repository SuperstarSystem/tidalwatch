package dev.alinanova.tidalwatch.ui.log

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.alinanova.tidalwatch.core.model.DayLog
import dev.alinanova.tidalwatch.core.model.FlowLevel
import dev.alinanova.tidalwatch.core.repo.FakeLogRepository
import dev.alinanova.tidalwatch.core.repo.FakeSettingsRepository
import dev.alinanova.tidalwatch.ui.common.Splashes
import dev.alinanova.tidalwatch.ui.common.Writes
import dev.alinanova.tidalwatch.words.builtInSymptom
import java.time.LocalDate
import kotlin.time.TestTimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

private val TODAY = LocalDate.parse("2024-03-20")
private val CARRIED = DayLog(TODAY, FlowLevel.MEDIUM, listOf("tired"), "a note", carried = true)

/** What Log does to a flow that was carried over from yesterday. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class LogCarriedTest {
  private val logs = FakeLogRepository()
  private val settings = FakeSettingsRepository()
  private val store = ViewModelStore()

  @Before fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @After fun resetMain() = Dispatchers.resetMain()

  private fun TestScope.model(): LogViewModel {
    val eager = UnconfinedTestDispatcher(testScheduler)
    val words = LogSettings(settings) { builtInSymptom(RuntimeEnvironment.getApplication(), it) }
    val writes = Writes(CoroutineScope(eager))
    val factory = viewModelFactory {
      initializer {
        LogViewModel(
            logs,
            words,
            MutableStateFlow(TODAY),
            writes,
            Splashes(TestTimeSource()),
            SavedStateHandle(),
            emptyFlow(),
        )
      }
    }
    val model = ViewModelProvider.create(store, factory)[LogViewModel::class]
    backgroundScope.launch(eager) { model.state.collect {} }
    return model
  }

  private suspend fun stored() = logs.history.first().logs[TODAY]

  @Test
  fun `the state says that the day's flow is carried`() = runTest {
    logs.saveDay(CARRIED)
    assertTrue(model().state.value!!.flowCarried)

    logs.saveDay(CARRIED.copy(carried = false))
    advanceUntilIdle()
    assertFalse(model().state.value!!.flowCarried)
  }

  @Test
  fun `a pick of another level clears the mark`() = runTest {
    logs.saveDay(CARRIED)

    model().onEvent(LogEvent.FlowTapped(TODAY, FlowLevel.HEAVY))

    assertEquals(CARRIED.copy(flow = FlowLevel.HEAVY, carried = false), stored())
  }

  @Test
  fun `the chosen level picked keeps the flow, and picked again clears it`() = runTest {
    logs.saveDay(CARRIED)
    val model = model()

    model.onEvent(LogEvent.FlowTapped(TODAY, FlowLevel.MEDIUM))
    assertEquals(CARRIED.copy(carried = false), stored())

    model.onEvent(LogEvent.FlowTapped(TODAY, FlowLevel.MEDIUM))
    assertEquals(CARRIED.copy(flow = null, carried = false), stored())
  }

  @Test
  fun `Keep it clears the mark and nothing else`() = runTest {
    logs.saveDay(CARRIED)

    model().onEvent(LogEvent.KeepFlow(TODAY))

    assertEquals(CARRIED.copy(carried = false), stored())
  }

  @Test
  fun `symptoms and the note leave the mark`() = runTest {
    logs.saveDay(CARRIED)
    val model = model()

    model.onEvent(LogEvent.SymptomTapped(TODAY, "achy"))
    model.onEvent(LogEvent.NoteTyped(TODAY, "another"))
    model.onEvent(LogEvent.NoteLeft)

    assertEquals(CARRIED.copy(symptoms = listOf("tired", "achy"), note = "another"), stored())
  }
}
