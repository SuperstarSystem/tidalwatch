package dev.alinanova.tidalwatch.ui.log

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import dev.alinanova.tidalwatch.R
import dev.alinanova.tidalwatch.core.lists.ShownGroup
import dev.alinanova.tidalwatch.core.lists.SymptomGroup
import dev.alinanova.tidalwatch.core.lists.groupSymptoms
import dev.alinanova.tidalwatch.ui.common.AddYourOwn
import dev.alinanova.tidalwatch.ui.common.ChipRow
import dev.alinanova.tidalwatch.ui.common.FieldLabel
import dev.alinanova.tidalwatch.ui.common.FieldLook
import dev.alinanova.tidalwatch.ui.common.SymptomChip
import dev.alinanova.tidalwatch.words.symptomLabel

/** A header is at least this tall, as every target is. */
private val HEADER_HEIGHT = 48.dp

/** The turn of the chevron when its group is open: it points up. */
private const val OPEN_TURN = 180f

/** The groups that are open, kept as their names through a rotation. */
private val OPEN_GROUPS =
    listSaver<Set<SymptomGroup>, String>(
        save = { open -> open.map { it.name } },
        restore = { names -> names.map { SymptomGroup.valueOf(it) }.toSet() },
    )

/**
 * "How it feels": the symptoms in folding groups. A group with a picked symptom starts open, and
 * the others start closed. What is open is kept through a rotation and the process being ended, for
 * the day shown: another day starts again from its own picks. A group the user opened stays open
 * when nothing is picked in it, and one the user closed stays closed with picks in it.
 */
@Composable
internal fun Feelings(state: LogState, onEvent: (LogEvent) -> Unit) {
  val groups =
      remember(state.symptoms, state.selected) { groupSymptoms(state.symptoms, state.selected) }
  var open by
      rememberSaveable(state.day, stateSaver = OPEN_GROUPS) {
        mutableStateOf(groups.filter { it.picked > 0 }.map { it.group }.toSet())
      }
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    FieldLabel(stringResource(R.string.log_feels))
    for (shown in groups) {
      val isOpen = shown.group in open
      GroupHeader(shown, isOpen) { open = if (isOpen) open - shown.group else open + shown.group }
      if (isOpen) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          ChipRow {
            for (name in shown.names) {
              SymptomChip(
                  symptomLabel(name),
                  name in state.selected,
                  { onEvent(LogEvent.SymptomTapped(state.day, name)) },
              )
            }
          }
          if (shown.group == SymptomGroup.YOUR_OWN) {
            AddYourOwn(
                FieldLook(
                    stringResource(R.string.log_add_own),
                    stringResource(R.string.log_add_hint),
                ),
                { onEvent(LogEvent.SymptomAdded(state.day, it)) },
            )
          }
        }
      }
    }
  }
}

/**
 * The button that folds a group: its name, how many are picked in it (said in words, and left out
 * at none), and a chevron that tells what a tap does. A screen reader reads it as one button that
 * is expanded or collapsed.
 */
@Composable
private fun GroupHeader(shown: ShownGroup, open: Boolean, onClick: () -> Unit) {
  val colors = MaterialTheme.colorScheme
  val state =
      stringResource(if (open) R.string.log_group_expanded else R.string.log_group_collapsed)
  Row(
      Modifier.fillMaxWidth()
          .heightIn(min = HEADER_HEIGHT)
          .clickable(role = Role.Button, onClick = onClick)
          .semantics(mergeDescendants = true) { stateDescription = state }
          .padding(vertical = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
  ) {
    // The count goes under the name, not beside it, so that a long word has the whole width.
    Column(Modifier.weight(1f)) {
      Text(
          groupName(shown.group),
          color = colors.onSurface,
          style = MaterialTheme.typography.titleSmall,
      )
      if (shown.picked > 0) {
        Text(
            pluralStringResource(R.plurals.log_group_picked, shown.picked, shown.picked),
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
      }
    }
    // A picture of the state, which the header already says in words: a chevron, up when open.
    Icon(
        painterResource(R.drawable.ic_expand),
        contentDescription = null,
        Modifier.rotate(if (open) OPEN_TURN else 0f),
        tint = colors.onSurfaceVariant,
    )
  }
}

@Composable
private fun groupName(group: SymptomGroup): String =
    stringResource(
        when (group) {
          SymptomGroup.BODY -> R.string.log_group_body
          SymptomGroup.MOOD_AND_MIND -> R.string.log_group_mood
          SymptomGroup.ENERGY_AND_SLEEP -> R.string.log_group_energy
          SymptomGroup.YOUR_OWN -> R.string.log_group_own
        }
    )
