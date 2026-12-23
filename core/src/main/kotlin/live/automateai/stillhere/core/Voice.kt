package live.automateai.stillhere.core

import java.time.ZonedDateTime

/** A note for somebody who does not see it: what is written, whether it is only pencil, whether its lamp is on. */
object Voice {
    fun note(note: Note, evening: Boolean, lamp: Boolean, now: ZonedDateTime, truckCame: Boolean = false): String {
        val said =
            if (note.turned) back(note, truckCame)
            else "${note.title}. ${(if (note.own || evening && lamp) Clock.say(note.rhythm, now).day else note.saying).capital()}."
        return if (!evening) said else said + if (lamp) " Its lamp is on." else " It is dark."
    }

    private fun back(note: Note, truckCame: Boolean): String {
        val date = note.markDate?.let(Clock::date)
        val written =
            when {
                date == null -> "nothing is written." + if (note.id == Sample.BED) " Nothing to write here yet." else ""
                note.mark == Mark.PENCIL -> "$date, maybe. It is only pencil."
                else -> "$date, in ink." + (if (note.after.isEmpty()) "" else " ${note.after}") + if (truckCame && note.id == Sample.WINDOW) " The truck still comes." else ""
            }
        // "The last time: Coffee with Dad" has its colon already
        return if (note.own) "${note.prompt}. ${written.capital()}" else "${note.prompt}: $written"
    }

    private fun String.capital() = replaceFirstChar { it.titlecase() }
}
