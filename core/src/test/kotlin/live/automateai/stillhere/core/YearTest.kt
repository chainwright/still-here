package live.automateai.stillhere.core

import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Many homes, each lived in for a while: anything a hand can do, in any order, on any day, in any city. The law is the same every time. */
class YearTest {
    private val zones = listOf("America/Chicago", "America/New_York", "Europe/Kyiv", "Asia/Tokyo", "Australia/Lord_Howe", "Pacific/Honolulu").map(ZoneId::of)
    private val words = listOf("Pancakes", "  папа звонит ", "a\n b", "#1 = 100%", "日曜の電話", "x".repeat(90), "   ", "own0.title=stolen", "🥞")

    private fun live(seed: Int) {
        val r = Random(seed)
        var now = ZonedDateTime.of(2026, 12, 20, 9, 0, 0, 0, zones[0]).plusHours(r.nextLong(0, 9000))
        var home = Sample.home(now.toLocalDate())
        val story = mutableListOf<String>()
        fun law(before: Home) {
            val at = "home $seed: ${story.takeLast(8)}"
            assertEquals("what was written is what is read; $at", home, Paper.read(Paper.write(home)))
            for (n in before.notes.filter { it.mark == Mark.INK }) home[n.id]?.let { assertEquals("ink stays ink; $at", n.mark to n.markDate, it.mark to it.markDate) } ?: assertTrue("only an own note is taken down; $at", n.own)
            assertEquals("no two notes are one; $at", home.notes.size, home.notes.map { it.id }.toSet().size)
            assertEquals("the three stay; $at", 3, home.samples.size)
            assertTrue("no more than there is room for; $at", home.own.size <= Rules.MAX_OWN)
            assertTrue("an evening does not go back to morning; $at", !before.evening || home.evening)
            for (n in home.notes) {
                assertTrue("a date without a mark; $at", (n.mark == Mark.BLANK) == (n.markDate == null))
                assertTrue("a title is one clean line; $at", n.title.isNotBlank() && n.title == n.title.trim() && '\n' !in n.title && n.title.length <= Rules.MAX_TITLE)
                val next = Clock.next(n.rhythm, now)
                assertEquals("a known rhythm always comes round; $at", n.rhythm.known, next != null)
                if (next != null) {
                    val days = java.time.temporal.ChronoUnit.DAYS.between(now.toLocalDate(), next.toLocalDate())
                    assertTrue("not in the past and not past a week: $next at $now; $at", days in 0..7)
                    assertTrue("on its own day; $at", n.rhythm.days.isEmpty() || next.dayOfWeek in n.rhythm.days)
                    assertNotNull(Clock.say(n.rhythm, now).day)
                    assertTrue("no words about minus time; $at", '-' !in Clock.say(n.rhythm, now).left)
                }
            }
        }
        repeat(80) {
            val before = home
            val id = home.notes[r.nextInt(home.notes.size)].id
            when (r.nextInt(12)) {
                0, 1, 2 -> { home = Rules.turn(home, id); story += "turn $id" }
                3, 4 -> { home = Rules.rub(home, id, r.nextFloat()); story += "rub $id" }
                5, 6 -> { home = Rules.hold(home, id, r.nextLong(0, 4000), now.toLocalDate()); story += "hold $id" }
                7 -> { home = Rules.evening(home, now.toLocalDate()); story += "evening" }
                8 -> { home = Rules.hang(home, words.random(r), Rhythm(DayOfWeek.values().filter { r.nextInt(4) == 0 }.toSet(), if (r.nextBoolean()) LocalTime.of(r.nextInt(24), r.nextInt(60)) else null, r.nextInt(5) > 0), Spot(r.nextFloat(), 1f, -2f)); story += "hang" }
                9 -> { home = Rules.takeDown(home, id); story += "down $id" }
                10 -> { now = now.plusMinutes(r.nextLong(1, 20000)); story += "later $now" }
                else -> { now = now.withZoneSameInstant(zones.random(r)); story += "fly ${now.zone}" }
            }
            law(before)
        }
    }

    @Test
    fun `any year in any order keeps the law`() { for (seed in 1..3000) live(seed) }
}
