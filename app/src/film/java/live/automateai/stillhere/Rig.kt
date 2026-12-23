package live.automateai.stillhere

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.tracking.hand.HandTrackingProvider
import com.pico.spatial.tracking.hmd.HMDPose
import com.pico.spatial.tracking.hmd.HMDTrackingProvider
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import live.automateai.stillhere.core.Hearing
import live.automateai.stillhere.core.Rules
import live.automateai.stillhere.core.Sample
import live.automateai.stillhere.core.Spot

/**
 * Filming equipment, only in the `film` build: commands from the take driver, and the hand itself, drawn from the
 * joints the SDK reports, because the emulator tracks a hand and shows none.
 */
class Rig(private val keeper: Keeper) {
    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private val commands =
        object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) {
                Log.i(TAG, "film: ${i?.action}")
                when (i?.action) {
                    RESET -> keeper.change { now -> // the day the film is set on, in the places already found
                        Sample.home(i.getStringExtra("day")?.let(LocalDate::parse) ?: LocalDate.now()).run { copy(notes = notes.map { n -> now[n.id]?.let { n.copy(spot = it.spot, saying = it.saying) } ?: n }) }
                    }
                    HANG -> {
                        val text = i.getStringExtra("text").orEmpty()
                        keeper.change { Rules.hang(it, text, Hearing.rhythm(text), Spot(0.5f, 1.9f, -2.4f)) }
                    }
                }
            }
        }

    fun start(context: Context) {
        val f = IntentFilter(RESET).apply { addAction(HANG) }
        if (android.os.Build.VERSION.SDK_INT >= 33) context.registerReceiver(commands, f, Context.RECEIVER_EXPORTED)
        else @Suppress("UnspecifiedRegisterReceiverFlag") context.registerReceiver(commands, f)
    }

    fun stop(context: Context) {
        context.unregisterReceiver(commands)
        scope.cancel()
    }

    fun furnish(context: Context, world: Entity) {
        val hand = DrawnHand(world) { keeper.dark }
        scope.launch {
            val head = HMDTrackingProvider()
            head.start()
            var pose: HMDPose? = null
            launch { head.dataFlow.collectLatest { pose = it.hmdPose } }
            val hands = HandTrackingProvider()
            Log.i(TAG, "film: hand ${hands.supportState} ${hands.start()}")
            // When tracking ends the last joints stay in the flow, so a hand that has gone quiet is taken away.
            hands.dataFlow.collectLatest { d ->
                // PICO CLI moves the camera, but the emulator goes on reporting the hand as if the head were still at the start.
                val h = pose
                hand.follow(d.right?.handJoints?.associate { it.index.ordinal to if (h == null) it.position else h.carry(it.position) })
                delay(350)
                hand.follow(null)
            }
        }
    }

    private companion object {
        const val RESET = "live.automateai.stillhere.film.RESET"
        const val HANG = "live.automateai.stillhere.film.HANG"
    }
}

private fun HMDPose.carry(p: Vector3): Vector3 {
    val r = turn(rotation.x, rotation.y, rotation.z, rotation.w, p.x, p.y - position.y, p.z)
    return Vector3(position.x + r[0], position.y + r[1], position.z + r[2])
}

/** A hand and a blue sleeve, put together from the 26 tracked joints: a ball in every joint, a rod on every bone. */
private class DrawnHand(world: Entity, private val night: () -> Boolean) {
    private class Rod(val a: Int, val b: Int, val r: Float)

    private val bones =
        buildList {
            for ((f, first) in listOf(2, 6, 11, 16, 21).withIndex()) {
                add(Rod(1, first, 0.018f))
                val n = if (f == 0) 3 else 4
                val thick = when (f) { 0 -> 0.0125f; 4 -> 0.0088f; else -> 0.0104f }
                for (k in 0 until n) add(Rod(first + k, first + k + 1, if (k == 0 && f > 0) 0.0145f else thick))
            }
            for ((a, b) in listOf(6 to 11, 11 to 16, 16 to 21, 7 to 12, 12 to 17, 17 to 22, 2 to 6, 0 to 11, 0 to 16, 0 to 21, 0 to 6)) add(Rod(a, b, 0.0145f))
            add(Rod(CUFF, ELBOW, 0.036f))
        }
    private val skin = PhysicallyBasedMaterial.create(BlendingMode.OPAQUE).apply { setRoughness(0.75f); setMetallic(0f) }
    private val wool = PhysicallyBasedMaterial.create(BlendingMode.OPAQUE).apply { setRoughness(1f); setMetallic(0f) }
    private val body =
        bones.map { rod ->
            listOf(MeshResource.createCylinder(1f, rod.r), MeshResource.createSphere(rod.r), MeshResource.createSphere(rod.r)).map { m ->
                ModelEntity(m, if (rod.a == CUFF) wool else skin).also { it.enable(false); world.addChild(it) }
            }
        }

    fun follow(tracked: Map<Int, Vector3>?) {
        val wrist = tracked?.get(1)
        if (tracked == null || wrist == null) {
            for (e in body.flatten()) e.enable(false)
            return
        }
        val k = if (night()) 1.15f else 1f // the evening light is weak, and the hand must still be seen
        skin.setBaseColor(Color4(0.80f * k, 0.58f * k, 0.46f * k, 1f))
        wool.setBaseColor(Color4(0.10f * k, 0.17f * k, 0.30f * k, 1f))
        // The arm goes on from the wrist, down and towards the person.
        val at = tracked + mapOf(CUFF to Vector3(wrist.x + 0.006f, wrist.y - 0.032f, wrist.z + 0.012f), ELBOW to Vector3(wrist.x + 0.05f, wrist.y - 0.26f, wrist.z + 0.10f))
        for ((rod, parts) in bones.zip(body)) {
            val a = at[rod.a]
            val b = at[rod.b]
            for (e in parts) e.enable(a != null && b != null)
            if (a == null || b == null) continue
            val dx = b.x - a.x
            val dy = b.y - a.y
            val dz = b.z - a.z
            val len = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-4f)
            parts[0].components[TransformComponent::class.java]?.apply {
                setPosition(Vector3((a.x + b.x) / 2, (a.y + b.y) / 2, (a.z + b.z) / 2))
                setScaleVector(Vector3(1f, len, 1f))
                setQuaternion(fromUp(dx / len, dy / len, dz / len))
            }
            parts[1].components[TransformComponent::class.java]?.setPosition(a)
            parts[2].components[TransformComponent::class.java]?.setPosition(b)
        }
    }

    /** The turn that takes "up" to the direction (x, y, z). */
    private fun fromUp(x: Float, y: Float, z: Float): Quat {
        val w = 1f + y
        if (w < 1e-4f) return Quat(1f, 0f, 0f, 0f)
        val n = kotlin.math.sqrt(z * z + x * x + w * w)
        return Quat(z / n, 0f, -x / n, w / n)
    }

    private companion object {
        const val ELBOW = 99
        const val CUFF = 98
    }
}
