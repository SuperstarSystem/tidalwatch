package dev.alinanova.tidalwatch.core.repo

import dev.alinanova.tidalwatch.core.model.DayLog
import dev.alinanova.tidalwatch.core.model.FlowLevel
import dev.alinanova.tidalwatch.core.model.SharkWeek
import java.time.LocalDate

// What an end set before a carried day does to it.

private val MARCH_3: LocalDate = LocalDate.parse("2026-03-03")
private val MARCH_4: LocalDate = LocalDate.parse("2026-03-04")

private fun carried(date: LocalDate, symptoms: List<String> = emptyList(), note: String = "") =
    DayLog(date, FlowLevel.MEDIUM, symptoms, note, carried = true)

private val OPEN_AT_MARCH_1 = SharkWeek(MARCH_1, null)

/** An open week from March 1 with a logged day, and what a carry may have left after it. */
private fun carriedFrom(vararg days: DayLog, weeks: List<SharkWeek> = listOf(OPEN_AT_MARCH_1)) =
    some(sharkWeeks = weeks, logs = listOf(LOGGED) + days, notStart = emptySet())

internal val CARRIED_END_CASES: List<ContractCase<LogRepository>> =
    listOf(
        leadsTo(
            "setEnd removes the carried flow of a day after the end and drops an empty day",
            carriedFrom(weeks = listOf(SharkWeek(MARCH_1, MARCH_3))),
            from = carriedFrom(carried(MARCH_4)),
        ) {
          setEnd(MARCH_1, MARCH_3)
        },
        leadsTo(
            "setEnd keeps the symptoms and note of a day whose carried flow it removes",
            carriedFrom(
                DayLog(MARCH_4, null, listOf("tired"), "slept", carried = false),
                weeks = listOf(SharkWeek(MARCH_1, MARCH_3)),
            ),
            from = carriedFrom(carried(MARCH_4, listOf("tired"), "slept")),
        ) {
          setEnd(MARCH_1, MARCH_3)
        },
        leadsTo(
            "setEnd keeps a flow after the end that is not carried",
            carriedFrom(
                DayLog(MARCH_4, FlowLevel.HEAVY, emptyList(), ""),
                weeks = listOf(SharkWeek(MARCH_1, MARCH_3)),
            ),
            from = carriedFrom(DayLog(MARCH_4, FlowLevel.HEAVY, emptyList(), "")),
        ) {
          setEnd(MARCH_1, MARCH_3)
        },
        leadsTo(
            "setEnd keeps a carried day on the end and before it",
            carriedFrom(
                carried(MARCH_3),
                carried(MARCH_4),
                weeks = listOf(SharkWeek(MARCH_1, MARCH_4)),
            ),
            from = carriedFrom(carried(MARCH_3), carried(MARCH_4)),
        ) {
          setEnd(MARCH_1, MARCH_4)
        },
        leadsTo(
            "setEnd with no end keeps carried days",
            carriedFrom(carried(MARCH_4)),
            from = carriedFrom(carried(MARCH_4), weeks = listOf(SharkWeek(MARCH_1, MARCH_3))),
        ) {
          setEnd(MARCH_1, null)
        },
        leadsTo(
            "setEnd keeps a carried day in the next shark week",
            carriedFrom(
                carried(MARCH_6),
                weeks = listOf(SharkWeek(MARCH_1, MARCH_3), SharkWeek(MARCH_5, null)),
            ),
            from =
                carriedFrom(
                    carried(MARCH_4),
                    carried(MARCH_6),
                    weeks = listOf(OPEN_AT_MARCH_1, SharkWeek(MARCH_5, null)),
                ),
        ) {
          setEnd(MARCH_1, MARCH_3)
        },
        leadsTo(
            "changeSharkWeek with an end removes the carried flow after it",
            carriedFrom(weeks = listOf(SharkWeek(MARCH_1, MARCH_3))),
            from = carriedFrom(carried(MARCH_4)),
        ) {
          changeSharkWeek(MARCH_1, MARCH_1, MARCH_3)
        },
        leadsTo(
            "changeSharkWeek with no end keeps carried days",
            carriedFrom(carried(MARCH_4)),
            from = carriedFrom(carried(MARCH_4), weeks = listOf(SharkWeek(MARCH_1, MARCH_3))),
        ) {
          changeSharkWeek(MARCH_1, MARCH_1, null)
        },
    )
