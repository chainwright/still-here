package live.automateai.stillhere

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text
import java.time.DayOfWeek
import java.time.ZonedDateTime
import kotlinx.coroutines.delay
import live.automateai.stillhere.core.Clock
import live.automateai.stillhere.core.Hearing
import live.automateai.stillhere.core.Finding
import live.automateai.stillhere.core.Hint
import live.automateai.stillhere.core.Rhythm
import live.automateai.stillhere.core.Mark
import live.automateai.stillhere.core.Rules
import live.automateai.stillhere.core.Sample

/** The room itself can be clicked: that is where a note of your own goes. */
@Composable
fun Air(open: Boolean, side: String, onPlace: (Offset) -> Unit) {
    val middle = Offset(AIR_PX.width / 2f, AIR_PX.height / 2f)
    val spoken = if (!open) Modifier else Modifier.semantics {
        contentDescription = if (side == "ahead") "An empty place in the room" else "An empty place to the $side"
        onClick("hang a note of your own here") { onPlace(middle); true }
    }
    Box(Modifier.fillMaxSize().then(spoken).pointerInput(Unit) { detectTapGestures { onPlace(it) } })
}

/** A blank note, held up to the chosen place. One sentence; the day is heard in it, or circled by hand. */
@Composable
fun DraftPanel(keeper: Keeper, now: ZonedDateTime) {
    val spot = keeper.draft ?: return
    var text by remember { mutableStateOf("") }
    var circled by remember { mutableStateOf<Rhythm?>(null) }
    val rhythm = circled ?: Hearing.rhythm(text)
    // Focus asked for in code draws a cursor, but in the emulator the computer's keys go on moving the camera until the
    // line has really been clicked. So the line asks for the click and shows no cursor before it.
    var clicked by remember { mutableStateOf(false) }
    // A key pressed in the first moment after the click still goes to the camera, and sticks there. The words on the
    // line change when it is really listening.
    var writing by remember { mutableStateOf(false) }
    LaunchedEffect(clicked) {
        if (clicked) delay(1_000)
        writing = clicked
    }
    fun hang() {
        if (text.isBlank() || keeper.leaving) return
        val first = keeper.home.own.isEmpty()
        keeper.change { Rules.hang(it, text, rhythm, spot) }
        if (first) keeper.fresh = keeper.home.own.singleOrNull()?.id
        keeper.leaving = true
    }
    LaunchedEffect(keeper.leaving) {
        if (keeper.leaving) {
            delay(260)
            keeper.draft = null
            keeper.leaving = false
        }
    }
    Sheet(lit = 0f, dark = 0f) {
        BasicTextField(
            value = text,
            onValueChange = { new -> if ('\n' in new) hang() else text = new.take(Rules.MAX_TITLE) },
            textStyle = TextStyle(fontSize = 38.sp, lineHeight = 41.sp, fontFamily = Hand, color = Pen),
            cursorBrush = SolidColor(Faint),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, autoCorrectEnabled = false, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { hang() }),
            maxLines = 2,
            modifier = Modifier.fillMaxWidth().height(88.dp).semantics { contentDescription = "One thing that still happens here" }.onFocusChanged { clicked = it.isFocused },
            decorationBox = { field ->
                Box {
                    if (text.isEmpty()) Text(if (writing) "Sunday pancakes" else if (clicked) "" else "Write it here", fontSize = 38.sp, lineHeight = 41.sp, fontFamily = Hand, color = Faint.copy(alpha = if (writing) 0.45f else 0.9f))
                    field()
                }
            },
        )
        // The days that were heard in the sentence are circled. If one was heard wrong, a click puts it right.
        if (text.isNotBlank()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (day in DayOfWeek.values()) {
                val on = rhythm.known && (rhythm.days.isEmpty() || day in rhythm.days)
                Box(
                    Modifier.size(40.dp)
                        .clickable { circled = toggled(rhythm, day) }
                        .clearAndSetSemantics {
                            contentDescription = day.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)
                            selected = on
                            onClick(null) { circled = toggled(rhythm, day); true }
                        }
                        .then(if (on) Modifier.border(2.dp, Pen, CircleShape) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(day.name.take(1), fontSize = 23.sp, color = if (on) Pen else Faint)
                }
            }
        }
        val next = Clock.say(rhythm, now)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if (text.isBlank()) "" else oneTime(next.day), fontSize = 22.sp, color = Faint)
            val can = text.isNotBlank()
            Text(
                if (can) "Hang it" else "Never mind",
                fontSize = 25.sp,
                color = if (can) PaperInk else Print,
                modifier =
                    Modifier.clickable { if (can) hang() else keeper.draft = null }
                        .then(if (can) Modifier.background(Pen, CircleShape) else Modifier)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }
    }
}

private val PaperInk = Color(0xFFF7EEDB)

private fun toggled(r: Rhythm, day: DayOfWeek): Rhythm {
    val all = DayOfWeek.values().toSet()
    val now = if (!r.known) emptySet() else if (r.days.isEmpty()) all else r.days
    val next = if (day in now) now - day else now + day
    return when {
        next.isEmpty() -> Rhythm.UNSAID
        next == all -> Rhythm(emptySet(), r.time)
        else -> Rhythm(next, r.time)
    }
}

private const val ASK = "What still happens in your home?\nPick a place for it."

/** Words of light on the wall. One line at a time, and none when the room needs no words. */
@Composable
fun WallWords(keeper: Keeper) {
    val home = keeper.home
    var line by remember { mutableStateOf<String?>(null) }
    var shown by remember { mutableStateOf("") }
    val hint = Rules.hint(home)
    LaunchedEffect(hint, home.evening, keeper.draft == null, keeper.wall, keeper.lights, keeper.fresh, home[Sample.WINDOW]?.mark, keeper.passing, keeper.truckCame) {
        keeper.wall?.let {
            line = it
            return@LaunchedEffect
        }
        line = null
        if (keeper.wordsByWindow) {
            delay(700) // they fade where they are
            keeper.wordsByWindow = false
        }
        if (keeper.fresh != null || keeper.passing) return@LaunchedEffect
        if (keeper.draft != null) {
            delay(700)
            line = "One thing that still happens here."
            return@LaunchedEffect
        }
        delay(400)
        when (hint) {
            Hint.TURN_ONE -> line = "Turn a note over."
            Hint.TURN_OTHERS -> {
                delay(7_000)
                line = "The others turn too."
            }
            Hint.TURN_LAST -> {
                delay(6_000)
                line = "One more."
            }
            Hint.PENCIL_LEFT -> {
                delay(1_500)
                line = "One date is only pencil."
            }
            Hint.WHICH_ONE ->
                if (keeper.lights >= 2) {
                    delay(5_000)
                    line = "Which one?"
                    delay(7_000)
                    line = home[Sample.WINDOW]?.spot?.let(Finding::look) ?: "Look left,\nby the window."
                }
            Hint.WHAT_STILL_HAPPENS ->
                if (keeper.lights >= 2) {
                    // the back that has just been found in the dark is read, and settled, first
                    delay(if (home[Sample.WINDOW]?.mark == Mark.PENCIL) 25_000 else if (keeper.truckCame) 1_800 else return@LaunchedEffect)
                    if (keeper.fromWindow) {
                        // asked where the person is looking, and then where the empty places are
                        keeper.fromWindow = false
                        keeper.wordsByWindow = true
                        line = ASK
                        delay(6_500)
                        line = null
                        delay(800)
                        keeper.wordsByWindow = false
                        delay(100)
                    }
                    line = ASK
                }
            null -> {}
        }
    }
    line?.let { shown = it }
    val a by animateFloatAsState(if (line != null) 1f else 0f, tween(700), label = "words")
    if (a == 0f) return
    val dusk by animateFloatAsState(if (keeper.dark) 1f else 0f, tween(1_200), label = "dusk")
    Column(Modifier.size(720.dp, 210.dp).semantics { liveRegion = LiveRegionMode.Polite }.graphicsLayer { alpha = a }, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        // The wall can be any colour and in any light, so by day the words bring their own shade. In the dark they need none.
        Text(
            shown,
            Modifier.background(Color(0xFF241A12).copy(alpha = 0.66f * (1f - dusk)), RoundedCornerShape(30.dp)).padding(horizontal = 30.dp, vertical = 12.dp),
            fontSize = 40.sp,
            lineHeight = 50.sp,
            textAlign = TextAlign.Center,
            color = Color(0xFFFFE9C4),
            style = TextStyle(shadow = Shadow(Color(0xCC140E08), Offset(0f, 0f), 12f)),
        )
    }
}
