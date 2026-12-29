package dev.alinanova.tidalwatch.core.lists

/** The folding groups of Log's symptoms, in the order Log shows them. */
enum class SymptomGroup {
  BODY,
  MOOD_AND_MIND,
  ENERGY_AND_SLEEP,

  /** Every name that is in no other group: the user's added ones, and any old own name. */
  YOUR_OWN,
}

/**
 * Which built-in symptom is in which group. The names are the stored keys of [DEFAULT_SYMPTOMS], so
 * what is stored does not change. [SymptomGroup.YOUR_OWN] has none here: it takes the rest.
 */
val BUILT_IN_GROUPS: Map<SymptomGroup, List<String>> =
    mapOf(
        SymptomGroup.BODY to
            listOf(
                "cramps",
                "bloating",
                "back pain",
                "headache",
                "chest tenderness",
                "nausea",
                "skin breakouts",
            ),
        SymptomGroup.MOOD_AND_MIND to listOf("low mood", "irritable", "anxious", "dysphoria"),
        SymptomGroup.ENERGY_AND_SLEEP to listOf("tiredness", "trouble sleeping", "cravings"),
    )

/** One group as Log shows it: its [names] and how many of them are [picked]. */
data class ShownGroup(val group: SymptomGroup, val names: List<String>, val picked: Int)

/**
 * The groups of the names [offered] on Log, in the order of [SymptomGroup], each with its names and
 * how many of them are in [picked]. Within a group the names keep the order of [offered] (the
 * built-in symptoms as [DEFAULT_SYMPTOMS] has them, then the user's own). A name that is in no
 * built-in group is in [SymptomGroup.YOUR_OWN], which is always there, even with no names. A picked
 * name that is not offered is not counted, as it is not shown.
 */
fun groupSymptoms(offered: List<String>, picked: Set<String>): List<ShownGroup> {
  val groupOf = BUILT_IN_GROUPS.flatMap { (group, names) -> names.map { it to group } }.toMap()
  val byGroup = offered.distinct().groupBy { groupOf[it] ?: SymptomGroup.YOUR_OWN }
  return SymptomGroup.entries
      .map { group ->
        val names = byGroup[group].orEmpty()
        ShownGroup(group, names, names.count { it in picked })
      }
      .filter { it.names.isNotEmpty() || it.group == SymptomGroup.YOUR_OWN }
}
