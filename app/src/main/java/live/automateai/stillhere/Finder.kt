package live.automateai.stillhere

import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import android.util.Log
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.sense.base.SemanticLabelType
import com.pico.spatial.sense.plane.PlaneAnchor
import com.pico.spatial.sense.plane.PlaneTrackingManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import live.automateai.stillhere.core.Finding
import live.automateai.stillhere.core.Layout
import live.automateai.stillhere.core.Plane
import live.automateai.stillhere.core.Spot

const val ROOM_SHAPE = "com.picovr.permission.SPATIAL_DATA"

/** Asks the headset what it has recognised in the room, once, when a home is first hung. Only the places of the curtain, the window and the bed are looked at. */
class Finder(private val context: Context) {
    /** Null without the permission, and when the headset has named nothing within [patience] milliseconds. */
    suspend fun look(world: Entity, patience: Long): Layout? {
        if (context.checkSelfPermission(ROOM_SHAPE) != PackageManager.PERMISSION_GRANTED) return null
        val since = SystemClock.uptimeMillis()
        try {
            PlaneTrackingManager.start() // only once there is a room: started earlier it never answers
            while (true) {
                delay(700)
                val all = withTimeoutOrNull(1_500) { PlaneTrackingManager.loadAllAnchors() }
                val waited = SystemClock.uptimeMillis() - since
                if (!all.isNullOrEmpty()) {
                    val planes = all.mapNotNull { it.seenFrom(world) }
                    return Finding.layout(planes).also { Log.i(TAG, "finder: after $waited ms, ${all.size} planes, ${planes.groupingBy { p -> p.what }.eachCount()} -> $it") }
                }
                if (waited > patience) return null.also { Log.i(TAG, "finder: nothing after $waited ms") }
            }
        } catch (e: IllegalStateException) {
            Log.w(TAG, "finder", e)
            return null
        } finally {
            runCatching { PlaneTrackingManager.stop() }
        }
    }

    private fun PlaneAnchor.seenFrom(world: Entity): Plane? {
        val what = when (semantics) {
            SemanticLabelType.CURTAIN -> Plane.What.CURTAIN
            SemanticLabelType.WINDOW -> Plane.What.WINDOW
            SemanticLabelType.BED -> Plane.What.BED
            else -> return null
        }
        val p = transform.position
        val q = transform.quaternion
        val home = world.components[TransformComponent::class.java]
        val corners = vertices.map { v ->
            val r = turn(q.x, q.y, q.z, q.w, v.x, v.y, v.z)
            var s = Spot(r[0] + p.x, r[1] + p.y, r[2] + p.z)
            // The home may have been moved back onto its pin: its own places are counted from there.
            if (home != null) {
                val o = home.position
                val h = home.quaternion
                val b = turn(-h.x, -h.y, -h.z, h.w, s.x - o.x, s.y - o.y, s.z - o.z)
                s = Spot(b[0], b[1], b[2])
            }
            s
        }
        return if (corners.size < 3) null else Plane(what, corners)
    }
}
