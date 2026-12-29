package dev.alinanova.tidalwatch.core.lists

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

class SymptomGroupsTest {
  @Test
  fun `every built-in symptom is in exactly one group, and the groups hold nothing else`() {
    val inGroups = BUILT_IN_GROUPS.values.flatten()

    assertEquals(DEFAULT_SYMPTOMS.sorted(), inGroups.sorted())
    assertEquals(inGroups.size, inGroups.toSet().size)
    assertFalse(SymptomGroup.YOUR_OWN in BUILT_IN_GROUPS)
  }

  @Test
  fun `the groups come in order with their names in the offered order and their counts`() {
    val groups = groupSymptoms(DEFAULT_SYMPTOMS, setOf("cramps", "headache", "tiredness"))

    assertEquals(
        listOf(
            SymptomGroup.BODY,
            SymptomGroup.MOOD_AND_MIND,
            SymptomGroup.ENERGY_AND_SLEEP,
            SymptomGroup.YOUR_OWN,
        ),
        groups.map { it.group },
    )
    assertEquals(
        listOf(
            "cramps",
            "bloating",
            "back pain",
            "headache",
            "chest tenderness",
            "skin breakouts",
            "nausea",
        ),
        groups[0].names,
    )
    assertEquals(listOf(2, 0, 1, 0), groups.map { it.picked })
    assertEquals(emptyList<String>(), groups[3].names)
  }

  @Test
  fun `own names and an old own name go under Your own, after the others, in order`() {
    val offered = DEFAULT_SYMPTOMS + listOf("sore knees", "cold feet")
    val groups = groupSymptoms(offered, setOf("sore knees", "cold feet", "anxious"))

    assertEquals(listOf("sore knees", "cold feet"), groups.last().names)
    assertEquals(2, groups.last().picked)
    assertEquals(1, groups[1].picked)
  }

  @Test
  fun `a name picked but not offered is not counted, and a name offered twice shows once`() {
    val groups = groupSymptoms(listOf("cramps", "cramps"), setOf("cramps", "gone"))

    assertEquals(listOf("cramps"), groups.first().names)
    assertEquals(1, groups.first().picked)
    assertEquals(listOf(SymptomGroup.BODY, SymptomGroup.YOUR_OWN), groups.map { it.group })
  }
}
