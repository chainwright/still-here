package live.automateai.stillhere

import android.app.Application
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.Stage
import com.pico.spatial.ui.foundation.dsl.launch
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.pico.spatial.ui.platform.containers.StageStyle
import com.pico.spatial.ui.platform.stub.SpatialLaunchActivity
import kotlinx.coroutines.delay

const val TAG = "StillHere"
const val ROOM = "room"

class LaunchActivity : SpatialLaunchActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // For one thing only: so that the driver can see a person wave back. Everything works without it, so it is asked once.
        val asked = getSharedPreferences("asked", MODE_PRIVATE)
        if (checkSelfPermission(HANDS) == PackageManager.PERMISSION_GRANTED || asked.getBoolean(HANDS, false)) return
        asked.edit().putBoolean(HANDS, true).apply()
        requestPermissions(arrayOf(HANDS), 1)
    }
}

class StillHereApp : Application() {
    lateinit var keeper: Keeper
        private set

    override fun onCreate() {
        super.onCreate()
        keeper = Keeper(this)
        launch { stillHere(keeper) }
    }
}

private fun SpatialAppScope.stillHere(keeper: Keeper) {
    DefaultWindowContainer { PicoTheme { Doorway(keeper, Modifier.windowConstraints(width = 480.dp, height = 240.dp)) } }
    Stage(id = ROOM) { PicoTheme { Room(keeper) } }
}

/** The system wants a window to start an app. It opens the room and gets out of the way. */
@Composable
private fun Doorway(keeper: Keeper, modifier: Modifier) {
    val nav = LocalSpatialNavigator.current
    val owner = LocalLifecycleOwner.current
    androidx.compose.foundation.layout.Box(modifier)
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (!keeper.roomOpen) Log.i(TAG, "room: ${nav.openStage(ROOM, StageStyle.Mixed)}")
            delay(600)
            nav.minimizeWindowContainer()
        }
    }
}
