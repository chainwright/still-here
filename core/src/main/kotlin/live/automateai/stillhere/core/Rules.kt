package live.automateai.stillhere.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZonedDateTime

/** The only ways a note can change. Nothing turns to ink without a person's hand. */
object Rules {
    /** How much of the pencil has to come off before the rest goes with it. */
    const val RUBBED_ENOUGH = 0.6f

    /** How long a still press takes to turn pencil to ink. */
    const val INK_HOLD_MS = 2000L

    /** How many notes of their own a person can hang. */
    const val MAX_OWN = 6

    const val MAX_TITLE = 60

    const val DUSK_HOUR = 18
    const val DAWN_HOUR = 5

    fun turn(home: Home, id: String): Home = home.change(id) { it.copy(turned = !it.turned, read = true) }

    /** A finger or a mouse has rubbed [share] (0..1) of what is written on the back. */
    fun rub(home: Home, id: String, share: Float): Home =
        home.change(id) {
            when {
                !it.turned || share < RUBBED_ENOUGH -> it
                it.mark == Mark.INK -> it.copy(rubbedInVain = true)
                it.mark == Mark.PENCIL -> it.copy(mark = Mark.BLANK, markDate = null)
                else -> it
            }
        }

    /** Pencil held still turns to ink, for good. On the blank back of a person's own note the same press pencils in [today]. */
    fun hold(home: Home, id: String, heldMs: Long, today: LocalDate): Home =
        home.change(id) {
            when {
                !it.turned || heldMs < INK_HOLD_MS -> it
                it.mark == Mark.PENCIL -> it.copy(mark = Mark.INK)
                it.mark == Mark.BLANK && it.own -> it.copy(mark = Mark.PENCIL, markDate = today)
                else -> it
            }
        }

    fun canHang(home: Home): Boolean = home.evening && home.samples.all { it.read } && home.own.size < MAX_OWN

    /** Hang a note of their own. Returns the same home when there is nothing to hang or no room left. */
    fun hang(home: Home, title: String, rhythm: Rhythm, spot: Spot): Home {
        val words = title.trim().replace(Regex("\\s+"), " ").take(MAX_TITLE).replaceFirstChar { it.titlecase() }
        if (words.isEmpty() || !canHang(home)) return home
        val used = home.own.map { it.id }.toSet()
        val id = (0 until MAX_OWN).map { "own$it" }.first { it !in used }
        return home.copy(notes = home.notes + Note(id = id, title = words, rhythm = rhythm, prompt = "The last time: $words", own = true, spot = spot))
    }

    /** Only a note the person hung can be taken down. */
    fun takeDown(home: Home, id: String): Home = home.copy(notes = home.notes.filterNot { it.id == id && it.own })

    /**
     * The day is over once the living notes have been read and their pencil is settled. The one that is past need not
     * have been turned: in the dark it is the note whose lamp does not come on, and the person goes to it.
     */
    fun dayIsOver(home: Home): Boolean =
        !home.evening && home.samples.all { it.read || it.past || it.mark == Mark.INK } && home.samples.none { it.mark == Mark.PENCIL && !it.past }

    /**
     * The first evening. A separate step, so the last back can be read before the room changes. Every note turns its face
     * back to the room: that is where the next time is written, and the one that is over is still to be found.
     */
    fun evening(home: Home, on: LocalDate): Home =
        if (!dayIsOver(home)) home else home.copy(evening = true, eveningOn = on, notes = home.notes.map { it.copy(turned = false) })

    /** Whether the room is dark now. The first evening comes when the notes have been read; every later one at six. */
    fun dark(home: Home, now: ZonedDateTime): Boolean =
        home.evening && (home.eveningOn == null || now.toLocalDate() == home.eveningOn || now.hour >= DUSK_HOUR || now.hour < DAWN_HOUR)

    /** The truck comes every Monday, not only on the first evening: once more whenever the room is opened on a dark Monday. */
    fun truckIsDue(home: Home, now: ZonedDateTime): Boolean =
        now.dayOfWeek == DayOfWeek.MONDAY && now.hour >= DUSK_HOUR && dark(home, now) && now.toLocalDate() != home.eveningOn

    /** What the dark room says before the lamps: how many of the three are over. Rubbing the window's date out can leave none; Mom's blank back can't be dated, so never all three. */
    fun darkLine(home: Home): String = when (home.samples.count { !it.alive }) {
        0 -> "All three\nstill happen."
        1 -> "One of the three has already\nhappened for the last time."
        else -> "Two of the three have already\nhappened for the last time."
    }

    /** The one line of help, or null when the room needs no words. */
    fun hint(home: Home): Hint? {
        val unread = home.samples.count { !it.read }
        if (home.evening) return if (unread > 0) Hint.WHICH_ONE else if (home.own.isEmpty()) Hint.WHAT_STILL_HAPPENS else null
        val living = home.samples.count { !it.read && !it.past }
        return when {
            unread == home.samples.size -> Hint.TURN_ONE
            living > 0 && unread > 1 -> Hint.TURN_OTHERS
            living > 0 -> Hint.TURN_LAST
            home.samples.any { it.mark == Mark.PENCIL && !it.past } -> Hint.PENCIL_LEFT
            else -> null
        }
    }

    /** Which note should stir, so a person with only a mouse sees what can be touched. */
    fun inviting(home: Home): String? = home.samples.filter { !it.read }.minByOrNull { if (it.past) 1 else 0 }?.takeIf { home.evening || !it.past }?.id
}

enum class Hint {
    TURN_ONE,
    TURN_OTHERS,
    TURN_LAST,
    PENCIL_LEFT,
    WHICH_ONE,
    WHAT_STILL_HAPPENS,
}
