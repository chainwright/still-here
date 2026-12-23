package live.automateai.stillhere

import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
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
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import live.automateai.stillhere.core.Clock
import live.automateai.stillhere.core.Eraser
import live.automateai.stillhere.core.Home
import live.automateai.stillhere.core.Mark
import live.automateai.stillhere.core.Note
import live.automateai.stillhere.core.Rules
import live.automateai.stillhere.core.Sample
import live.automateai.stillhere.core.Voice

val Hand = FontFamily(Font(R.font.caveat_bold))
val Print = Color(0xFF2B2219)
val Faint = Color(0xFF574A39)
val Pen = Color(0xFF1E2838)
private val Graphite = Color(0xFF55504B)

/** Clear margin around the card inside the paper pictures, for the uneven cut of the edge. */
private const val EDGE_DP = 8

/** The same sheet under a warm lamp. A tint could only darken the paper; this lifts it. */
private fun lamp(lit: Float) =
    ColorFilter.colorMatrix(ColorMatrix().apply { setToScale(1f + 0.17f * lit, 1f + 0.05f * lit, 1f - 0.16f * lit, 1f) })

/** The thread a sheet hangs on, and the axis it turns on. A panel of its own: the clear air around it must not cover the next note. */
@Composable
fun Thread() = Box(Modifier.size(8.dp, 96.dp), contentAlignment = Alignment.Center) { Box(Modifier.size(1.5.dp, 96.dp).background(Color(0xFF7A6A55))) }

/** A sheet of paper. Its panel is no larger than the paper: a panel hides what is behind it even where it is clear. */
@Composable
fun Sheet(lit: Float, dark: Float, modifier: Modifier = Modifier, paper: Int = R.drawable.paper_new, content: @Composable ColumnScope.() -> Unit) {
    val sheet = ImageBitmap.imageResource(paper)
    Box {
        Box(
            Modifier.size((360 + 2 * EDGE_DP).dp, (256 + 2 * EDGE_DP).dp)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawImage(sheet, dstSize = IntSize(size.width.toInt(), size.height.toInt()), colorFilter = lamp(lit), filterQuality = FilterQuality.High)
                    // the lamp is behind the sheet: warm in the middle, paper at the edges
                    if (lit > 0f)
                        drawRect(
                            Brush.radialGradient(listOf(Color(0x66FFB03A), Color(0x2EFFB03A), Color(0x00FFB03A)), size.center, size.width * 0.52f),
                            alpha = lit,
                            blendMode = BlendMode.SrcAtop,
                        )
                    drawContent()
                    pin(Offset(size.width / 2, (EDGE_DP + 13).dp.toPx()))
                    // the dark falls on the paper only, not on the air around its edge
                    if (dark > 0f) drawRect(Color(0xFF0B1020).copy(alpha = dark), blendMode = BlendMode.SrcAtop)
                }
        ) {
            Column(
                Modifier.align(Alignment.Center)
                    .size(360.dp, 256.dp)
                    .then(modifier)
                    .padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.Center,
                content = content,
            )
        }
    }
}

/** A brass pin: its shadow on the paper, the head, the light on it. */
private fun DrawScope.pin(at: Offset) {
    val r = 5.dp.toPx()
    val fall = at + Offset(r * 0.7f, r * 1.0f)
    drawCircle(Brush.radialGradient(listOf(Color(0x80140E08), Color(0x00140E08)), fall, r * 1.9f), r * 1.9f, fall)
    drawCircle(Color(0xFF96743E), r, at)
    drawCircle(Color(0xFFECD096), r * 0.4f, at + Offset(-r * 0.2f, -r * 0.33f))
}

private val SHEETS = listOf(R.drawable.paper_0, R.drawable.paper_1, R.drawable.paper_2)

/** The window note is warmer, the sun is on it. A note written by the person is on a new sheet. */
private fun sheetOf(note: Note) =
    when {
        note.own -> R.drawable.paper_new
        note.id == Sample.WINDOW -> SHEETS[0]
        note.id == Sample.BED -> SHEETS[1]
        else -> SHEETS[2]
    }

/** Whether this note's lamp is on this evening. */
fun Keeper.shines(note: Note) =
    note.alive && when (note.id) { Sample.BED -> lights >= 1; Sample.SHELF -> lights >= 2; else -> true }

/** The truck's amber lamp on the curtain, while it passes. */
@Composable
fun Beacon(passing: Boolean, evening: Boolean) {
    val day by animateFloatAsState(if (evening) 0f else 1f, tween(900), label = "day")
    if (!passing) return
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(Truck.PASS_MS, easing = androidx.compose.animation.core.LinearEasing)) }
    val brush = remember { Brush.radialGradient(listOf(Color(0xCCFF9A2E), Color(0x40FF8A1E), Color(0x00FF8A1E))) }
    Box(
        Modifier.size(400.dp, 500.dp)
            .graphicsLayer {
                val near = (1f - kotlin.math.abs(t.value - Truck.NEAREST) / 0.24f).coerceAtLeast(0f)
                val blink = kotlin.math.max(0f, kotlin.math.sin(2 * Math.PI * t.value * Truck.PASS_MS / 1100).toFloat())
                alpha = near * blink * 0.85f * day
            }
            .background(brush)
    )
}

/** The soft shadow a sheet drops behind itself. */
@Composable
fun Shade(evening: Boolean) {
    val a by animateFloatAsState(if (evening) 0.45f else 0.9f, tween(2_600), label = "shade")
    val soft = ImageBitmap.imageResource(R.drawable.paper_shade)
    Canvas(Modifier.size(460.dp, 356.dp)) { drawImage(soft, dstSize = IntSize(size.width.toInt(), size.height.toInt()), alpha = a) }
}

/** What a finger or a mouse has done to the writing on this back since the app was opened. */
class Rubbing {
    var eraser = Eraser()
        private set
    var path by mutableStateOf(Path())
    var strokes by mutableIntStateOf(0) // Path is mutable; this makes the drawing notice
    var held by mutableFloatStateOf(0f)
    var line = Rect.Zero

    /** Width of the written word; the rest of the line is empty paper. */
    var word by mutableIntStateOf(0)

    /** A date that has just been rubbed out: its last traces fade instead of vanishing. */
    var gone by mutableStateOf<String?>(null)

    /** A new date goes on clean paper. */
    fun clean() {
        eraser = Eraser()
        path = Path()
        strokes = 0
        held = 0f
    }
}

@Composable
fun NotePanel(keeper: Keeper, body: Body, now: ZonedDateTime) {
    val note = keeper.home[body.id] ?: return
    val evening = keeper.home.evening
    // a lamp warms up, also under a note that has just been hung
    var drawn by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { drawn = true }
    val on = evening && drawn && keeper.shines(note)
    val lit by animateFloatAsState(if (on) 1f else 0f, tween(1_300), label = "lit")
    // while the new note shows its back, the others step away
    val away = keeper.fresh != null && keeper.fresh != note.id
    val dark by animateFloatAsState(if (evening && drawn && !on) (if (note.turned) 0.2f else 0.42f) else if (away) 0.3f else 0f, tween(if (on || away) 900 else 2_600), label = "dark")
    val rubbing = remember(note.id) { Rubbing() }
    val spoken = Modifier.clearAndSetSemantics { voice(keeper, note, Voice.note(note, evening, on, now)) }
    Sheet(lit, dark, spoken.pointerInput(note.id) { hands(keeper, note.id, rubbing) }, sheetOf(note)) {
        if (body.backShows) Back(keeper, note, rubbing) else Front(note, lit, now)
    }
}

/** The same note without eyes or a steady hand: what it says, and everything a hand can do to it, by name. */
private fun SemanticsPropertyReceiver.voice(keeper: Keeper, note: Note, words: String) {
    fun act(name: String, f: (Home) -> Home) = CustomAccessibilityAction(name) { keeper.change(f); true }
    contentDescription = words
    onClick(if (note.turned) "turn it back" else "turn it over") { keeper.change { Rules.turn(it, note.id) }; true }
    if (!note.turned) return
    val hold = { h: Home -> Rules.hold(h, note.id, Rules.INK_HOLD_MS, LocalDate.now()) }
    customActions = buildList {
        if (note.mark == Mark.PENCIL) {
            add(act("Rub the date out") { Rules.rub(it, note.id, 1f) })
            add(act("Make it ink, for good", hold))
        }
        if (note.own && note.mark == Mark.BLANK) add(act("Write today in pencil", hold))
        if (note.own) add(act("Take it down") { Rules.takeDown(it, note.id) })
    }
}

/** "8:00 pm" goes to the next line whole. */
fun oneTime(said: String) = said.replace(Regex(" (?=[ap]m$)"), "\u00A0")

/** What a person wrote is in a hand. What the app works out, the next time, is in print. */
@Composable
private fun Front(note: Note, lit: Float, now: ZonedDateTime) {
    val size = if (note.title.length > 32) 42 else 50
    Text(note.title, fontSize = size.sp, lineHeight = (size * 0.98f).sp, color = Pen, fontFamily = Hand)
    if (note.own || lit > 0.5f) {
        val t = Clock.say(note.rhythm, now)
        Text(oneTime(t.day), fontSize = 32.sp, lineHeight = 38.sp, color = Print, modifier = Modifier.padding(top = 12.dp))
        // "in 5 days" is a calendar; a note only says when it is close
        if (t.left == "now" || "minute" in t.left) Text(t.left, fontSize = 26.sp, lineHeight = 32.sp, color = Faint)
    } else {
        Text(note.saying, fontSize = 33.sp, lineHeight = 34.sp, color = Faint, fontFamily = Hand, modifier = Modifier.padding(top = 10.dp))
    }
}

@Composable
private fun ColumnScope.Back(keeper: Keeper, note: Note, rubbing: Rubbing) {
    if (note.own) Text(note.prompt, fontSize = 38.sp, lineHeight = 38.sp, color = Pen, fontFamily = Hand)
    else Text(note.prompt, fontSize = 30.sp, lineHeight = 31.sp, color = Pen, fontFamily = Hand)
    val date = note.markDate
    Box(Modifier.fillMaxWidth().height(68.dp).onGloballyPositioned { rubbing.line = it.boundsInParent() }) {
        if (date != null) {
            val written = Clock.date(date)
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
        // held long enough, today comes up on the empty line
        if (date == null && note.own && rubbing.held > 0f)
            Box(Modifier.matchParentSize().graphicsLayer { alpha = rubbing.held }) { Handwriting(Clock.date(LocalDate.now()), true, rubbing, coming = true) }
        if (date == null) Box(Modifier.align(Alignment.BottomStart).padding(bottom = 10.dp).fillMaxWidth().height(2.dp).background(Faint.copy(alpha = 0.6f)))
    }
    when (note.mark) {
        Mark.INK -> {
            if (note.after.isNotEmpty()) Text(note.after, fontSize = 40.sp, lineHeight = 44.sp, fontFamily = Hand, color = Pen)
            // nothing under the date until it has been read
            var asked by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { delay(7_000); asked = true }
            // By day the truck is heard and then named. At night nothing passes, so the note says it by itself.
            var settled by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { delay(3_000); settled = keeper.home.evening }
            val truck = note.id == Sample.WINDOW && (keeper.truckCame || settled)
            if (note.rubbedInVain || asked || settled && truck)
                Small(if (truck && (settled || note.rubbedInVain)) "The truck still comes." else if (note.rubbedInVain) "Ink stays." else "Try to rub it out.")
            if (note.own) TakeDown(keeper, note)
        }
        Mark.PENCIL -> Small("Only pencil. Rub it out, or hold to make it ink.")
        Mark.BLANK -> {
            // Under Mom's line and under the person's own there is nothing to explain.
            if (note.id == Sample.BED) Small("Nothing to write here yet.")
            if (note.own && keeper.fresh != note.id) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Small("Hold to date it.")
                    TakeDown(keeper, note)
                }
            }
        }
    }
}

@Composable
private fun TakeDown(keeper: Keeper, note: Note) =
    Text(
        "take it down",
        fontSize = 22.sp,
        color = Print,
        modifier = Modifier.clickable { keeper.change { Rules.takeDown(it, note.id) } }.padding(vertical = 6.dp),
    )

@Composable private fun Small(text: String) = Text(text, fontSize = 24.sp, lineHeight = 28.sp, color = Faint, modifier = Modifier.padding(top = 2.dp))

@Composable
private fun BoxScope.Handwriting(date: String, pencil: Boolean, rubbing: Rubbing, coming: Boolean = false) {
    val finger = with(LocalDensity.current) { RUB_RADIUS_DP.dp.toPx() * 2 }
    // Ink smears under the finger and stays: a bruise on the paper, and the word as sharp as before.
    if (!pencil) Canvas(Modifier.matchParentSize()) { 
        // soft at the sides, and only ever on the paper
        for (w in listOf(1.5f, 1.1f, 0.7f)) rubbed(rubbing, finger * w, Color(0x11263252), BlendMode.SrcAtop)
    }
    // Pencil says "maybe". While the press lasts the doubt fades and the date darkens.
    val sure = if (coming) 0f else rubbing.held
    val written = buildAnnotatedString {
        append(date)
        if (pencil) withStyle(SpanStyle(fontSize = 42.sp, color = Graphite.copy(alpha = Graphite.alpha * (1f - sure)))) { append(", maybe") }
    }
    Text(
        written,
        fontSize = 58.sp,
        lineHeight = 66.sp,
        fontFamily = Hand,
        color = if (pencil) lerp(Graphite, Pen, sure) else Pen,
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
            val holds = note.turned && (note.mark == Mark.PENCIL || note.own && note.mark == Mark.BLANK)
            if (holds && !inked && moved < SLOP_PX) {
                val ms = (System.nanoTime() - since) / 1_000_000
                rubbing.held = ((ms - 400) / (Rules.INK_HOLD_MS - 400f)).coerceIn(0f, 1f)
                if (ms >= Rules.INK_HOLD_MS) {
                    keeper.change { Rules.hold(it, id, ms, LocalDate.now()) }
                    if (note.mark == Mark.BLANK) rubbing.clean()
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
    if (a > 0f) Box(Modifier.fillMaxSize().background(Color(0xFF0B1020).copy(alpha = a)))
}

@Composable
fun Glow(on: Boolean) {
    val a by animateFloatAsState(if (on) 1f else 0f, tween(1_500), label = "glow")
    if (a == 0f) return
    val brush = remember { Brush.radialGradient(listOf(Color(0xB3FFB347), Color(0x59FF9F40), Color(0x00FF9F40))) }
    Box(Modifier.size(500.dp, 400.dp).graphicsLayer { alpha = a }.background(brush))
}
