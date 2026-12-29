package dev.alinanova.tidalwatch.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.alinanova.tidalwatch.R
import dev.alinanova.tidalwatch.core.predict.factOfDay
import dev.alinanova.tidalwatch.ui.common.BUTTON_HEIGHT
import dev.alinanova.tidalwatch.ui.common.FlowSlider
import dev.alinanova.tidalwatch.ui.common.TidalOutlinedButton
import dev.alinanova.tidalwatch.ui.common.listedWords
import dev.alinanova.tidalwatch.ui.theme.TidalCard
import dev.alinanova.tidalwatch.words.flowLabel
import dev.alinanova.tidalwatch.words.sharkFacts
import dev.alinanova.tidalwatch.words.symptomLabel
import java.time.LocalDate

/** The column inside Home's scroll, for the test that it fits. */
internal const val HOME_CONTENT_TAG = "home-content"

/**
 * The web app's `renderHome`. It draws no background, so that the tide shows behind it. [tips] is
 * the Tips card, under the quick card.
 */
@Composable
fun HomeScreen(
    state: HomeState,
    onEvent: (HomeEvent) -> Unit,
    modifier: Modifier = Modifier,
    tips: (@Composable () -> Unit)? = null,
) {
  Column(
      modifier.fillMaxSize().verticalScroll(rememberScrollState()),
      horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(
        Modifier.widthIn(max = 640.dp)
            .fillMaxWidth()
            .testTag(HOME_CONTENT_TAG)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // One item, so that the sentences take no room while there are none.
      Column {
        NoticeCard(state.logsSetAside, R.string.logs_set_aside) {
          onEvent(HomeEvent.SetAsideOkTapped)
        }
        NoticeCard(state.lockNotRestored, R.string.home_restored_without_lock) {
          onEvent(HomeEvent.NotRestoredOkTapped)
        }
        StatusCard(state)
      }
      state.startCard?.let { StartCardView(it, onEvent) }
      Buttons(state, onEvent)
      QuickCardView(state, onEvent)
      tips?.invoke()
      Text(
          stringResource(R.string.shark_fact, factOf(state.today)),
          // On the page's own colour, so that a high tide does not run through the words.
          Modifier.background(MaterialTheme.colorScheme.background, RoundedCornerShape(12.dp))
              .padding(horizontal = 6.dp, vertical = 2.dp),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          style = MaterialTheme.typography.bodyMedium,
      )
    }
  }
  HomeSheets(state, onEvent)
}

@Composable
private fun StartCardView(card: StartCard, onEvent: (HomeEvent) -> Unit) {
  TidalCard(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text(stringResource(R.string.start_card, flowLabel(card.flow)))
      Button(
          { onEvent(HomeEvent.CheckTapped(card.day)) },
          Modifier.fillMaxWidth().heightIn(min = BUTTON_HEIGHT),
      ) {
        Text(stringResource(R.string.button_check))
      }
    }
  }
}

/** The shark fact of [today], in the app's language. */
@Composable
private fun factOf(today: LocalDate): String {
  val facts = sharkFacts()
  return facts.at(factOfDay(today, facts.count))
}

/** The one main button, for the status, and a smaller way to add a shark week from the past. */
@Composable
private fun Buttons(state: HomeState, onEvent: (HomeEvent) -> Unit) {
  val active = (state.status as? HomeStatus.Active)?.started
  Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
    Button(
        { onEvent(if (active != null) HomeEvent.EndTapped(active) else HomeEvent.StartTapped) },
        Modifier.fillMaxWidth().heightIn(min = BUTTON_HEIGHT),
    ) {
      Text(stringResource(if (active != null) R.string.button_ended else R.string.button_started))
    }
    TextButton({ onEvent(HomeEvent.AddEarlierTapped) }) {
      Text(stringResource(R.string.button_add_earlier))
    }
  }
}

@Composable
private fun QuickCardView(state: HomeState, onEvent: (HomeEvent) -> Unit) {
  val quick = state.quick
  val title =
      if (state.status is HomeStatus.Active) R.string.quick_title_active else R.string.quick_title
  TidalCard(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(
          stringResource(title),
          Modifier.semantics { heading() },
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
      )
      if (quick.flows) {
        FlowSlider(
            quick.flow,
            quick.flowCarried,
            { onEvent(HomeEvent.FlowTapped(state.today, it)) },
            { onEvent(HomeEvent.KeepFlow(state.today)) },
        )
      }
      Feeling(quick.selected)
      TidalOutlinedButton(
          { onEvent(HomeEvent.LogTapped(state.today)) },
          Modifier.fillMaxWidth().heightIn(min = BUTTON_HEIGHT),
      ) {
        Text(stringResource(R.string.button_add_symptoms))
      }
    }
  }
}

/** Today's picked symptoms in one line, in their words, or that none is picked yet. */
@Composable
private fun Feeling(selected: List<String>) {
  val line =
      if (selected.isEmpty()) {
        stringResource(R.string.home_feeling_none)
      } else {
        stringResource(R.string.home_feeling, listedWords(selected.map { symptomLabel(it) }))
      }
  Text(line, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
