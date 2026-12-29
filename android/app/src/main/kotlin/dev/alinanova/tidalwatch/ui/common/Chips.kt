package dev.alinanova.tidalwatch.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset

/** The web app's chips are pills at least this tall. */
private val CHIP_HEIGHT = 48.dp
private val CHIP_SHAPE = RoundedCornerShape(24.dp)

/** Chips side by side, wrapping onto more lines. */
@Composable
fun ChipRow(modifier: Modifier = Modifier, content: @Composable FlowRowScope.() -> Unit) {
  FlowRow(
      modifier,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
      content = content,
  )
}

/** A symptom that is or is not logged for the day. */
@Composable
fun SymptomChip(
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
  SelectChip(name, selected, onClick, modifier)
}

/** A chip that is not selected or not, such as "More…". */
@Composable
fun PlainChip(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
  AssistChip(
      onClick = onClick,
      label = { ChipLabel(label) },
      modifier = modifier.heightIn(min = CHIP_HEIGHT),
      shape = CHIP_SHAPE,
      colors =
          AssistChipDefaults.assistChipColors(
              containerColor = MaterialTheme.colorScheme.surface,
              labelColor = MaterialTheme.colorScheme.onSurface,
          ),
  )
}

@Composable
private fun SelectChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
  val colors = MaterialTheme.colorScheme
  val fill = colors.secondaryContainer
  val on = colors.onSecondaryContainer
  FilterChip(
      selected = selected,
      onClick = onClick,
      // Unselected, the label has the tick's room around it, so that a tap moves no chip.
      label = {
        ChipLabel(label, if (selected) Modifier else Modifier.sideRoom(FilterChipDefaults.IconSize))
      },
      modifier = modifier.heightIn(min = CHIP_HEIGHT),
      leadingIcon = if (selected) ({ Tick() }) else null,
      shape = CHIP_SHAPE,
      colors =
          FilterChipDefaults.filterChipColors(
              containerColor = colors.surface,
              labelColor = colors.onSurface,
              selectedContainerColor = fill,
              selectedLabelColor = on,
              selectedLeadingIconColor = on,
          ),
      border =
          FilterChipDefaults.filterChipBorder(
              enabled = true,
              selected = selected,
              selectedBorderColor = colors.primary,
              selectedBorderWidth = 2.dp,
          ),
  )
}

/** A long name wraps inside its chip, with room above and below. */
@Composable
private fun ChipLabel(text: String, modifier: Modifier = Modifier) {
  Text(text, modifier.padding(vertical = 6.dp))
}

/**
 * [width] of room, half on each side. Not two paddings: each would be rounded to whole pixels by
 * itself, and together they could miss the tick's width.
 */
private fun Modifier.sideRoom(width: Dp) = layout { measurable, constraints ->
  val room = width.roundToPx()
  val placeable = measurable.measure(constraints.offset(horizontal = -room))
  layout(placeable.width + room, placeable.height) { placeable.place(room / 2, 0) }
}
