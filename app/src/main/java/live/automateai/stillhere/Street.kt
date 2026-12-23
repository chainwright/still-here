package live.automateai.stillhere

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ObjectAudioComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.AudioResource
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.tracking.hand.HandJoint
import com.pico.spatial.tracking.hand.HandPose
import com.pico.spatial.tracking.hand.HandTrackingProvider
import com.pico.spatial.tracking.hmd.HMDPose
import com.pico.spatial.tracking.hmd.HMDTrackingProvider
import java.io.File
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import live.automateai.stillhere.core.Cloth
import live.automateai.stillhere.core.Placing
import live.automateai.stillhere.core.Spot
import live.automateai.stillhere.core.Waving

object Curtain {
    /** Where the light falls when the headset knows of no window: the curtain of the emulator's bedroom, as it is seen from the bed's end. */
    val DRAWN = Cloth(Spot(-4.65f, Placing.EYE + 0.52f, -2.59f), 90f, 2.64f)
    val PX = IntSize(1350, 1286)
}

/**
 * What happens outside, once the note by the window has been settled. The garbage truck stops behind the curtain, its
 * lights throw its shadow on the cloth, and the driver waves. He gives the person about twenty seconds to look. If they wave
 * back, he sees it.
 */
class Street(private val context: Context) {
    /** The curtain, or the window, of the room the person is in. */
    var cloth by mutableStateOf(Curtain.DRAWN)

    val truck = voice()
    private val horn = voice()

    /** How far the light has come across the curtain, and where the front of the truck is (0 is the left edge, 1 the right). */
    val light = Animatable(0f)
    val front = Animatable(OUT_RIGHT)

    /** The arm: how far it is out of the window, and how it leans. */
    val raised = Animatable(0f)
    val lean = Animatable(0f)
    var standing by mutableStateOf(false)
        private set

    /** The person has waved back. */
    var answered by mutableStateOf(false)
        private set
    private var handUp by mutableStateOf(false)

    /** A mouse or a pinch is holding the curtain. */
    @Volatile var pressed = false

    /** His lights dip once for whoever waved. */
    val beam = Animatable(1f)

    /** An open hand held up, a press on the lit curtain, or "wave back" by name. */
    fun greet(up: Boolean = true) {
        handUp = up && standing
        if (handUp) answered = true
    }

    fun addTo(world: Entity) {
        world.addChild(truck)
        world.addChild(horn)
        horn.moveTo(REST, cloth)
    }

    suspend fun pass(world: Entity?, lookOver: (Boolean) -> Unit, waved: () -> Unit) = coroutineScope {
        val hands = launch { watchHands() }
        var gone = false
        try {
            answered = false
            // If the person left while he was here, he comes again from the start.
            light.snapTo(0f)
            front.snapTo(OUT_RIGHT)
            raised.snapTo(0f)
            lean.snapTo(0f)
            beam.snapTo(1f)
            val (comes, honks, goes) = withContext(Dispatchers.IO) { listOf("truck_comes", "two_honks", "truck_goes").map(::load) }
            val honk = withContext(Dispatchers.IO) { load("one_honk") }
            val engine = truck.playAudio(comes)
            coroutineScope {
                launch { light.animateTo(1f, tween(4_200)) }
                launch {
                    delay(1_000)
                    front.animateTo(REST, tween(5_200, easing = LinearOutSlowInEasing)) { truck.moveTo(value, cloth) }
                }
            }
            standing = true
            waitForEyes(world, lookOver)
            delay(700)
            horn.playAudio(honks)
            delay(450)
            coroutineScope {
                launch { raised.animateTo(1f, tween(480)) }
                launch {
                    delay(250)
                    wave(honk, waved)
                }
            }
            raised.animateTo(0f, tween(420))
            // the hand came up only as his went down: he has seen it all the same
            if (!answered && withTimeoutOrNull(1_600) { snapshotFlow { answered }.first { it } } != null) {
                raised.animateTo(1f, tween(380))
                wave(honk, waved)
                raised.animateTo(0f, tween(420))
            }
            delay(900)
            standing = false
            engine?.fade(0f, 1_500)
            horn.playAudio(goes) // the same engine, pulling away; it moves off with the shadow
            coroutineScope {
                launch { front.animateTo(OUT_LEFT, tween(5_600, easing = FastOutLinearInEasing)) { horn.moveTo(value, cloth) } }
                launch {
                    delay(3_800)
                    light.animateTo(0f, tween(2_600))
                }
            }
            gone = true
        } catch (e: IllegalStateException) {
            Log.e(TAG, "street", e) // a silent street is not a reason to stop the evening
            waved()
        } finally {
            hands.cancel()
            standing = false
            handUp = false
            truck.stopAllAudio()
            if (!gone) horn.stopAllAudio() // otherwise he is still heard driving away
        }
    }

    /** He waves for a while. If somebody waves back he stops short, honks once, and goes on wider for as long as the hand is up. */
    private suspend fun wave(honk: AudioResource, waved: () -> Unit) {
        var i = 0
        var seen = false
        var until = 9 // long enough to be waved back to
        while (i < until || seen && handUp && i < LONGEST) {
            if (i == 1) waved()
            if (answered && !seen) {
                seen = true
                lean.animateTo(0f, tween(180))
                delay(320)
                horn.playAudio(honk)
                beam.animateTo(0.3f, tween(130))
                beam.animateTo(1f, tween(260))
                until = i + 6
            }
            val far = if (seen) 27f else 17f
            lean.animateTo(if (i % 2 == 0) far else 2f - far, tween(if (seen) 360 else 400))
            i++
        }
        lean.animateTo(0f, tween(260))
    }

    /** Runs only while the truck is there. Without the permission, or without hands, nothing comes of it and nobody is told. */
    private suspend fun watchHands() {
        if (context.checkSelfPermission(HANDS) != PackageManager.PERMISSION_GRANTED) return
        val hands = HandTrackingProvider()
        val head = HMDTrackingProvider()
        try {
            Log.i(TAG, "street: hands ${hands.supportState} ${hands.start()} ${head.start()}")
            var since = 0L
            hands.dataFlow.collect { d ->
                val eyes = head.latestData?.hmdPose?.position?.y ?: Placing.EYE
                val up = isUp(d.right, eyes) || isUp(d.left, eyes)
                val now = SystemClock.uptimeMillis()
                if (!up) since = 0L else if (since == 0L) since = now
                if (up && now - since > 200) greet() else if (!up && handUp && !pressed) greet(up = false)
            }
        } catch (e: RuntimeException) {
            if (e is CancellationException) throw e
            Log.w(TAG, "street: no hands", e)
        } finally {
            runCatching { hands.stop() }
            runCatching { head.stop() }
        }
    }

    /** Returns once the person faces the window, or has been given long enough to. */
    private suspend fun waitForEyes(world: Entity?, lookOver: (Boolean) -> Unit) {
        val head = HMDTrackingProvider()
        try {
            Log.i(TAG, "street: waiting, head ${head.supportState} ${head.start()}")
            val window = world.place(cloth.at.let { Vector3(it.x, it.y, it.z) })
            val seen: suspend () -> Boolean = { withTimeoutOrNull(3_500) { head.dataFlow.first { it.hmdPose.sees(window) } } != null }
            if (seen()) return
            lookOver(true)
            withTimeoutOrNull(PATIENCE_MS) { head.dataFlow.first { it.hmdPose.sees(window) } }
            lookOver(false)
        } catch (e: RuntimeException) {
            Log.w(TAG, "street: no head pose", e) // then he waves to whoever is there
        } finally {
            runCatching { head.stop() }
        }
    }

    /** The engine refuses asset paths ("Illegal file type") but plays a file, so each sound is copied out once. */
    private fun load(name: String): AudioResource {
        val f = File(context.filesDir, "$name.mp3")
        if (!f.exists()) {
            val part = File(context.filesDir, "$name.part")
            context.assets.open("sounds/$name.mp3").use { i -> part.outputStream().use { i.copyTo(it) } }
            part.renameTo(f)
        }
        return AudioResource.load(name, Uri.fromFile(f), context)
    }

    companion object {
        const val OUT_RIGHT = 1.04f
        const val REST = 0.05f
        const val OUT_LEFT = -1.9f
        private const val PATIENCE_MS = 16_000L
        private const val LONGEST = 24
    }
}

const val HANDS = "com.picovr.permission.HAND_TRACKING"

private fun isUp(hand: HandPose?, eyes: Float): Boolean {
    fun at(i: HandJoint.Index) = hand?.joint(i)?.position?.let { Spot(it.x, it.y, it.z) }
    return Waving.up(at(HandJoint.Index.WRIST) ?: return false, at(HandJoint.Index.MIDDLE_TIP) ?: return false, at(HandJoint.Index.THUMB_TIP) ?: return false, at(HandJoint.Index.INDEX_TIP) ?: return false, eyes)
}

private fun voice() =
    Entity().apply {
        if (components[TransformComponent::class.java] == null) components.set(TransformComponent())
        components.set(ObjectAudioComponent().apply { volume = 1f })
    }

/** The cab is a little behind the front, and the street a little behind the cloth. */
private fun Entity.moveTo(front: Float, cloth: Cloth) {
    val across = (front + 0.2f - 0.5f) * cloth.wide
    val a = Math.toRadians(cloth.yaw.toDouble())
    val s = sin(a).toFloat()
    val c = cos(a).toFloat()
    components[TransformComponent::class.java]?.setPosition(Vector3(cloth.at.x + c * across - s * 1.2f, Placing.EYE - 0.4f, cloth.at.z - s * across - c * 1.2f))
}

/** A point of the home, where it is after the home has been moved back onto its pin. */
private fun Entity?.place(p: Vector3): Vector3 {
    val t = this?.components?.get(TransformComponent::class.java) ?: return p
    val o = t.position
    val r = turn(t.quaternion.x, t.quaternion.y, t.quaternion.z, t.quaternion.w, p.x, p.y, p.z)
    return Vector3(o.x + r[0], o.y + r[1], o.z + r[2])
}

/** Whether [p] is within 34 degrees of where the head points. */
private fun HMDPose.sees(p: Vector3): Boolean {
    val f = turn(rotation.x, rotation.y, rotation.z, rotation.w, 0f, 0f, -1f)
    val x = p.x - position.x
    val y = p.y - position.y
    val z = p.z - position.z
    val cos = (f[0] * x + f[1] * y + f[2] * z) / sqrt(x * x + y * y + z * z).coerceAtLeast(0.01f)
    return Math.toDegrees(acos(cos.coerceIn(-1f, 1f)).toDouble()) < 34
}

/** The vector (vx, vy, vz) turned by the quaternion (x, y, z, w). */
internal fun turn(x: Float, y: Float, z: Float, w: Float, vx: Float, vy: Float, vz: Float): FloatArray {
    val tx = 2 * (y * vz - z * vy)
    val ty = 2 * (z * vx - x * vz)
    val tz = 2 * (x * vy - y * vx)
    return floatArrayOf(vx + w * tx + y * tz - z * ty, vy + w * ty + z * tx - x * tz, vz + w * tz + x * ty - y * tx)
}

/** The light of the truck on the cloth. The shadow is not painted: it is cut out of the light. */
@Composable
fun CurtainLight(street: Street) {
    if (street.light.value == 0f) return
    val cloth = ImageBitmap.imageResource(R.drawable.street_light)
    val truck = ImageBitmap.imageResource(R.drawable.street_truck)
    val arm = ImageBitmap.imageResource(R.drawable.street_arm)
    val idle by rememberInfiniteTransition(label = "idle").animateFloat(-1f, 1f, infiniteRepeatable(tween(70), RepeatMode.Reverse), label = "idle")
    val spoken = if (street.standing) 
        Modifier.semantics {
            contentDescription = if (street.answered) "The driver has seen you. He waves again." else "A truck stops outside. Somebody waves."
            liveRegion = LiveRegionMode.Polite
            onClick("wave back") { street.greet(); true }
        }.pointerInput(Unit) {
            detectTapGestures(onPress = {
                street.pressed = true
                street.greet()
                tryAwaitRelease()
                street.pressed = false
                street.greet(up = false)
            })
        } else Modifier
    Canvas(Modifier.size((Curtain.PX.width / 2).dp, (Curtain.PX.height / 2).dp).then(spoken).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        val w = size.width
        val h = size.height
        drawImage(cloth, dstSize = IntSize(w.toInt(), h.toInt()), alpha = 0.84f * street.beam.value)
        // the light comes round from the right, and leaves to the left
        val on = street.light.value
        val going = street.front.value < Street.REST - 0.01f
        if (on < 1f) {
            val edge = if (going) w * on * 1.6f else w * (1f - on) * 1.6f - 0.6f * w
            val brush = if (going) Brush.horizontalGradient(listOf(Color.White, Color.White.copy(alpha = 0f)), edge - 0.6f * w, edge)
            else Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0f), Color.White), edge, edge + 0.6f * w)
            drawRect(brush, blendMode = BlendMode.DstIn)
        }
        val k = 0.57f * h / truck.height
        val x = street.front.value * w
        val y = 1.06f * h - truck.height * k + (if (street.standing) idle * 0.0011f * h else 0f)
        drawImage(truck, dstOffset = IntOffset(x.toInt(), y.toInt()), dstSize = IntSize((truck.width * k).toInt(), (truck.height * k).toInt()), alpha = 0.94f, blendMode = BlendMode.DstOut)
        val up = street.raised.value
        if (up > 0f) {
            // the shoulder is in the side window; the arm comes up out of it
            val s = Offset(x + 425 * k, y + 310 * k)
            val a = 1.2f * k * (0.35f + 0.65f * up)
            rotate(street.lean.value - 55f * (1f - up), s) {
                drawImage(arm, dstOffset = IntOffset((s.x - 110 * a).toInt(), (s.y - 400 * a).toInt()), dstSize = IntSize((arm.width * a).toInt(), (arm.height * a).toInt()), alpha = 0.94f, blendMode = BlendMode.DstOut)
            }
        }
    }
}

/** The same light, come in through the window: a pale window that slides along the wall by the bed, where the person is still looking. */
@Composable
fun WallLight(street: Street) {
    // it is there while the truck moves; once he has stopped, the only light left is on the curtain
    val on = street.light.value * (abs(street.front.value - Street.REST) / 0.35f).coerceIn(0f, 1f)
    if (on == 0f) return
    val cloth = ImageBitmap.imageResource(R.drawable.street_light)
    val far = ((Street.OUT_RIGHT - street.front.value) / (Street.OUT_RIGHT - Street.OUT_LEFT)).coerceIn(0f, 1f)
    Canvas(Modifier.size(700.dp, 500.dp).graphicsLayer { alpha = on * 0.34f }) {
        withTransform({
            translate(left = size.width * (0.04f + 0.5f * far), top = size.height * 0.1f)
            transform(Matrix().apply { values[Matrix.SkewX] = -0.22f })
        }) {
            val w = size.width * 0.17f
            val h = size.height * 0.72f
            for (pane in 0..1) drawImage(cloth, dstOffset = IntOffset((size.width * 0.14f + pane * w * 1.06f).toInt(), 0), dstSize = IntSize(w.toInt(), h.toInt()))
        }
    }
}
