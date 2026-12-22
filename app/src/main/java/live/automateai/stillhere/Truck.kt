package live.automateai.stillhere

import android.content.Context
import android.net.Uri
import android.util.Log
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ObjectAudioComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.AudioResource
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** The Monday truck. It passes outside the window, left to right, once the window note has been turned. */
class Truck(private val context: Context) {
    val entity =
        Entity().apply {
            if (components[TransformComponent::class.java] == null) components.set(TransformComponent())
            components.set(ObjectAudioComponent().apply { volume = 1f })
        }

    suspend fun pass() {
        try {
            val sound = withContext(Dispatchers.IO) { load() }
            val playing = entity.playAudio(sound)
            val start = System.nanoTime()
            do {
                val k = ((System.nanoTime() - start) / 1e9f / PASS_S).coerceAtMost(1f)
                entity.components[TransformComponent::class.java]?.setPosition(at(-70f + 75f * k, -6f, 9f))
                delay(100)
            } while (k < 1f)
            playing?.stop()
        } catch (e: CancellationException) {
            entity.stopAllAudio()
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "truck", e) // a silent street is not a reason to stop the evening
        }
    }

    /** The engine refuses asset paths ("Illegal file type") but plays a file, so the sound is copied out once. */
    private fun load(): AudioResource {
        val f = File(context.filesDir, "truck.mp3")
        if (!f.exists()) {
            val part = File(context.filesDir, "truck.part")
            context.assets.open("sounds/truck.mp3").use { i -> part.outputStream().use { i.copyTo(it) } }
            part.renameTo(f)
        }
        return AudioResource.load("truck", Uri.fromFile(f), context)
    }

    companion object {
        const val PASS_MS = 50_000
        private const val PASS_S = PASS_MS / 1000f
    }
}
