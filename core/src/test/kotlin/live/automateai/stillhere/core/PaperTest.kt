package live.automateai.stillhere.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaperTest {
    private val day = Sample.home(LocalDate.of(2027, 2, 3))

    private fun lived(): Home {
        var h = day
        for (n in day.notes) h = Rules.turn(h, n.id)
        h = Rules.evening(Rules.rub(h, Sample.BED, 1f), LocalDate.of(2027, 2, 3))
        return Rules.hang(h, "Папа = pancakes, \"№1\": 100% \\ #now", Rhythm(setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY), LocalTime.of(9, 5)), Spot(-0.123f, 1.9f, -2.4f))
    }

    @Test
    fun `what was written is what is read`() {
        for (h in listOf(day, Rules.turn(day, Sample.BED), lived())) assertEquals(h, Paper.read(Paper.write(h)))
    }

    @Test
    fun `the same home is the same text`() = assertEquals(Paper.write(lived()), Paper.write(lived()))

    @Test
    fun `the dates stay where they were on the first launch`() {
        val kept = Paper.read(Paper.write(day))!!
        assertEquals(LocalDate.of(2026, 12, 7), kept[Sample.WINDOW]!!.markDate)
        assertEquals(DayOfWeek.MONDAY, kept[Sample.WINDOW]!!.markDate!!.dayOfWeek)
    }

    @Test
    fun `a spoiled file is null and not a crash`() {
        val good = Paper.write(lived())
        assertNull(Paper.read(""))
        assertNull(Paper.read("hello"))
        assertNull(Paper.read(good.replace("version=1", "version=9")))
        for (cut in good.indices step 37) Paper.read(good.take(cut))
        assertTrue(good.lines().any { it.startsWith("own0.") })
        assertNull(Paper.read(good.lines().filterNot { it.startsWith("own0.mark=") }.joinToString("\n")))
    }

    @Test
    fun `a home from before the later evenings can still be read`() {
        val old = Paper.write(lived()).lines().filterNot { it.startsWith("eveningOn=") }.joinToString("\n")
        assertEquals(lived().copy(eveningOn = null), Paper.read(old))
    }
}
