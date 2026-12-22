package live.automateai.stillhere

import android.util.Log
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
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

/** Switched-off panels are neither drawn nor clickable. */
fun Entity.enable(on: Boolean) {
    enabled = on
}

private fun spot(v: Vector3) = Spot(v.x, v.y, v.z)

/** The sample home is laid out for the emulator's bedroom: window on the left, bed ahead, shelves on the right. */
private val SAMPLE_SPOTS =
    mapOf(
        Sample.WINDOW to spot(at(-26f, 0f, 2.4f)),
        Sample.BED to spot(at(0f, -15f, 2.4f)),
        Sample.SHELF to spot(at(24f, 2f, 2.4f)),
    )

private val OWN_IDS = (0 until Rules.MAX_OWN).map { "own$it" }
private val NOTE_IDS = SAMPLE_SPOTS.keys.toList() + OWN_IDS

// Depths, nearest first: notes 2.4 m, the clickable air just behind them, the glow, the words on the wall, the dusk.
private const val AIR_Z = -2.45f
private const val AIR_SCALE = 9f
val AIR_PX = IntSize(1200, 1000)
val NOTE_PX = IntSize(760, 720)
private val SHADE_PX = IntSize(920, 712)
private const val NOTE_SCALE = 2.4f

/**
 * One pixel of a panel at scale 1, in metres. The SDK reports empty bounds for panels, so this is measured in the
 * emulator: a note lands within half a percent of the picture from the click.
 */
const val M_PER_PX = 0.00041f

/** The middle of the card is lower than the middle of its panel: the thread takes the top. */
private const val CARD_BELOW_CENTRE_PX = 88f

/** The body of one note in the room: its entity and how far it has turned on its thread. */
class Body(val id: String) {
    var entity: Entity? = null
    val turn = Animatable(0f)
    var sway by mutableStateOf(0f)

    /** The shadow behind the sheet. It narrows as the paper turns. */
    var shade: Entity? = null

    /** Nobody hangs paper dead level. */
    private val roll = when (id) { Sample.WINDOW -> 1.6f; Sample.BED -> -1.1f; Sample.SHELF -> 0.7f; "draft" -> 0f; else -> if (id.hashCode() % 2 == 0) 0.9f else -1.3f }

    /** The back shows from the moment the paper is edge-on. */
    val backShows: Boolean
        get() = turn.value > 90f

    fun hang(s: Spot?) {
        val e = entity ?: return
        e.enable(s != null)
        shade?.enable(s != null)
        if (s == null) return
        // A note hung farther away is made larger, so it reads the same from where the person stands.
        val scale = NOTE_SCALE * Placing.distance(s) / 2.4f
        // The paper really turns in the room. Past edge-on the other side is drawn, so its writing is never mirrored.
        val t = if (backShows) turn.value - 180f else turn.value
        e.components[TransformComponent::class.java]?.apply {
            setPosition(Vector3(s.x, s.y + CARD_BELOW_CENTRE_PX * M_PER_PX * scale, s.z))
            setScaleVector(Vector3(scale, scale, scale))
            setEulerAngles(EulerAngles(0f, EulerAngles.degreeToRadian(Placing.yaw(s) + t + sway), EulerAngles.degreeToRadian(roll)))
        }
        shade?.components?.get(TransformComponent::class.java)?.apply {
            // light comes from the window on the left and from above: the shadow falls right and down
            val k = 1.02f
            setPosition(Vector3(s.x * k + 0.018f, Placing.EYE + (s.y - Placing.EYE) * k - 0.022f, s.z * k))
            setScaleVector(Vector3(scale * k * abs(cos(Math.toRadians((t + sway).toDouble()))).toFloat().coerceAtLeast(0.06f), scale * k, scale))
            setEulerAngles(EulerAngles(0f, EulerAngles.degreeToRadian(Placing.yaw(s)), EulerAngles.degreeToRadian(roll)))
        }
    }
}

@Composable
fun Room(keeper: Keeper) {
    val context = LocalContext.current
    val home = keeper.home
    val truck = remember { Truck(context.applicationContext) }
    val bodies = remember { NOTE_IDS.associateWith(::Body) }
    val rig = remember { Rig(keeper) }
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    var ready by remember { mutableStateOf(false) }
    var root by remember { mutableStateOf<Entity?>(null) }
    val anchor = remember { Anchor(context.applicationContext) }

    DisposableEffect(Unit) {
        keeper.roomOpen = true
        rig.start(context)
        onDispose {
            rig.stop(context)
            truck.entity.stopAllAudio()
            keeper.roomOpen = false
            keeper.draft = null
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            now = ZonedDateTime.now()
            delay(5_000)
        }
    }
    // The truck comes by once, when the window note is first turned.
    val windowRead = home[Sample.WINDOW]?.read == true
    val readBefore = remember { windowRead }
    LaunchedEffect(windowRead) {
        if (windowRead && !readBefore) {
            delay(1_400)
            truck.pass()
        }
    }
    // The last back is read first; only then does the room change.
    LaunchedEffect(Rules.dayIsOver(home)) {
        if (Rules.dayIsOver(home)) {
            delay(3_600)
            keeper.change(Rules::evening)
        }
    }
    for (body in bodies.values) {
        val note = home[body.id]
        val spot = note?.spot ?: SAMPLE_SPOTS[body.id].takeIf { note != null }
        val turned = note?.turned == true
        LaunchedEffect(turned) {
            val goal = if (turned) 180f else 0f
            if (ready) body.turn.animateTo(goal, tween(1_200)) else body.turn.snapTo(goal)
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
    LaunchedEffect(root) { root?.let { anchor.settle(it) } }
    LaunchedEffect(Unit) { // PROBE
        try {
            com.pico.spatial.sense.plane.PlaneTrackingManager.start()
            delay(4000)
            val all = com.pico.spatial.sense.plane.PlaneTrackingManager.loadAllAnchors()
            Log.i(TAG, "PROBE planes ${all.size} state=${com.pico.spatial.sense.plane.PlaneTrackingManager.state}")
            all.forEach { Log.i(TAG, "PROBE ${it.semantics} ${it.planeOrientation} ${it.transform.position} ${it.transform.rotation} ${it.boundingBoxSize}") }
            com.pico.spatial.sense.mesh.MeshTrackingManager.start()
            delay(3000)
            Log.i(TAG, "PROBE mesh ${com.pico.spatial.sense.mesh.MeshTrackingManager.loadAllAnchors().size}")
        } catch (e: Throwable) { Log.e(TAG, "PROBE", e) }
    }
    val draftBody = remember { Body("draft") }
    LaunchedEffect(ready, keeper.draft) { if (ready) draftBody.hang(keeper.draft) }
    val glows = remember { HashMap<String, Entity>() }
    LaunchedEffect(ready, home) {
        if (ready) for ((id, e) in glows) {
            val n = home[id]
            val s = n?.spot ?: SAMPLE_SPOTS[id]
            e.enable(home.evening && n?.alive == true && s != null)
            if (s != null) placeBehind(e, s)
        }
    }
    var air by remember { mutableStateOf<Entity?>(null) }
    LaunchedEffect(ready, Rules.canHang(home)) { if (ready) air?.enable(Rules.canHang(home)) }

    SpatialView(
        initial = { content, attachments ->
            val world = Entity()
            if (world.components[TransformComponent::class.java] == null) world.components.set(TransformComponent())
            content.addEntity(world)
            world.hide() // until it is back in its place
            rig.furnish(context, world)
            world.addChild(truck.entity)
            fun panel(id: String, where: Vector3, scale: Float): Entity? =
                attachments.entity(id)?.also { e ->
                    e.components[TransformComponent::class.java]?.apply {
                        setPosition(where)
                        setScaleVector(Vector3(scale, scale, scale))
                    }
                    world.addChild(e)
                }
            panel("dusk", at(0f, 0f, 4.2f), 32f)
            panel("words", at(0f, 19f, 2.9f), 2.8f)
            air = panel("air", Vector3(0f, Placing.EYE, AIR_Z), AIR_SCALE)
            for (id in NOTE_IDS) {
                panel("glow_$id", at(0f, 0f, 2.7f), 2.6f)?.let { glows[id] = it }
                bodies.getValue(id).shade = panel("shade_$id", at(0f, 0f, 2.45f), NOTE_SCALE)
                bodies.getValue(id).entity = panel(id, at(0f, 0f, 2.4f), NOTE_SCALE)
            }
            draftBody.shade = panel("shade_draft", at(0f, 0f, 2.45f), NOTE_SCALE)
            draftBody.entity = panel("draft", at(0f, 0f, 2.4f), NOTE_SCALE)
            Log.i(TAG, "room is ready")
            root = world
            ready = true
        },
        attachments = {
            AttachmentPanel("dusk", IntSize(1600, 1000), CENTER) { Dusk(keeper.home.evening) }
            AttachmentPanel("words", IntSize(1440, 420), CENTER) { WallWords(keeper) }
            AttachmentPanel("air", AIR_PX, CENTER) {
                Air { p ->
                    keeper.draft = Placing.onPanel(p.x, p.y, AIR_PX.width, AIR_PX.height, M_PER_PX * AIR_SCALE, Placing.EYE, AIR_Z + 0.05f)
                }
            }
            for (id in NOTE_IDS) {
                AttachmentPanel("glow_$id", IntSize(1000, 800), CENTER) { Glow(keeper.home.evening && keeper.home[id]?.mark == Mark.BLANK) }
                AttachmentPanel("shade_$id", SHADE_PX, CENTER) { Shade(keeper.home.evening) }
                AttachmentPanel(id, NOTE_PX, CENTER) { NotePanel(keeper, bodies.getValue(id), now) }
            }
            AttachmentPanel("shade_draft", SHADE_PX, CENTER) { Shade(keeper.home.evening) }
            AttachmentPanel("draft", NOTE_PX, CENTER) { DraftPanel(keeper, now) }
        },
    )
}

private fun placeBehind(e: Entity, s: Spot) {
    val k = 1.12f
    val scale = 2.6f * Placing.distance(s) / 2.4f
    e.components[TransformComponent::class.java]?.apply {
        setPosition(Vector3(s.x * k, Placing.EYE + (s.y - Placing.EYE) * k, s.z * k))
        setScaleVector(Vector3(scale, scale, scale))
        setEulerAngles(EulerAngles(0f, EulerAngles.degreeToRadian(Placing.yaw(s)), 0f))
    }
}
