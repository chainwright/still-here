package live.automateai.stillhere

import android.content.Context
import com.pico.spatial.core.ecs.Entity

/** Filming equipment. This build has none: no stand-in room, no commands from outside, no drawn hand. */
class Rig(@Suppress("UNUSED_PARAMETER") keeper: Keeper) {
    fun start(@Suppress("UNUSED_PARAMETER") context: Context) = Unit

    fun stop(@Suppress("UNUSED_PARAMETER") context: Context) = Unit

    fun furnish(@Suppress("UNUSED_PARAMETER") context: Context, @Suppress("UNUSED_PARAMETER") world: Entity) = Unit
}
