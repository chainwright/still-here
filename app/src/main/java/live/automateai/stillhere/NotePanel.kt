package live.automateai.stillhere

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text
import java.time.ZonedDateTime
import kotlinx.coroutines.withTimeoutOrNull
import live.automateai.stillhere.core.Clock
import live.automateai.stillhere.core.Eraser
import live.automateai.stillhere.core.Mark
import live.automateai.stillhere.core.Note
import live.automateai.stillhere.core.Rules

val Hand = FontFamily(Font(R.font.caveat_bold))
val Print = Color(0xFF2B2219)
val Faint = Color(0xFF6B5D4A)
val Pen = Color(0xFF1E2838)
private val Graphite = Color(0xFF55504B)
private val PaperDay = Color(0xFFEFDDB8)
private val PaperLit = Color(0xFFFFD891)
private val PaperNew = Color(0xFFF7EEDB)

/** A sheet on a thread. The thread is the axis the note turns on. */
@Composable
fun Sheet(lit: Float, dark: Float, modifier: Modifier = Modifier, fresh: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.size(380.dp, 360.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val x = size.width / 2
            drawLine(Color(0xFF7A6A55), Offset(x, 0f), Offset(x, 106.dp.toPx()), strokeWidth = 4f)
        }
        Column(
            Modifier.align(Alignment.BottomCenter)
                .size(360.dp, 256.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(lerp(if (fresh) PaperNew else PaperDay, PaperLit, lit))
                .drawWithContent {
                    drawContent()
                    drawCircle(Color(0xFF7A6A55), radius = 5.dp.toPx(), center = Offset(size.width / 2, 11.dp.toPx()))
                    if (dark > 0f) drawRoundRect(Color(0xFF0B1020).copy(alpha = dark), cornerRadius = CornerRadius(6.dp.toPx()))
                }
                .then(modifier)
                .padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.Center,
            content = content,
        )
    }
}

/** What a finger or a mouse has done to the writing on this back since the app was opened. */
class Rubbing {
    val eraser = Eraser()
    var path by mutableStateOf(Path())
    var strokes by mutableIntStateOf(0) // Path is mutable; this makes the drawing notice
    var held by mutableFloatStateOf(0f)
    var line = Rect.Zero

    /** Width of the written word; the rest of the line is empty paper. */
    var word by mutableIntStateOf(0)

    /** A date that has just been rubbed out: its last traces fade instead of vanishing. */
    var gone by mutableStateOf<String?>(null)
}

@Composable
fun NotePanel(keeper: Keeper, body: Body, now: ZonedDateTime) {
    val note = keeper.home[body.id] ?: return
    val evening = keeper.home.evening
    val lit by animateFloatAsState(if (evening && note.alive) 1f else 0f, tween(1_600, delayMillis = 900), label = "lit")
    val dark by animateFloatAsState(if (evening && !note.alive) 0.42f else 0f, tween(2_600, delayMillis = 300), label = "dark")
    val rubbing = remember(note.id) { Rubbing() }
    Sheet(lit, dark, Modifier.pointerInput(note.id) { hands(keeper, note.id, rubbing) }) {
        if (body.backShows) Back(keeper, note, rubbing) else Front(note, lit, now)
    }
}

@Composable
private fun Front(note: Note, lit: Float, now: ZonedDateTime) {
    val size = if (note.title.length > 32) 34 else 40
    Text(note.title, fontSize = size.sp, lineHeight = (size * 1.08f).sp, color = Print, fontFamily = if (note.own) Hand else null)
    if (note.own || lit > 0.5f) {
        val t = Clock.say(note.rhythm, now)
        Text(t.day, fontSize = 32.sp, lineHeight = 38.sp, color = Print, modifier = Modifier.padding(top = 12.dp))
        if (t.left.isNotEmpty()) Text(t.left, fontSize = 26.sp, lineHeight = 32.sp, color = Faint)
    } else {
        Text(note.saying, fontSize = 27.sp, lineHeight = 33.sp, color = Faint, modifier = Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun ColumnScope.Back(keeper: Keeper, note: Note, rubbing: Rubbing) {
    Text(note.prompt, fontSize = 26.sp, lineHeight = 31.sp, color = Print)
    val date = note.markDate
    Box(Modifier.fillMaxWidth().height(68.dp).onGloballyPositioned { rubbing.line = it.boundsInParent() }) {
        if (date != null) {
            val written = Clock.date(date) + if (note.mark == Mark.PENCIL) "?" else ""
            Handwriting(written, note.mark == Mark.PENCIL, rubbing)
            LaunchedEffect(written) { if (note.mark == Mark.PENCIL) rubbing.gone = written }
        } else rubbing.gone?.let { last ->
            val trace = remember { Animatable(1f) }
            LaunchedEffect(Unit) {
                trace.animateTo(0f, tween(500))
                rubbing.gone = null
            }
            Box(Modifier.matchParentSize().graphicsLayer { alpha = trace.value }) { Handwriting(last, true, rubbing) }
        }
        if (date == null) Box(Modifier.align(Alignment.BottomStart).padding(bottom = 10.dp).fillMaxWidth().height(2.dp).background(Faint.copy(alpha = 0.6f)))
    }
    when (note.mark) {
        Mark.INK -> {
            if (note.after.isNotEmpty()) Text(note.after, fontSize = 40.sp, lineHeight = 44.sp, fontFamily = Hand, color = Pen)
            Small(if (note.rubbedInVain) "Ink stays." else "Try to rub it out.")
        }
        Mark.PENCIL -> Small("Only pencil. Rub it out, or hold to make it ink.")
        Mark.BLANK -> {
            Small("Nothing to write here yet.")
            if (note.own)
                Text(
                    "take it down",
                    fontSize = 22.sp,
                    color = Print,
                    modifier = Modifier.clickable { keeper.change { Rules.takeDown(it, note.id) } }.padding(vertical = 6.dp),
                )
        }
    }
}

@Composable private fun Small(text: String) = Text(text, fontSize = 24.sp, lineHeight = 28.sp, color = Faint, modifier = Modifier.padding(top = 2.dp))

@Composable
private fun BoxScope.Handwriting(written: String, pencil: Boolean, rubbing: Rubbing) {
    val finger = with(LocalDensity.current) { RUB_RADIUS_DP.dp.toPx() * 2 }
    // On ink the eraser only polishes the paper: pale tracks under a word that does not change.
    if (!pencil) Canvas(Modifier.matchParentSize()) { rubbed(rubbing, finger, Color(0x8CFFF9EC), BlendMode.SrcOver) }
    Text(
        written,
        fontSize = 58.sp,
        lineHeight = 66.sp,
        fontFamily = Hand,
        color = if (pencil) lerp(Graphite, Pen, rubbing.held) else Pen,
        modifier =
            Modifier.onSizeChanged { rubbing.word = it.width }
                // the graphite goes exactly where the finger went
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    if (pencil) rubbed(rubbing, finger, Color.Black, BlendMode.DstOut)
                },
    )
}

private const val RUB_RADIUS_DP = 15f

private fun DrawScope.rubbed(r: Rubbing, width: Float, color: Color, mode: BlendMode) {
    if (r.strokes == 0) return
    translate(-r.line.left, -r.line.top) {
        drawPath(r.path, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round), blendMode = mode)
    }
}

private const val SLOP_PX = 24f

/** One hand for mouse, pinch and touch: a tap turns the note, moving rubs, a still press on pencil makes it ink. */
private suspend fun PointerInputScope.hands(keeper: Keeper, id: String, rubbing: Rubbing) {
    val radius = RUB_RADIUS_DP.dp.toPx()
    // the word sits inside the padding of the sheet
    val inset = Offset(22.dp.toPx(), 22.dp.toPx())
    awaitEachGesture {
        val down = awaitFirstDown()
        val since = System.nanoTime()
        var last = down.position
        var moved = 0f
        var inked = false
        while (true) {
            val event = withTimeoutOrNull(50L) { awaitPointerEvent() }
            val c = event?.changes?.firstOrNull { it.id == down.id }
            if (event != null && (c == null || !c.pressed)) break
            val note = keeper.home[id] ?: break
            val writing = note.turned && note.markDate != null
            if (c != null) {
                val from = last
                last = c.position
                moved += (last - from).getDistance()
                if (writing && moved > SLOP_PX) {
                    rubbing.held = 0f
                    val a = from - inset
                    val b = last - inset
                    if (rubbing.strokes == 0 || (from - down.position).getDistance() < SLOP_PX) rubbing.path.moveTo(a.x, a.y)
                    rubbing.path.lineTo(b.x, b.y)
                    rubbing.strokes++
                    val box = rubbing.line
                    val word = rubbing.word
                    if (word > 0 && box.height > 0f) {
                        rubbing.eraser.stroke((a.x - box.left) / word, (a.y - box.top) / box.height, (b.x - box.left) / word, (b.y - box.top) / box.height, radius / word)
                    }
                    c.consume()
                    keeper.change { Rules.rub(it, id, rubbing.eraser.share) }
                }
            }
            if (writing && note.mark == Mark.PENCIL && moved < SLOP_PX) {
                val ms = (System.nanoTime() - since) / 1_000_000
                rubbing.held = ((ms - 400) / (Rules.INK_HOLD_MS - 400f)).coerceIn(0f, 1f)
                if (ms >= Rules.INK_HOLD_MS) {
                    keeper.change { Rules.hold(it, id, ms) }
                    inked = true
                }
            }
        }
        if (!inked) rubbing.held = 0f
        if (moved < SLOP_PX && !inked) keeper.change { Rules.turn(it, id) }
    }
}

@Composable
fun Dusk(evening: Boolean) {
    val a by animateFloatAsState(if (evening) 0.62f else 0f, tween(2_600, delayMillis = 200), label = "dusk")
    if (a > 0f) Box(Modifier.size(800.dp, 500.dp).background(Color(0xFF0B1020).copy(alpha = a)))
}

@Composable
fun Glow(alive: Boolean) {
    val a by animateFloatAsState(if (alive) 1f else 0f, tween(1_800, delayMillis = 1_000), label = "glow")
    if (a == 0f) return
    val brush = remember { androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color(0xB3FFB347), Color(0x59FF9F40), Color(0x00FF9F40))) }
    Box(Modifier.size(500.dp, 400.dp).graphicsLayer { alpha = a }.background(brush))
}
