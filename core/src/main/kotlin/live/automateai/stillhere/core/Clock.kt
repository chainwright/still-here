package live.automateai.stillhere.core

import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** The next time a ritual comes round, in the two short lines a note has room for. */
data class NextTime(val day: String, val left: String)

object Clock {
    /** A ritual that has just begun is happening, not "in 7 days". */
    const val HAPPENING_MIN = 30L

    private val HM = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
    private val MD = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)

    /** "7:50 pm", the way it is said in a home that puts out the garbage. */
    fun clock(t: LocalTime): String = t.format(HM).lowercase(Locale.ENGLISH)

    fun date(d: LocalDate): String = d.format(MD)

    /** The coming occurrence. For a rhythm without a time this is the start of that day. */
    fun next(r: Rhythm, now: ZonedDateTime): ZonedDateTime? {
        if (!r.known) return null
        for (i in 0..7L) {
            val d = now.toLocalDate().plusDays(i)
            if (r.days.isNotEmpty() && d.dayOfWeek !in r.days) continue
            val t = r.time ?: return d.atStartOfDay(now.zone)
            val at = d.atTime(t).atZone(now.zone)
            if (at.plusMinutes(HAPPENING_MIN).isAfter(now)) return at
        }
        return null
    }

    fun say(r: Rhythm, now: ZonedDateTime): NextTime {
        val at = next(r, now) ?: return NextTime("still happens", "")
        val days = ChronoUnit.DAYS.between(now.toLocalDate(), at.toLocalDate())
        val time = r.time
        val evening = time != null && time >= LocalTime.of(18, 0)
        val name =
            when (days) {
                0L -> if (evening) "tonight" else "today"
                1L -> if (evening) "tomorrow night" else "tomorrow"
                7L -> "next " + at.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
                else -> "this " + at.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
            }
        val day = if (time == null) name else "$name, ${clock(time)}"
        // Whole minutes, rounded up: at 19:30:10 the 19:50 call is still "in 20 minutes".
        val mins = (Duration.between(now, at).seconds + 59) / 60
        val left =
            when {
                time == null -> if (days == 0L) "" else plural(days, "day")
                mins <= 0 -> "now"
                mins < 60 -> plural(mins, "minute")
                days == 0L || mins < 24 * 60 -> plural((mins + 30) / 60, "hour")
                else -> plural(days, "day")
            }
        return NextTime(day, left)
    }

    private fun plural(n: Long, unit: String) = "in $n $unit" + if (n == 1L) "" else "s"
}
