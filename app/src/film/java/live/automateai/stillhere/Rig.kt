package live.automateai.stillhere

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import com.pico.spatial.core.ecs.BoundingBox
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.LoadType
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MaterialCullingMode
import com.pico.spatial.core.ecs.resource.MeshModel
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector2
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.core.math.Vector4
import com.pico.spatial.tracking.hand.HandTrackingProvider
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import live.automateai.stillhere.core.Hearing
import live.automateai.stillhere.core.Placing
import live.automateai.stillhere.core.Rules
import live.automateai.stillhere.core.Sample
import live.automateai.stillhere.core.Spot

/**
 * Filming equipment, only in the `film` build: a stand-in room, commands from the take driver, and the hand itself, drawn
 * from the joints the SDK reports, because the emulator tracks a hand and shows none.
 */
class Rig(private val keeper: Keeper) {
    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private val commands =
        object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) {
                Log.i(TAG, "film: ${i?.action}")
                when (i?.action) {
                    RESET -> keeper.change { Sample.home(i.getStringExtra("day")?.let(LocalDate::parse) ?: LocalDate.now()) } // the day the film is set on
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
        if (STAND_IN_ROOM) room(context)?.let(world::addChild)
        val hand = DrawnHand(world) { keeper.home.evening }
        scope.launch {
            val hands = HandTrackingProvider()
            Log.i(TAG, "film: hand ${hands.supportState} ${hands.start()}")
            // When tracking ends the last joints stay in the flow, so a hand that has gone quiet is taken away.
            hands.dataFlow.collectLatest { d ->
                hand.follow(d.right?.handJoints?.associate { it.index.ordinal to it.position })
                delay(350)
                hand.follow(null)
            }
        }
    }

    /** A photo as a depth mesh, so the stand-in room has parallax. */
    private fun room(context: Context): Entity? =
        try {
            val b = ByteBuffer.wrap(context.assets.open("room/room_mesh.bin").use { it.readBytes() }).order(ByteOrder.LITTLE_ENDIAN)
            val nx = b.int
            val ny = b.int
            val pos = ArrayList<Vector3>(nx * ny)
            val uv = ArrayList<Vector2>(nx * ny)
            repeat(nx * ny) {
                pos += Vector3(b.float, Placing.EYE + b.float, -b.float)
                uv += Vector2(b.float, 1f - b.float)
            }
            val idx = ArrayList<Int>((nx - 1) * (ny - 1) * 6)
            for (j in 0 until ny - 1) for (i in 0 until nx - 1) {
                val a = j * nx + i
                val c = a + nx
                idx += listOf(a, c, a + 1, a + 1, c, c + 1)
            }
            val box =
                BoundingBox(
                    Vector3(pos.minOf { it.x }, pos.minOf { it.y }, pos.minOf { it.z }),
                    Vector3(pos.maxOf { it.x }, pos.maxOf { it.y }, pos.maxOf { it.z }),
                )
            val model = MeshModel(pos, idx, List(pos.size) { Vector3(0f, 0f, 1f) }, List(pos.size) { Vector4(1f, 0f, 0f, 1f) }, uv)
            val paint =
                UnlitMaterial.create(BlendingMode.OPAQUE).apply {
                    setCullingMode(MaterialCullingMode.NONE)
                    setDepthWrite(false) // a real room never hides the notes, so neither does this one
                    setBaseColorTexture(TextureResource.load("room/room_tex.jpg", LoadType.FROM_ASSETS))
                }
            ModelEntity(MeshResource.createWithMeshModel(model, box, "room"), paint)
        } catch (e: Exception) {
            Log.e(TAG, "film: room", e)
            null
        }

    private companion object {
        const val RESET = "live.automateai.stillhere.film.RESET"
        const val HANG = "live.automateai.stillhere.film.HANG"
        const val STAND_IN_ROOM = false
    }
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
