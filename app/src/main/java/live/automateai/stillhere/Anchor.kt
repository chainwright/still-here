package live.automateai.stillhere

import android.content.Context
import android.util.Log
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.sense.world.WorldAnchor
import com.pico.spatial.sense.world.WorldTrackingManager
import com.pico.spatial.sense.world.WorldTrackingResult
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import live.automateai.stillhere.core.Cloth
import live.automateai.stillhere.core.Spot

/** Nothing is drawn at size zero. Switching the parent off instead leaves its panels off for good. */
fun Entity.hide() = components[TransformComponent::class.java]?.setScaleVector(Vector3(0f, 0f, 0f))

fun Entity.show() = components[TransformComponent::class.java]?.setScaleVector(Vector3(1f, 1f, 1f))

/**
 * Keeps the notes in the room and not around the head. The system puts the origin of a stage wherever the person stands
 * when the app opens. So the first time, that origin is pinned to the real room, and every later time the whole home is
 * moved back onto the pin.
 */
class Anchor(context: Context) {
    private val kept = context.getSharedPreferences("anchor", Context.MODE_PRIVATE)

    /** The cloth that was found when the home was pinned. */
    var cloth: Cloth?
        get() = kept.getString(CLOTH, null)?.split(" ")?.map { it.toFloat() }?.let { (x, y, z, yaw, wide) -> Cloth(Spot(x, y, z), yaw, wide) }
        private set(c) = kept.edit().putString(CLOTH, c?.run { "${at.x} ${at.y} ${at.z} $yaw $wide" }).apply()

    /**
     * Moves [world] to where it was, and only then shows it. Without an anchor the notes stay around the person: worse, but nothing is lost.
     * A home that is about to be pinned is first fitted to the room by [find].
     */
    suspend fun settle(world: Entity, find: suspend () -> Cloth?) {
        try {
            val id = kept.getString(ID, null)
            val lost = id != null && restore(UUID.fromString(id), world)
            if (id == null || lost) find()?.let { cloth = it }
            world.show()
            // A headset that was restarted may have forgotten the pin. The notes then hang around the person, and are pinned there.
            if (id == null || lost) pin()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "anchor", e)
            world.show()
        }
    }

    private suspend fun pin() {
        when (val r = withTimeoutOrNull(WAIT_MS) { WorldTrackingManager.createAnchor(Vector3(0f, 0f, 0f), EulerAngles(0f, 0f, 0f), "home") }) {
            is WorldTrackingResult.Success<*> -> {
                val a = r.data as? WorldAnchor ?: return
                kept.edit().putString(ID, a.anchorUUID.toString()).apply()
                Log.i(TAG, "anchor: pinned ${a.anchorUUID} at ${a.transform.position}")
            }
            is WorldTrackingResult.Error -> Log.w(TAG, "anchor: not pinned, ${r.errorCode} ${r.errorMessage}")
            else -> Log.w(TAG, "anchor: not pinned, no answer")
        }
    }

    /** True when the system answers that it no longer knows this pin. No answer is not the same: the old pin is kept. */
    private suspend fun restore(id: UUID, world: Entity): Boolean {
        when (val r = withTimeoutOrNull(WAIT_MS) { WorldTrackingManager.loadAnchor(arrayOf(id)) }) {
            is WorldTrackingResult.Success<*> -> {
                val a = (r.data as? Array<*>)?.firstOrNull() as? WorldAnchor
                Log.i(TAG, "anchor: found ${a?.transform?.position} ${a?.transform?.rotation}")
                if (a != null)
                    world.components[TransformComponent::class.java]?.apply {
                        setPosition(a.transform.position)
                        setEulerAngles(a.transform.rotation)
                    }
                return a == null
            }
            is WorldTrackingResult.Error -> {
                Log.w(TAG, "anchor: not found, ${r.errorCode} ${r.errorMessage}")
                return r.errorCode == NOT_FOUND
            }
            else -> Log.w(TAG, "anchor: not found, no answer")
        }
        return false
    }

    private companion object {
        const val ID = "home"
        const val CLOTH = "cloth"
        const val NOT_FOUND = -7
        const val WAIT_MS = 4_000L
    }
}
