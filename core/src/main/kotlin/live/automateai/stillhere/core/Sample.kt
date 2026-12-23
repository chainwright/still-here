package live.automateai.stillhere.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** The sample home: three notes of a parent of a seven-year-old. What is written on the backs is kept from the first launch on. */
object Sample {
    const val WINDOW = "window"
    const val BED = "bed"
    const val SHELF = "shelf"

    /** The truck comes on Mondays, so the last wave was on one. */
    private val LAST_WAVE = LocalDate.of(2026, 12, 7)

    /** The same home in the places found for it. The person's own notes stay where they hung them. */
    fun hangIn(home: Home, found: Layout): Home =
        home.copy(
            notes =
                home.notes.map {
                    when (it.id) {
                        WINDOW -> it.copy(spot = found.window)
                        BED -> it.copy(spot = found.bed ?: Placing.sight(0f, -12f, 2.9f), saying = if (found.bed == null) "every night" else "every night, in this bed")
                        SHELF -> it.copy(spot = found.shelf)
                        else -> it
                    }
                }
        )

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
                        markDate = LAST_WAVE,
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
