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
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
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
import kotlinx.coroutines.launch
import live.automateai.stillhere.core.Hearing
import live.automateai.stillhere.core.Placing
import live.automateai.stillhere.core.Rules
import live.automateai.stillhere.core.Sample
import live.automateai.stillhere.core.Spot

/**
 * Filming equipment, only in the `film` build: a stand-in room, commands from the take driver, and two lights where the
 * thumb and index finger are, because the emulator draws no hand.
 */
class Rig(private val keeper: Keeper) {
    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private val tips = HashMap<Int, Entity>()
    private val commands =
        object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) {
                Log.i(TAG, "film: ${i?.action}")
                when (i?.action) {
                    RESET -> keeper.change { Sample.home(LocalDate.now()) }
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
        for (joint in listOf(THUMB_TIP, INDEX_TIP)) {
            val glow = UnlitMaterial.create(BlendingMode.OPAQUE).apply { setBaseColor(Color4(1f, 0.8f, 0.5f, 1f)) }
            val e = ModelEntity(MeshResource.createSphere(0.006f), glow)
            e.enable(false)
            world.addChild(e)
            tips[joint] = e
        }
        scope.launch {
            val hands = HandTrackingProvider()
            Log.i(TAG, "film: hand ${hands.supportState} ${hands.start()}")
            hands.dataFlow.collect { d ->
                val joints = d.right?.handJoints
                for ((index, e) in tips) {
                    val p = joints?.firstOrNull { it.index.ordinal == index }?.position
                    e.enable(p != null)
                    if (p != null) e.components[TransformComponent::class.java]?.setPosition(p)
                }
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
        const val THUMB_TIP = 5
        const val INDEX_TIP = 10
    }
}
