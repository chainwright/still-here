package live.automateai.stillhere.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** What is written on the back of a note. */
enum class Mark {
    /** You have accepted it is over. Nothing removes it. */
    INK,

    /** You suspect. It can be rubbed out, or held until it turns to ink. */
    PENCIL,

    /** It still happens. */
    BLANK,
}

/** When a ritual comes round. No days means every day; no time means "some time that day". */
data class Rhythm(val days: Set<DayOfWeek> = emptySet(), val time: LocalTime? = null, val known: Boolean = true) {
    companion object {
        /** It still happens, but nobody said when. */
        val UNSAID = Rhythm(known = false)
    }
}

/** A point in the room, in metres from the place where the person stood when the room was opened. */
data class Spot(val x: Float, val y: Float, val z: Float)

data class Note(
    val id: String,
    val title: String,
    /** The rhythm in the words of the person: "every Monday, from this window". Empty on their own notes. */
    val saying: String = "",
    val rhythm: Rhythm = Rhythm.UNSAID,
    /** The printed line on the back: "The last time Mom called". */
    val prompt: String = "The last time",
    val mark: Mark = Mark.BLANK,
    val markDate: LocalDate? = null,
    /** One more handwritten line, waiting under a date until the date is ink. */
    val after: String = "",
    val turned: Boolean = false,
    /** Its back has been read at least once. */
    val read: Boolean = false,
    /** Somebody tried to rub this ink out. */
    val rubbedInVain: Boolean = false,
    val own: Boolean = false,
    val spot: Spot? = null,
) {
    /** A note is alive when nothing is written on its back. */
    val alive: Boolean
        get() = mark == Mark.BLANK

    /** Its last time has very likely been. Nobody has to settle it by day: the dark will show it. */
    val past: Boolean
        get() = after.isNotEmpty() && mark != Mark.BLANK
}

/** The whole home: everything the app remembers between two evenings. */
data class Home(
    val notes: List<Note>,
    val seededOn: LocalDate,
    /** The first evening has been: the three samples have been read, and the home is the person's own. */
    val evening: Boolean = false,
    /** The day that first evening came. It may come at any hour; later ones keep to the clock. */
    val eveningOn: LocalDate? = null,
) {
    operator fun get(id: String): Note? = notes.firstOrNull { it.id == id }

    val own: List<Note>
        get() = notes.filter { it.own }

    val samples: List<Note>
        get() = notes.filter { !it.own }

    internal fun change(id: String, f: (Note) -> Note): Home = copy(notes = notes.map { if (it.id == id) f(it) else it })
}
