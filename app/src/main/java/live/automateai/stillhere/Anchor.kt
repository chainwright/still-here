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

    /** Moves [world] to where it was, and only then shows it. Without an anchor the notes stay around the person: worse, but nothing is lost. */
    suspend fun settle(world: Entity) {
        try {
            val id = kept.getString(ID, null)
            if (id != null) restore(UUID.fromString(id), world)
            world.show()
            if (id == null) pin()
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

    private suspend fun restore(id: UUID, world: Entity) {
        when (val r = withTimeoutOrNull(WAIT_MS) { WorldTrackingManager.loadAnchor(arrayOf(id)) }) {
            is WorldTrackingResult.Success<*> -> {
                val a = (r.data as? Array<*>)?.firstOrNull() as? WorldAnchor
                Log.i(TAG, "anchor: found ${a?.transform?.position} ${a?.transform?.rotation}")
                if (a != null)
                    world.components[TransformComponent::class.java]?.apply {
                        setPosition(a.transform.position)
                        setEulerAngles(a.transform.rotation)
                    }
            }
            is WorldTrackingResult.Error -> Log.w(TAG, "anchor: not found, ${r.errorCode} ${r.errorMessage}")
            else -> Log.w(TAG, "anchor: not found, no answer")
        }
    }

    private companion object {
        const val ID = "home"
        const val WAIT_MS = 4_000L
    }
}
