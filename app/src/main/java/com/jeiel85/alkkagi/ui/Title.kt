package com.jeiel85.alkkagi.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeiel85.alkkagi.R
import com.jeiel85.alkkagi.core.Record
import com.jeiel85.alkkagi.shop.Ads
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// The picture (res/drawable-nodpi/title.webp, 1024 by 1536, see tools/art.py): the row where the room ends and the board begins, and the row its grid lines run to.
private const val WIDTH = 1024f
private const val TALL = 1536
private const val EDGE = 656
private const val VANISH = 640
/** How high a stone is, seen from low, for how wide it is. */
private const val FLAT = .572f

/**
 * How things lie on a board that is seen along its length, on a screen of a given size (in dots): `top` is where the screen's own marks end, `floor` where the ads begin.
 * A stone is the smaller the farther up the board it lies, and slides along the lines of the grid. (Stones shrink a little less than the lines draw together, so that those at the far edge can still be seen.)
 */
internal class Outlook(val w: Float, val h: Float, val top: Float, val floor: Float, px: Float) {
    val wide = w > h
    /** Too low for stones of the usual sizes. */
    val low = !wide && h < 680 * px
    /** How much larger than on a phone letters may be: there is more room on a tablet. */
    val grown = (min(w, h) / (411 * px)).coerceIn(1f, 1.45f)
    /** The far edge of the board, and how much of the screen there is from it to the floor. */
    val edge = h * if (wide) .42f else if (low) .375f else .43f
    private val deep = floor - edge
    private val near = if (wide) min(deep * 1.12f, w * .3f) else min(w * .635f, deep * if (low) .7f else .6f)
    /** (The farthest stone of the menu lies this far down, and is made as wide as its word needs to be read.) */
    private val last = if (wide) .3f else if (low) .13f else .165f
    val far = min(max(near * if (wide) .24f else if (low) .34f else .2f, (77 * px - last * near) / (1 - last)), near * .5f)
    /** How many dots of the screen a dot of the picture is. */
    val scale = max(w / WIDTH, (h - edge) / (TALL - EDGE))
    private val vanish = edge - (EDGE - VANISH) * scale
    private val eye = edge - far * deep / (near - far)
    /** The height on the screen of what lies so far down the board (0: its far edge, 1: the floor), and how wide a stone is there. */
    fun down(part: Float) = edge + deep * part
    fun size(y: Float) = far + (near - far) * (y - edge) / deep
    /** Where something is that slides at one speed from one height of the screen to another, when `t` of the way is done; and how far to the side, if it slides along a line of the grid that passes (x, y). */
    fun slide(from: Float, to: Float, t: Float) = eye + 1f / (1f / (from - eye) * (1 - t) + 1f / (to - eye) * t)
    fun aside(x: Float, y: Float, at: Float) = w / 2 + (x - w / 2) * (at - vanish) / (y - vanish)
    /** How much of such a way is done when what slides has come to the height `at`. */
    fun share(from: Float, to: Float, at: Float) = (1f / (at - eye) - 1f / (from - eye)) / (1f / (to - eye) - 1f / (from - eye))
    /** The row at the far edge: how wide its stones are, the middle of each, and where a stone comes to that strikes it. */
    val small = min(far, w * .148f)
    val row = (if (wide) listOf(.3f, .4f, .5f, .6f, .7f) else listOf(.115f, .31f, .5f, .69f, .885f)).map { w * it }
    val rowY = edge - small * .06f
    val strikes = edge + far * .3f
}

/** The room and the board of the title, filling the screen: the room is drawn as high as it is here, the board as wide as it has to be. */
internal fun DrawScope.room(picture: ImageBitmap, o: Outlook) {
    val wide = (picture.width * min(1f, size.width / (WIDTH * o.scale))).roundToInt(); val left = (picture.width - wide) / 2; val edge = o.edge.roundToInt()
    drawImage(picture, IntOffset(left, 0), IntSize(wide, EDGE), IntOffset.Zero, IntSize(size.width.roundToInt(), edge))
}
internal fun DrawScope.wood(picture: ImageBitmap, o: Outlook) {
    val wide = (picture.width * min(1f, size.width / (WIDTH * o.scale))).roundToInt(); val left = (picture.width - wide) / 2; val edge = o.edge.roundToInt(); val rows = min(TALL - EDGE, ((size.height - edge) / o.scale).roundToInt())
    drawImage(picture, IntOffset(left, EDGE), IntSize(wide, rows), IntOffset(0, edge), IntSize(size.width.roundToInt(), size.height.roundToInt() - edge))
}

/** A stone seen from low, `wide` across, lying at `middle`, with its shadow on the wood if it touches it. */
internal fun DrawScope.pebble(image: ImageBitmap, middle: Offset, wide: Float, turn: Float = 0f, shadow: Boolean = true, alpha: Float = 1f) {
    val high = wide * FLAT
    if (shadow) scale(1f, .42f, Offset(middle.x, middle.y + high * .27f)) {
        val c = Offset(middle.x, middle.y + high * .27f); val r = wide * .565f
        drawCircle(Brush.radialGradient(0f to Color(0xD9301603), .78f to Color(0x99301603), 1f to Color(0x00301603), center = c, radius = r), r, c)
    }
    // (A stone that is tipped turns about the point it lies on.)
    rotate(turn, if (shadow) Offset(middle.x, middle.y + high * .5f) else middle) {
        drawImage(image, dstOffset = IntOffset((middle.x - wide / 2).roundToInt(), (middle.y - high / 2).roundToInt()), dstSize = IntSize(wide.roundToInt(), high.roundToInt()), alpha = alpha)
    }
}

/** One of the menu's stones: its word and how large that may be, where it lies (across, and how far down the board), and what touching it does. */
private class Spot(val word: String, val letters: Int, val x: Float, val y: Float, val black: Boolean = false, val act: () -> Unit)

/**
 * The title: the board seen as a stone sees it that is about to be flicked. The game's name stands in the light over the far edge, where five white stones lie in a row; the menu is the stones that lie nearer: a large black one to start with, and white ones
 * farther up the board. They come sliding in along the grid as the title comes up. `going` is whether a game was left unfinished: then it can be gone on with. `ads` has the foot of the screen.
 * `flown` is how far the way to the table is come: until 1 the stone that was touched slides up the board, knocking aside what lies in its way; from 1 on it has struck the row, and some of that fly over the edge.
 */
@Composable
internal fun Title(record: Record, going: Boolean, ads: Ads, frozen: Boolean = false, flown: () -> Float = { 0f }, start: () -> Unit, resume: () -> Unit, show: (String) -> Unit) {
    val picture = ImageBitmap.imageResource(R.drawable.title); val black = ImageBitmap.imageResource(R.drawable.low_black); val white = ImageBitmap.imageResource(R.drawable.low_white); val density = LocalDensity.current
    // (What is offered stays as it was when the title came up: a new game is begun while the title is still to be seen.)
    val left = remember { going }
    /** Which of the menu's stones was touched to go to the table. */
    var flier by remember { mutableIntStateOf(0) }
    // The menu's stones on their way in, and a stone of the row that rocks when nothing was touched for a while.
    val come = remember { List(5) { Animatable(if (frozen) 1f else 0f) } }; val rock = remember { Animatable(0f) }; var rocks by remember { mutableIntStateOf(4) }
    if (!frozen) LaunchedEffect(Unit) {
        for ((i, c) in come.withIndex()) launch { delay(40L + i * 75L); c.animateTo(1f, tween(640, easing = LinearOutSlowInEasing)) }
        while (true) { delay(6200); rock.animateTo(0f, keyframes { durationMillis = 1500; -9f at 130; 7f at 390; -5f at 660; 3.4f at 920; -1.8f at 1170 }); rocks = (rocks + 3) % 5 }
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF17331F))) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val insets = WindowInsets.safeDrawing; val top = insets.getTop(density).toFloat(); val band = if (ads.on) with(density) { 58.dp.toPx() } else 0f
            val o = Outlook(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(), top, constraints.maxHeight - insets.getBottom(density) - band, density.density)
            val spots = spots(o, left, start, resume, show); val across = maxWidth
            Canvas(Modifier.fillMaxSize()) {
                room(picture, o)
                val over = flown() - 1f
                // The stones of the row: those that are struck fly over the edge and fall behind it, before the board is drawn.
                fun struck(i: Int) = over > 0f && i in 1..3
                for (i in 1..3) if (struck(i)) {
                    val t = over / .55f; val way = listOf(-1.5f, .3f, 1.9f)[i - 1]; val high = listOf(2.1f, 3f, 2.5f)[i - 1]
                    pebble(white, Offset(o.row[i] + way * o.small * t, o.rowY - (high * t - 1.9f * t * t) * o.small), o.small * (1f - .22f * t), listOf(-250f, 170f, 290f)[i - 1] * t, shadow = false)
                }
                wood(picture, o)
                for (i in o.row.indices) if (!struck(i)) pebble(white, Offset(o.row[i], o.rowY), o.small, if (i == rocks) rock.value else 0f)
            }
            Box(Modifier.offset { IntOffset(0, top.roundToInt()) }.fillMaxWidth().height(with(density) { (o.edge - top - o.small * .4f).toDp() }), contentAlignment = if (o.wide) Alignment.Center else BIAS) {
                val room = with(density) { (o.edge - top - o.small * .4f).toDp() }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Name(minOf(across * .285f, room * if (o.wide || o.low) .56f else .42f, 190.dp))
                    if (record.any) Row(Modifier.padding(top = if (o.wide || o.low) 0.dp else 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        // (Letters set larger grow only as far as the line has room for them.)
                        val letters = with(density) { minOf(15.sp.toDp() * o.grown, room * .15f, across * .055f).toSp() }
                        Text("${record.won}승 ${record.lost}패" + (if (record.drawn > 0) " ${record.drawn}무" else "") + " · 다음 상대", fontSize = letters, lineHeight = letters * 1.3f, fontWeight = FontWeight.Bold, color = CREAM, maxLines = 1, softWrap = false)
                        Level(record.level, Modifier.padding(start = 9.dp))
                    }
                }
            }
            // The menu, the farthest first: a nearer stone lies over a farther one.
            for ((i, s) in spots.withIndex().sortedBy { it.value.y }) key(s.word) {
                val by = spots[flier.coerceIn(spots.indices)]
                Stone(o, s, if (s.black) black else white, come[i], { flown().coerceAtMost(1f) }, by, i == flier) { if (i < if (left) 2 else 1) flier = i; s.act() }
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))) { ads.Banner(Modifier) }
    }
}
/** The name stands a little above the middle of the room, where the light is. */
private val BIAS = BiasAlignment(0f, .05f)

/** Where the menu's stones lie: the one to start (or go on) with first, then a new game if one was left, then the rest. */
private fun spots(o: Outlook, going: Boolean, start: () -> Unit, resume: () -> Unit, show: (String) -> Unit): List<Spot> {
    fun at(word: String, letters: Int, x: Float, down: Float, black: Boolean = false, act: () -> Unit) = Spot(word, letters, o.w * x, o.down(down), black, act)
    val how = { show("how") }; val settings = { show("settings") }; val credits = { show("credits") }
    return if (o.wide) {
        if (going) listOf(at("이어 하기", 24, .5f, .64f, true, resume), at("새로 하기", 17, .715f, .42f, act = start), at("놀이 방법", 17, .14f, .52f, act = how), at("설정", 17, .315f, .25f, act = settings), at("만든 이들", 17, .87f, .3f, act = credits))
        else listOf(at("게임 시작", 24, .5f, .64f, true, start), at("놀이 방법", 17, .17f, .48f, act = how), at("설정", 17, .335f, .25f, act = settings), at("만든 이들", 17, .76f, .38f, act = credits))
    } else if (going) listOf(at("이어 하기", 27, .5f, if (o.low) .8f else .79f, true, resume), at("새로 하기", 19, .785f, if (o.low) .49f else .525f, act = start), at("놀이 방법", 18, .2f, .42f, act = how), at("설정", 17, .72f, if (o.low) .21f else .235f, act = settings), at("만든 이들", 15, .37f, if (o.low) .13f else .165f, act = credits))
    else listOf(at("게임 시작", 27, .5f, if (o.low) .8f else .79f, true, start), at("놀이 방법", 18, .22f, .46f, act = how), at("설정", 18, .77f, .345f, act = settings), at("만든 이들", 15, .37f, .175f, act = credits))
}

private val OVAL = GenericShape { size, _ -> addOval(size.toRect()) }

/**
 * A stone of the menu with its word on it. `come` is how far it has slid in from the near end of the board; `gone` how far the stone `by` (which may be itself: `flies`) has slid towards the row.
 * One that lies in the other's way is knocked to the side as that passes.
 */
@Composable
private fun Stone(o: Outlook, s: Spot, image: ImageBitmap, come: Animatable<Float, *>, gone: () -> Float, by: Spot, flies: Boolean, onClick: () -> Unit) {
    val touch = remember { MutableInteractionSource() }; val pressed by touch.collectIsPressedAsState(); val density = LocalDensity.current
    val wide = o.size(s.y); val high = max(wide * FLAT, with(density) { 48.dp.toPx() })
    Box(
        Modifier.offset { IntOffset((s.x - wide / 2).roundToInt(), (s.y - high / 2).roundToInt()) }.size(with(density) { wide.toDp() }, with(density) { high.toDp() }).graphicsLayer {
            var x = s.x; var y = s.y; var turn = 0f; val t = gone()
            if (come.value < 1f) { y = o.slide(o.h + wide, s.y, come.value); x = o.aside(s.x, s.y, y) }
            else if (flies) { y = o.slide(s.y, o.strikes, t); x = o.aside(s.x, s.y, y) }
            else if (t > 0f && s.y < by.y) {
                val met = o.share(by.y, o.strikes, s.y); val beside = s.x - o.aside(by.x, by.y, s.y)
                if (t > met && abs(beside) < wide) { val since = (t - met) * 3.4f; val to = if (beside < 0) -1 else 1; x += to * since * o.w * .55f; y -= since * wide * .22f; turn = to * since * 34f }
            }
            val k = o.size(y) / wide; scaleX = k; scaleY = k; translationX = x - s.x; translationY = y - s.y; rotationZ = turn; transformOrigin = TransformOrigin.Center
        }.drawBehind { pebble(image, center + Offset(0f, if (pressed) high * .02f else 0f), size.width * if (pressed) .975f else 1f) },
    ) {
        Box(Modifier.matchParentSize().clip(OVAL).clickable(touch, null, role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
            // (The stone keeps its size: letters set larger grow only as far as it has room for them.)
            val size = with(density) { minOf(s.letters.sp.toDp() * o.grown, (wide * .75f / s.word.fold(0f) { all, c -> all + if (c == ' ') .26f else .93f }).toDp(), (wide * FLAT * .4f).toDp()).toSp() }
            Text(s.word, Modifier.graphicsLayer { alpha = (1f - gone() * 5f).coerceIn(0f, 1f) }.padding(bottom = with(density) { (wide * .02f).toDp() }), fontSize = size, lineHeight = size * 1.2f, fontWeight = FontWeight.Black, color = if (s.black) Color(0xFFFFF3DC) else Color(0xFF24301F), maxLines = 1, softWrap = false)
        }
    }
}

/** The game's name in thick cream letters that stand upright, `letter` high: their sides are of the board's wood. */
@Composable
internal fun Name(letter: Dp, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer(); val density = LocalDensity.current
    val laid = remember(letter, density) { measurer.measure("알까기", TextStyle(fontSize = with(density) { letter.toSp() }, fontWeight = FontWeight.Black)) }
    Canvas(modifier.size(with(density) { laid.size.width.toDp() }, with(density) { laid.size.height.toDp() }).clearAndSetSemantics { contentDescription = "알까기"; heading() }) {
        val step = letter.toPx() * .011f
        drawText(laid, Color(0x73081408), Offset(0f, step * 13)); drawText(laid, Color(0x59081408), Offset(0f, step * 11))
        for (k in 8 downTo 1) drawText(laid, lerp(Color(0xFFD49A45), Color(0xFF6E4518), k / 8f), Offset(0f, step * k))
        drawText(laid, Color(0xFFFFF6E4))
    }
}
