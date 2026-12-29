package dev.alinanova.tidalwatch.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.glance.appwidget.updateAll
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/**
 * The one way the app asks for a drawing of the widgets. Glance keeps a widget's session alive for
 * about 45 seconds after a drawing, and in that time `updateAll` does not run `provideGlance`
 * again: the content it composed stays. So the content watches [count], which each request raises,
 * and reads the stores again when it changes. Without this, a lock set a moment after a drawing
 * would leave the status on the home screen.
 */
internal object WidgetRedraw {
  private val counter = MutableStateFlow(0)

  /** Raised by each request. Only its changes matter, not its value. */
  val count: StateFlow<Int> = counter.asStateFlow()

  /** Asks the content of every session to read again, then has Glance update every widget. */
  suspend fun all(context: Context) {
    counter.update { it + 1 }
    TidalWidget().updateAll(context.applicationContext)
  }
}

/**
 * The looks of the widget over time: one for each value of [redraws], read again from the stores
 * (the date too), and [first] for the value [firstRedraw] that `provideGlance` read at, so that
 * nothing is read twice at the start. A request that comes while a read is under way drops that
 * read for a newer one. The reads run on the IO dispatcher, not in the composition.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun looksOf(
    first: WidgetLook,
    firstRedraw: Int,
    redraws: StateFlow<Int>,
    read: suspend (LocalDate) -> WidgetLook,
): Flow<WidgetLook> = redraws.mapLatest { n ->
  if (n == firstRedraw) first else withContext(Dispatchers.IO) { read(LocalDate.now()) }
}

/** [looksOf], as the state that the content draws. */
@Composable
internal fun liveLook(
    first: WidgetLook,
    firstRedraw: Int,
    redraws: StateFlow<Int>,
    read: suspend (LocalDate) -> WidgetLook,
): State<WidgetLook> =
    remember(first, firstRedraw, redraws) { looksOf(first, firstRedraw, redraws, read) }
        .collectAsState(first)
