package live.automateai.stillhere

import android.util.Log
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pico.spatial.core.ecs.AttachmentPanelComponent.Alignment.CENTER
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.foundation.content.SpatialView
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan
import kotlinx.coroutines.delay
import live.automateai.stillhere.core.Finding
import live.automateai.stillhere.core.Mark
import live.automateai.stillhere.core.Placing
import live.automateai.stillhere.core.Rules
import live.automateai.stillhere.core.Sample
import live.automateai.stillhere.core.Spot

/** A direction from the eye and a distance, as a point in the room. */
fun at(yawDeg: Float, pitchDeg: Float, dist: Float): Vector3 {
    val a = Math.toRadians(yawDeg.toDouble())
    val p = Math.toRadians(pitchDeg.toDouble())
    return Vector3((dist * sin(a)).toFloat(), (Placing.EYE + dist * tan(p)).toFloat(), (-dist * cos(a)).toFloat())
}

/** The room's words: how high, how far and how large they hang. */
private const val WORDS_UP = 19f
private const val WORDS_AT = 2.9f
private const val WORDS_SCALE = 2.8f
private val WORDS_PX = IntSize(1440, 420)

/** Switched-off panels are neither drawn nor clickable. */
fun Entity.enable(on: Boolean) {
    enabled = on
}

private fun spot(v: Vector3) = Spot(v.x, v.y, v.z)

/** The sample home is laid out for the emulator's bedroom: window on the left, bed ahead, shelves on the right. */
private val SAMPLE_SPOTS =
    mapOf(
        Sample.WINDOW to spot(at(-46f, 0f, 4.2f)), // at the edge of the curtain, and out of sight from where the person starts
        Sample.BED to spot(at(0f, -12f, 2.9f)),
        Sample.SHELF to spot(at(25f, 1f, 2.5f)),
    )

private val OWN_IDS = (0 until Rules.MAX_OWN).map { "own$it" }
private val NOTE_IDS = SAMPLE_SPOTS.keys.toList() + OWN_IDS

// Depths, nearest first: notes 2.3 to 2.9 m (the one by the window 4.2), the clickable air, the glow, the dusk.
// The air has to be farther than the farthest note: a panel that is nearer takes the press meant for the paper.
private val AIR_AT = SAMPLE_SPOTS.values.maxOf(Placing::distance) + 0.2f
private val AIR_SCALE = AIR_AT * 11f / 3f // the three sheets of air meet at the corners
private val GLOW_AT = AIR_AT + 0.3f

/** Behind the curtain, so the light on the cloth lies over the dark. */
private const val DUSK_AT = 6f

/** Measured on the seams of the dark: a panel is exactly 0.4 mm per pixel, and these must meet. */
private const val DUSK_M_PER_PX = 0.0004f
private val DUSK_PX = IntSize(600, 600)

/** Ahead, right, behind, left, above, below. Each looks at the person. */
private class Wall(val x: Float, val y: Float, val z: Float, val pitch: Float, val yaw: Float)
private val DUSK_WALLS =
    listOf(
        Wall(0f, 0f, -1f, 0f, 0f), Wall(1f, 0f, 0f, 0f, -90f), Wall(0f, 0f, 1f, 0f, 180f),
        Wall(-1f, 0f, 0f, 0f, 90f), Wall(0f, 1f, 0f, 90f, 0f), Wall(0f, -1f, 0f, -90f, 0f),
    )

private const val NOT_YET = "Not yet."
private const val LOOK = "Look to the window."

/** The places one can click: ahead, to the left and to the right. They meet at the corners. */
private val AIR = mapOf("ahead" to 0f, "left" to -90f, "right" to 90f)
val AIR_PX = IntSize(1330, 1000)
val NOTE_PX = IntSize(752, 544)
private val THREAD_PX = IntSize(16, 192)
private val SHADE_PX = IntSize(920, 712)

/** Half a card in the room, with a little air round it. */
private const val HALF_W = 0.38f
private const val HALF_H = 0.28f

/** Where the room speaks: no note goes over the words. */
private val WORDS = Placing.Taken(0f, 0.344f, 0.3f, 0.075f)
private const val NOTE_SCALE = 2.4f

/** The note by the window hangs farther away than the others, and is a larger sheet. */
private fun sheet(id: String, s: Spot?) = if (id == Sample.WINDOW && s != null) 1.6f * Placing.distance(s) / 4.2f else 1f

/**
 * One pixel of a panel at scale 1, in metres. The SDK reports empty bounds for panels, so this is measured in the
 * emulator: a note lands within half a percent of the picture from the click.
 */
const val M_PER_PX = 0.00041f

/** From the middle of the card to the middle of its thread. */
private const val THREAD_ABOVE_PX = 350f

/** The body of one note in the room: its entity and how far it has turned on its thread. */
class Body(val id: String) {
    var entity: Entity? = null
    val turn = Animatable(0f)
    var sway by mutableStateOf(0f)

    /** The shadow behind the sheet. It narrows as the paper turns. */
    var shade: Entity? = null
    var thread: Entity? = null

    /** Nobody hangs paper dead level. */
    private val roll = when (id) { Sample.WINDOW -> 1.6f; Sample.BED -> -1.1f; Sample.SHELF -> 0.7f; "draft" -> 0f; else -> if (id.hashCode() % 2 == 0) 0.9f else -1.3f }

    /** The back shows from the moment the paper is edge-on. */
    val backShows: Boolean
        get() = turn.value > 90f

    /** The bed note leans back against the pillow. */
    private val lean = if (id == Sample.BED) -14f else 0f

    fun hang(s: Spot?) {
        val e = entity ?: return
        e.enable(s != null)
        shade?.enable(s != null)
        thread?.enable(s != null)
        if (s == null) return
        val scale = NOTE_SCALE * sheet(id, s)
        // The paper really turns in the room. Past edge-on the other side is drawn, so its writing is never mirrored.
        val t = if (backShows) turn.value - 180f else turn.value
        e.components[TransformComponent::class.java]?.apply {
            setPosition(Vector3(s.x, s.y, s.z))
            setScaleVector(Vector3(scale, scale, scale))
            setEulerAngles(EulerAngles(lean, Placing.yaw(s) + t + sway, roll))
        }
        thread?.components?.get(TransformComponent::class.java)?.apply {
            setPosition(Vector3(s.x, s.y + THREAD_ABOVE_PX * M_PER_PX * scale, s.z))
            setScaleVector(Vector3(scale, scale, scale))
            setEulerAngles(EulerAngles(0f, Placing.yaw(s), 0f))
        }
        shade?.components?.get(TransformComponent::class.java)?.apply {
            // light comes from the window on the left and from above: the shadow falls right and down
            // A turning sheet swings half its width backwards, and one panel cuts another where they cross. So the
            // shadow steps back along the line of sight, and grows by as much: to the eye it stays where it was.
            val swing = abs(sin(Math.toRadians((t + sway).toDouble()))).toFloat()
            val k = 1.02f + (HALF_W + 0.04f) * sheet(id, s) * swing / Placing.distance(s)
            setPosition(Vector3(s.x * k + 0.018f, Placing.EYE + (s.y - Placing.EYE) * k - 0.022f, s.z * k))
            setScaleVector(Vector3(scale * k * abs(cos(Math.toRadians((t + sway).toDouble()))).toFloat().coerceAtLeast(0.06f), scale * k, scale))
            setEulerAngles(EulerAngles(lean, Placing.yaw(s), roll))
        }
    }
}

@Composable
fun Room(keeper: Keeper) {
    val context = LocalContext.current
    val home = keeper.home
    val street = remember { Street(context.applicationContext) }
    val bodies = remember { NOTE_IDS.associateWith(::Body) }
    val rig = remember { Rig(keeper) }
    val now = keeper.now
    var ready by remember { mutableStateOf(false) }
    var root by remember { mutableStateOf<Entity?>(null) }
    val anchor = remember { Anchor(context.applicationContext) }
    val finder = remember { Finder(context.applicationContext) }

    // Leaving by the Home button only puts the room away. It has to be known as closed, or the door would not open it again.
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val watch = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_START) keeper.open()
            if (e == Lifecycle.Event.ON_STOP) {
                keeper.roomOpen = false
                if (keeper.passing) keeper.wall = null
            }
        }
        owner.lifecycle.addObserver(watch)
        onDispose { owner.lifecycle.removeObserver(watch) }
    }
    DisposableEffect(Unit) {
        rig.start(context)
        onDispose {
            rig.stop(context)
            street.truck.stopAllAudio()
            keeper.roomOpen = false
            keeper.draft = null
            keeper.leaving = false
            keeper.wall = null // nothing said to a room that was left
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            keeper.now = ZonedDateTime.now()
            delay(5_000)
        }
    }
    // The note by the window has been settled, for good or for now: the truck still comes.
    val settled = keeper.dark && keeper.lights >= 2 && home[Sample.WINDOW]?.mark != Mark.PENCIL
    LaunchedEffect(settled, ready, keeper.roomOpen) {
        if (!settled || !ready || keeper.truckCame || !keeper.roomOpen) return@LaunchedEffect
        keeper.passing = true
        delay(2_200) // the ink is read first
        street.pass(root, lookOver = { keeper.wall = if (it) LOOK else null }, waved = { keeper.waved = true })
        keeper.waved = true
        keeper.fromWindow = true
        keeper.truckCame = true
        delay(1_500)
        keeper.passing = false
    }
    // Every other Monday evening he comes by himself, and the room asks for nothing.
    LaunchedEffect(ready, keeper.truckDue, keeper.roomOpen) {
        if (!ready || !keeper.truckDue || !keeper.roomOpen) return@LaunchedEffect
        delay(6_000)
        street.pass(root, lookOver = {}, waved = {})
        keeper.truckDue = false
    }
    // First the dark, with every note out. Then one line. Only then the lamps of what is still alive, one at a time.
    LaunchedEffect(home.evening) {
        if (home.evening && keeper.lights < 2) {
            delay(2_800)
            keeper.wall = Rules.darkLine(home)
            delay(3_800)
            keeper.lights = 1
            delay(2_800) // Mom's lamp comes last: long enough to fear it will not
            keeper.lights = 2
            delay(1_900)
            keeper.wall = null
        }
    }
    // The person's own note turns over by itself: there is already a line for the last time.
    LaunchedEffect(keeper.fresh) {
        val id = keeper.fresh ?: return@LaunchedEffect
        delay(2_200)
        keeper.change { h -> if (h[id]?.turned == false) Rules.turn(h, id) else h }
        delay(5_200)
        keeper.change { h -> if (h[id]?.turned == true) Rules.turn(h, id) else h }
        delay(900)
        keeper.wall = NOT_YET
        keeper.fresh = null // ends this effect, so the words are taken off the wall by the next one
    }
    LaunchedEffect(keeper.wall) {
        if (keeper.wall == NOT_YET) {
            delay(4_500)
            keeper.wall = null
        }
    }
    // The last back is read first; only then does the room change.
    LaunchedEffect(Rules.dayIsOver(home)) {
        if (Rules.dayIsOver(home)) {
            delay(3_600)
            keeper.now = ZonedDateTime.now()
            keeper.change { Rules.evening(it, keeper.now.toLocalDate()) }
        }
    }
    for (body in bodies.values) {
        val note = home[body.id]
        val spot = note?.spot ?: SAMPLE_SPOTS[body.id].takeIf { note != null }
        val turned = note?.turned == true
        LaunchedEffect(turned) {
            val goal = if (turned) 180f else 0f
            if (ready) body.turn.animateTo(goal, spring(dampingRatio = 0.62f, stiffness = 42f, visibilityThreshold = 0.1f)) else body.turn.snapTo(goal)
        }
        LaunchedEffect(ready, spot) { if (ready) snapshotFlow { body.turn.value + body.sway }.collect { body.hang(spot) } }
    }
    // One untouched note stirs on its thread: it can be turned.
    val inviting = Rules.inviting(home)
    LaunchedEffect(inviting, ready) {
        val body = bodies[inviting] ?: return@LaunchedEffect
        if (!ready) return@LaunchedEffect
        val t0 = System.nanoTime()
        try {
            while (true) withFrameNanos { body.sway = 7f * sin((it - t0) / 1e9 * 2 * Math.PI / 3.2).toFloat() }
        } finally {
            body.sway = 0f
        }
    }
    LaunchedEffect(root) {
        val world = root ?: return@LaunchedEffect
        anchor.settle(world) { finder.look(world, 7_000)?.also(keeper::hangIn)?.cloth }
        anchor.cloth?.let { street.cloth = it }
    }
    val draftBody = remember { Body("draft") }
    LaunchedEffect(ready, keeper.draft, keeper.leaving) {
        if (!ready) return@LaunchedEffect
        val s = keeper.draft
        if (s != null && !keeper.leaving) delay(160) // the panel still holds the picture of the last draft
        draftBody.hang(if (keeper.leaving) s?.towards(s.z * 1.015f) else s)
    }
    val glows = remember { HashMap<String, Entity>() }
    LaunchedEffect(ready, home, keeper.lights, keeper.waved, keeper.dark) {
        if (ready) for ((id, e) in glows) {
            val n = home[id]
            val s = n?.spot ?: SAMPLE_SPOTS[id]
            e.enable(keeper.dark && n != null && keeper.shines(n) && s != null)
            if (s != null) placeBehind(e, s, sheet(id, s))
        }
    }
    val air = remember { ArrayList<Entity>() }
    val truckHere = keeper.passing || keeper.truckDue
    val open = Rules.canHang(home) && keeper.lights >= 2 && keeper.fresh == null && !truckHere
    LaunchedEffect(ready, open) { if (ready) for (e in air) e.enable(open) }
    val canHang by rememberUpdatedState(open)
    fun hangAt(s: Spot) {
        val hung = keeper.home.notes.mapNotNull { n -> (n.spot ?: SAMPLE_SPOTS[n.id])?.let { Placing.taken(it, HALF_W * sheet(n.id, it), HALF_H * sheet(n.id, it)) } }
        keeper.draft = Placing.free(Placing.within(s), HALF_W, HALF_H, hung + WORDS)
    }
    // An empty panel still takes the presses meant for what is behind it, so the street's light is only there with the truck.
    val streetLight = remember { ArrayList<Entity>() }
    var words by remember { mutableStateOf<Entity?>(null) }
    val wordsAt = home[Sample.WINDOW]?.spot?.takeIf { keeper.wordsByWindow }
    LaunchedEffect(ready, words, wordsAt) {
        words?.components?.get(TransformComponent::class.java)?.apply {
            setPosition(at(wordsAt?.let(Finding::degrees) ?: 0f, WORDS_UP, WORDS_AT))
            setEulerAngles(EulerAngles(0f, wordsAt?.let(Placing::yaw) ?: 0f, 0f))
        }
    }
    var curtain by remember { mutableStateOf<Entity?>(null) }
    var wallLight by remember { mutableStateOf<Entity?>(null) }
    LaunchedEffect(ready, curtain, street.cloth) {
        val c = street.cloth
        val k = c.wide / (Curtain.PX.width * M_PER_PX)
        curtain?.components?.get(TransformComponent::class.java)?.apply {
            setPosition(Vector3(c.at.x, c.at.y, c.at.z))
            setEulerAngles(EulerAngles(0f, c.yaw, 0f))
            setScaleVector(Vector3(k, k, k))
        }
        // the light slides along the wall between the bed and the window, on whichever side that is
        wallLight?.components?.get(TransformComponent::class.java)?.setPosition(at(if (c.at.x > 0) 24f else -24f, 2f, 4.6f))
    }
    LaunchedEffect(ready, truckHere) { if (ready) for (e in streetLight) e.enable(truckHere) }

    SpatialView(
        initial = { content, attachments ->
            val world = Entity()
            if (world.components[TransformComponent::class.java] == null) world.components.set(TransformComponent())
            content.addEntity(world)
            world.hide() // until it is back in its place
            rig.furnish(context, world)
            street.addTo(world)
            fun panel(id: String, where: Vector3, scale: Float): Entity? =
                attachments.entity(id)?.also { e ->
                    e.components[TransformComponent::class.java]?.apply {
                        setPosition(where)
                        setScaleVector(Vector3(scale, scale, scale))
                    }
                    world.addChild(e)
                }
            // The dark is all round the person: turn your head and there is no edge to it.
            for ((i, w) in DUSK_WALLS.withIndex()) {
                panel("dusk_$i", Vector3(w.x * DUSK_AT, Placing.EYE + w.y * DUSK_AT, w.z * DUSK_AT), 2 * DUSK_AT / (DUSK_PX.width * DUSK_M_PER_PX))
                    ?.components?.get(TransformComponent::class.java)?.setEulerAngles(EulerAngles(w.pitch, w.yaw, 0f))
            }
            words = panel("words", at(0f, WORDS_UP, WORDS_AT), WORDS_SCALE)
            panel("curtain", at(-60f, 0f, 5f), 1f)?.let {
                curtain = it
                streetLight += it
            }
            panel("wall_light", at(-24f, 2f, 4.6f), 4.2f)?.let {
                wallLight = it
                streetLight += it
            }
            for ((side, facing) in AIR)
                panel("air_$side", at(facing, 0f, AIR_AT), AIR_SCALE)?.let {
                    it.components[TransformComponent::class.java]?.setEulerAngles(EulerAngles(0f, -facing, 0f))
                    air += it
                }
            for (id in NOTE_IDS) {
                panel("glow_$id", at(0f, 0f, 2.7f), 2.6f)?.let { glows[id] = it }
                bodies.getValue(id).shade = panel("shade_$id", at(0f, 0f, 2.45f), NOTE_SCALE)
                bodies.getValue(id).thread = panel("thread_$id", at(0f, 0f, 2.4f), NOTE_SCALE)
                bodies.getValue(id).entity = panel(id, at(0f, 0f, 2.4f), NOTE_SCALE)
            }
            draftBody.shade = panel("shade_draft", at(0f, 0f, 2.45f), NOTE_SCALE)
            draftBody.thread = panel("thread_draft", at(0f, 0f, 2.4f), NOTE_SCALE)
            draftBody.entity = panel("draft", at(0f, 0f, 2.4f), NOTE_SCALE)
            Log.i(TAG, "room is ready")
            root = world
            ready = true
        },
        attachments = {
            for (i in DUSK_WALLS.indices) AttachmentPanel("dusk_$i", DUSK_PX, CENTER) { Dusk(keeper.dark) }
            AttachmentPanel("words", WORDS_PX, CENTER) {
                // The words are in front of an empty place, and they ask for one: a press on them is a press on the place.
                Box(Modifier.fillMaxSize().pointerInput(Unit) {
                    detectTapGestures { p ->
                        val facing = keeper.home[Sample.WINDOW]?.spot?.takeIf { keeper.wordsByWindow }?.let(Finding::degrees) ?: 0f
                        if (canHang) hangAt(Placing.onWall(p.x, p.y, WORDS_PX.width, WORDS_PX.height, M_PER_PX * WORDS_SCALE, WORDS_AT, facing).let { it.copy(y = it.y + at(0f, WORDS_UP, WORDS_AT).y - Placing.EYE) })
                    }
                }) { WallWords(keeper) }
            }
            AttachmentPanel("curtain", Curtain.PX, CENTER) { CurtainLight(street) }
            AttachmentPanel("wall_light", IntSize(1400, 1000), CENTER) { WallLight(street) }
            for ((side, facing) in AIR) AttachmentPanel("air_$side", AIR_PX, CENTER) {
                Air(open, side) { p -> hangAt(Placing.onWall(p.x, p.y, AIR_PX.width, AIR_PX.height, M_PER_PX * AIR_SCALE, AIR_AT, facing)) }
            }
            for (id in NOTE_IDS) {
                AttachmentPanel("glow_$id", IntSize(1000, 800), CENTER) { Glow(keeper.dark && keeper.home[id]?.let(keeper::shines) == true) }
                AttachmentPanel("shade_$id", SHADE_PX, CENTER) { Shade(keeper.dark) }
                AttachmentPanel("thread_$id", THREAD_PX, CENTER) { Thread() }
                AttachmentPanel(id, NOTE_PX, CENTER) { NotePanel(keeper, bodies.getValue(id), now) }
            }
            AttachmentPanel("shade_draft", SHADE_PX, CENTER) { Shade(keeper.dark) }
            AttachmentPanel("thread_draft", THREAD_PX, CENTER) { Thread() }
            AttachmentPanel("draft", NOTE_PX, CENTER) { DraftPanel(keeper, now) }
        },
    )
}

/** The point on the same line of sight where the depth is [z]. */
private fun Spot.towards(z: Float): Spot = (z / this.z).let { Spot(x * it, Placing.EYE + (y - Placing.EYE) * it, z) }

private fun placeBehind(e: Entity, s: Spot, sheet: Float) {
    val k = (GLOW_AT / Placing.distance(s)).coerceAtLeast(1.2f)
    val scale = 2.6f * k * sheet
    e.components[TransformComponent::class.java]?.apply {
        setPosition(Vector3(s.x * k, Placing.EYE + (s.y - Placing.EYE) * k, s.z * k))
        setScaleVector(Vector3(scale, scale, scale))
        setEulerAngles(EulerAngles(0f, Placing.yaw(s), 0f))
    }
}
