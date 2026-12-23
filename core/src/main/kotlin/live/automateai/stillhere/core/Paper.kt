package live.automateai.stillhere.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.Properties
import java.io.StringReader
import java.io.StringWriter

/**
 * Writes the home to a plain text and reads it back. A file that cannot be read gives null, never a crash: the app then
 * starts from the sample home and keeps the unreadable text aside.
 */
object Paper {
    private const val VERSION = "1"

    fun write(home: Home): String {
        val p = Properties()
        p["version"] = VERSION
        p["seeded"] = home.seededOn.toString()
        p["evening"] = home.evening.toString()
        p["eveningOn"] = home.eveningOn?.toString() ?: ""
        p["notes"] = home.notes.joinToString(",") { it.id }
        for (n in home.notes) {
            fun put(k: String, v: String) { p["${n.id}.$k"] = v }
            put("title", n.title)
            put("saying", n.saying)
            put("prompt", n.prompt)
            put("after", n.after)
            put("mark", n.mark.name)
            put("markDate", n.markDate?.toString() ?: "")
            put("turned", n.turned.toString())
            put("read", n.read.toString())
            put("vain", n.rubbedInVain.toString())
            put("own", n.own.toString())
            put("known", n.rhythm.known.toString())
            put("days", n.rhythm.days.sorted().joinToString(" ") { it.name })
            put("time", n.rhythm.time?.toString() ?: "")
            put("spot", n.spot?.let { "${it.x} ${it.y} ${it.z}" } ?: "")
        }
        // Properties adds a dated comment; drop it so the same home is always the same text.
        val w = StringWriter().also { p.store(it, null) }
        return w.toString().lines().filter { it.isNotEmpty() && !it.startsWith("#") }.sorted().joinToString("\n")
    }

    fun read(text: String): Home? =
        runCatching {
                val p = Properties().apply { load(StringReader(text)) }
                require(p.getProperty("version") == VERSION)
                val ids = p.getProperty("notes").split(",").filter { it.isNotEmpty() }
                Home(
                    seededOn = LocalDate.parse(p.getProperty("seeded")),
                    evening = p.getProperty("evening").toBooleanStrict(),
                    eveningOn = p.getProperty("eveningOn", "").ifEmpty { null }?.let(LocalDate::parse),
                    notes = ids.map { note(p, it) },
                )
            }
            .getOrNull()

    private fun note(p: Properties, id: String): Note {
        fun get(k: String): String = requireNotNull(p.getProperty("$id.$k")) { "$id.$k" }
        return Note(
            id = id,
            title = get("title"),
            saying = get("saying"),
            prompt = get("prompt"),
            after = get("after"),
            mark = Mark.valueOf(get("mark")),
            markDate = get("markDate").ifEmpty { null }?.let(LocalDate::parse),
            turned = get("turned").toBooleanStrict(),
            read = get("read").toBooleanStrict(),
            rubbedInVain = get("vain").toBooleanStrict(),
            own = get("own").toBooleanStrict(),
            rhythm =
                Rhythm(
                    days = get("days").split(" ").filter { it.isNotEmpty() }.map(DayOfWeek::valueOf).toSet(),
                    time = get("time").ifEmpty { null }?.let(LocalTime::parse),
                    known = get("known").toBooleanStrict(),
                ),
            spot =
                get("spot").ifEmpty { null }?.split(" ")?.map { it.toFloat() }?.let { (x, y, z) -> Spot(x, y, z) },
        )
    }
}
