package live.automateai.stillhere

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.concurrent.Executors
import live.automateai.stillhere.core.Home
import live.automateai.stillhere.core.Layout
import live.automateai.stillhere.core.Mark
import live.automateai.stillhere.core.Paper
import live.automateai.stillhere.core.Rules
import live.automateai.stillhere.core.Sample
import live.automateai.stillhere.core.Spot

/** Holds the home while the app runs, and writes it down after every change of it. */
class Keeper(context: Context) {
    private val file = File(context.filesDir, "home.txt")
    private val disk = AtomicFile(file)
    private val writer = Executors.newSingleThreadExecutor()

    var home: Home by mutableStateOf(Sample.home(LocalDate.now()))
        private set

    /** A blank note held up to a place, before anything is written on it. Not kept: an empty note means nothing. */
    var draft: Spot? by mutableStateOf(null)

    /** The draft has been hung: it stays one step behind until the note itself has been drawn. */
    var leaving by mutableStateOf(false)

    /** How many of the living sample notes are lit. On the first evening they come on one by one, after the dark. */
    var lights by mutableStateOf(0)

    /** The person's first own note, while it shows them its back. */
    var fresh: String? by mutableStateOf(null)

    /** A line the room says now, whatever else it would say. */
    var wall: String? by mutableStateOf(null)

    /** The minute it is, for everything that says when. */
    var now: ZonedDateTime by mutableStateOf(ZonedDateTime.now())

    val dark: Boolean
        get() = Rules.dark(home, now)

    /** The truck is outside. Until it has gone the room asks for nothing else. */
    var passing by mutableStateOf(false)

    /** The driver has waved. If the last wave turned out not to be the last, this is when its lamp comes on. */
    var waved by mutableStateOf(false)

    /** The truck has been and gone. */
    var truckCame by mutableStateOf(false)

    /** He has only just gone, and the person is still turned to the window: the next words begin there. */
    var fromWindow by mutableStateOf(false)

    /** The room's words hang by the window for a moment, not straight ahead. */
    var wordsByWindow by mutableStateOf(false)

    /** It is another Monday evening, and the truck has not been past yet since the room was opened. */
    var truckDue by mutableStateOf(false)

    /** The person is in the room. Nothing happens at the window while they are away. */
    var roomOpen by mutableStateOf(false)

    /** The room opens, perhaps days after the app was started: the headset may have kept it in memory since then. */
    fun open() {
        roomOpen = true
        now = ZonedDateTime.now()
        truckDue = truckCame && Rules.truckIsDue(home, now)
    }

    init {
        val text = runCatching { disk.readFully().toString(Charsets.UTF_8) }.getOrNull()
        val kept = text?.let(Paper::read)
        if (text != null && kept == null) {
            Log.w(TAG, "home.txt cannot be read; kept aside")
            file.copyTo(File(file.parentFile, "home_unreadable.txt"), overwrite = true)
        }
        if (kept != null) home = kept
        if (home.evening) lights = 2
        truckCame = home.evening && home[Sample.WINDOW]?.mark != Mark.PENCIL
        waved = truckCame
        Log.i(TAG, "home: kept=${kept != null} evening=${home.evening} own=${home.own.map { it.title }}")
        if (kept == null) write(home)
    }

    /** The sample notes go to the places that have been found for them. Without a bed in the room, the note says nothing of one. */
    fun hangIn(found: Layout) = change { Sample.hangIn(it, found) }

    fun change(f: (Home) -> Home) {
        val next = f(home)
        if (next == home) return
        home = next
        write(next)
    }

    private fun write(h: Home) {
        writer.execute {
            val out = disk.startWrite()
            try {
                out.write(Paper.write(h).toByteArray())
                disk.finishWrite(out)
                Log.i(TAG, "written: evening=${h.evening} own=${h.own.size}")
            } catch (e: java.io.IOException) {
                disk.failWrite(out)
                Log.e(TAG, "home.txt not written", e)
            }
        }
    }
}
