package live.automateai.stillhere.core

import java.time.DayOfWeek
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.SUNDAY
import java.time.DayOfWeek.THURSDAY
import java.time.DayOfWeek.TUESDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalTime

/** Finds the rhythm in a person's own sentence. Offline, and it never adds a word of its own. */
object Hearing {
    private val DAYS =
        listOf(
            Regex("\\bmon(day)?s?\\b") to MONDAY,
            Regex("\\btue(s|sday)?s?\\b") to TUESDAY,
            Regex("\\bwed(nesday)?s?\\b") to WEDNESDAY,
            Regex("\\bthu(r|rs|rsday)?s?\\b") to THURSDAY,
            Regex("\\bfri(day)?s?\\b") to FRIDAY,
            Regex("\\bsat(urday)?s?\\b") to SATURDAY,
            Regex("\\bsun(day)?s?\\b") to SUNDAY,
        )
    // "The sun" and "we sat" are not days of the week. A short form counts only after "every" or "on".
    private val SHORT_NEEDS_CUE = setOf("sun", "sat", "wed", "mon", "fri", "tue", "tues", "thu", "thur", "thurs")
    private val AND = Regex("\\s*(,|&|/|\\+|,?\\s*and|or)\\s*")
    private val DAILY =
        Regex("\\b(every|each)\\s+(single\\s+)?(day|night|evening|morning|afternoon|bedtime|dinner|breakfast)\\b|\\bdaily\\b|\\bnightly\\b")
    private val CLOCK24 = Regex("\\b([01]?\\d|2[0-3])[:.]([0-5]\\d)\\s*(am|pm|a\\.m\\.|p\\.m\\.)?")
    private val CLOCK12 = Regex("\\b(1[0-2]|[1-9])\\s*(am|pm|a\\.m\\.|p\\.m\\.)")

    private val EVENING = Regex("\\b(evenings?|nights?|tonight|dinner|supper|bedtime|afternoons?)\\b")

    fun rhythm(sentence: String): Rhythm {
        val s = sentence.lowercase()
        val days = LinkedHashSet<DayOfWeek>()
        var heardTo = -1 // where the last day that counted ends: "every Mon, Wed and Fri" is three days
        for ((m, day) in DAYS.flatMap { (re, day) -> re.findAll(s).map { it to day } }.sortedBy { it.first.range.first })
            if (countsAsDay(s, m) || heardTo >= 0 && AND.matches(s.substring(heardTo, m.range.first))) {
                days += day
                heardTo = m.range.last + 1
            }
        if (Regex("\\bweekends?\\b").containsMatchIn(s)) days += listOf(SATURDAY, SUNDAY)
        if (Regex("\\bweekdays?\\b|\\bschool (days?|mornings?|nights?)\\b").containsMatchIn(s))
            days += listOf(MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY)
        val time = time(s)
        return when {
            days.isNotEmpty() -> Rhythm(days, time)
            DAILY.containsMatchIn(s) || time != null -> Rhythm(emptySet(), time)
            else -> Rhythm.UNSAID
        }
    }

    private fun countsAsDay(s: String, m: MatchResult): Boolean {
        if (m.value !in SHORT_NEEDS_CUE) return true
        val before = s.substring(0, m.range.first).trimEnd()
        return before.endsWith("every") || before.endsWith(" on") || before == "on"
    }

    private fun time(s: String): LocalTime? {
        CLOCK24.find(s)?.let { m -> return hour(m.groupValues[1].toInt(), m.groupValues[3].ifEmpty { half(s, m) })?.let { LocalTime.of(it, m.groupValues[2].toInt()) } }
        CLOCK12.find(s)?.let { m -> return hour(m.groupValues[1].toInt(), m.groupValues[2])?.let { LocalTime.of(it, 0) } }
        if (Regex("\\b(at )?noon\\b").containsMatchIn(s)) return LocalTime.NOON
        return null
    }

    /** "7:30" alone: the sentence says which half of the day. "19:50" and "07:30" have said it themselves. */
    private fun half(s: String, m: MatchResult): String {
        val h = m.groupValues[1]
        return if (h.startsWith("0") || h.toInt() !in 1..11) "" else if (EVENING.containsMatchIn(s)) "pm" else ""
    }

    private fun hour(h: Int, half: String): Int? =
        when {
            half.startsWith("p") -> if (h in 1..11) h + 12 else if (h == 12) 12 else null
            half.startsWith("a") -> if (h == 12) 0 else if (h in 1..11) h else null
            else -> h
        }
}
