package live.automateai.stillhere.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

/** The sample home: three notes of a parent of a seven-year-old. Dates are fixed on the first launch and then stay. */
object Sample {
    const val WINDOW = "window"
    const val BED = "bed"
    const val SHELF = "shelf"

    fun home(today: LocalDate): Home =
        Home(
            seededOn = today,
            notes =
                listOf(
                    Note(
                        id = WINDOW,
                        title = "Leo waves at the garbage truck",
                        saying = "every Monday, from this window",
                        rhythm = Rhythm(setOf(DayOfWeek.MONDAY)),
                        prompt = "The last time Leo ran to wave",
                        mark = Mark.PENCIL,
                        // The truck comes on Mondays, so the last wave was on one.
                        markDate = today.minusWeeks(7).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
                        after = "He's seven now.",
                    ),
                    Note(
                        id = BED,
                        title = "One more chapter",
                        saying = "every night, in this bed",
                        rhythm = Rhythm(emptySet(), LocalTime.of(20, 0)),
                        prompt = "The last time Leo asked for one more",
                        mark = Mark.PENCIL,
                        markDate = today.minusDays(11),
                    ),
                    Note(
                        id = SHELF,
                        title = "Mom's call",
                        saying = "every Sunday, 7:50 pm",
                        rhythm = Rhythm(setOf(DayOfWeek.SUNDAY), LocalTime.of(19, 50)),
                        prompt = "The last time Mom called",
                    ),
                ),
        )
}
