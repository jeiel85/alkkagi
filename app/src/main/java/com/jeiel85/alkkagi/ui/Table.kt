package com.jeiel85.alkkagi.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeiel85.alkkagi.R
import com.jeiel85.alkkagi.core.Board
import com.jeiel85.alkkagi.core.EACH
import com.jeiel85.alkkagi.core.LEVELS
import com.jeiel85.alkkagi.core.ME
import com.jeiel85.alkkagi.core.RADIUS
import com.jeiel85.alkkagi.core.Record
import com.jeiel85.alkkagi.core.SIDE
import com.jeiel85.alkkagi.core.Shot
import com.jeiel85.alkkagi.core.THEM
import com.jeiel85.alkkagi.core.TICK
import com.jeiel85.alkkagi.core.choose
import com.jeiel85.alkkagi.shop.Ads
import com.jeiel85.alkkagi.shop.NoAds
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Where a game is: my flick, theirs, stones on their way, or over. */
private enum class Phase(val says: String) { MINE("내 차례"), THEIRS("상대 차례"), MOVING("돌이 움직이는 중"), OVER("끝") }
private val ENDS = listOf("이겼어요", "졌어요", "비겼어요")
/** How near a stone a finger must come down to take hold of it, and how far it must be pulled back for a flick, in marks. */
private const val GRASP = RADIUS * 2.4f
private const val LEAST = 2.5f

/**
 * What is on the table: a board, and how the games before it went. The title and the table share it, so that a game left can be gone on with. `keep` writes both down (nothing for a board that is over, or that nothing was done on yet).
 * `from` is the board a new game begins with, when tools/play.py asks for one; players always begin with five stones a side.
 */
class Match(saved: String = "", record: Record = Record(), private val from: String = "", private val keep: (board: String, record: String) -> Unit = { _, _ -> }) {
    var board by mutableStateOf(Board(saved.ifEmpty { from })); private set
    /** (A game that ends puts another record here: one that only changed inside would go unseen.) */
    var record by mutableStateOf(record); private set
    /** The board as it will lie when everything on it has come to rest: what was last written down. */
    private var rest by mutableStateOf(board)
    /** Whether a game was begun and not brought to its end: such a one can be gone on with. */
    val under get() = rest.winner == null && rest.log != Board(from).log

    /**
     * What the flick just made leads to is written down at once, before it is shown: the stones go the same way every time, so a copy of the board played to its rest is the board as it will be.
     * Leaving the game while stones are on their way cannot take a flick back; a game that the flick ends is counted here. Gives who won, if it is over with this flick.
     */
    fun flicked(): Int? {
        val end = board.copy(); var ticks = 0; while (end.step() && ticks++ < 8000) Unit
        rest = end; val winner = end.winner
        if (winner != null) { record = Record(record.log).also { it.note(winner) }; keep("", record.log) } else keep(end.log, record.log)
        return winner
    }
    /** Puts the stones that are still on their way where they come to rest: the table is left. */
    fun settle() { if (board !== rest) { board = rest.copy(); rest = board } }
    /** A new game: nothing of the one before is left on the table. The games counted stay counted. */
    fun fresh() { board = Board(from); rest = board; keep("", record.log) }
    /** Forgets how the games went, and with it how steady the next opponent's hand has become. A game under way stays. */
    fun wipe() { record = Record(); keep(if (under) rest.log else "", record.log) }
}

/**
 * The table, where the game is played: a board to look down on, stones to pull back and let go, and the computer's flick in its turn.
 * `awake` is whether it is in front: while it is not, and while the game is stopped, the computer does not flick and stones on their way stand still. `ads` is told when a game is over and asked before the next one starts;
 * `feel` gives a little shake in the hand; `leave` goes back to the title (a game that is not over is kept in `match`). `risen` is how far the eye has risen to look down on the board (0: as low as on the title).
 * `tell`, if given, is told "held", "resumed", "again" and "leave".
 * `pull`, `open` and `frozen` are asked for by the previews only: a stone already pulled back, a panel to begin with ("pause" or "rules"), and time standing still.
 */
@Composable
internal fun Table(
    match: Match, sound: Sounds, soundOn: Boolean, setSound: () -> Unit, awake: Boolean = true, ads: Ads = NoAds, feel: (Shake) -> Unit = {}, leave: () -> Unit = {}, risen: () -> Float = { 1f }, tell: ((String) -> Unit)? = null,
    pull: Triple<Int, Float, Float>? = null, open: String = "", frozen: Boolean = false,
) {
    // (Every game is a table of its own: whatever the one before was still doing is stopped with it, and cannot write itself down over the new one.)
    key(match.board) { Game(match, sound, soundOn, setSound, awake, ads, feel, leave, risen, tell, pull, open, frozen) }
}

@Composable
private fun Game(
    match: Match, sound: Sounds, soundOn: Boolean, setSound: () -> Unit, awake: Boolean, ads: Ads, feel: (Shake) -> Unit, leave: () -> Unit, risen: () -> Float, tell: ((String) -> Unit)?, pull: Triple<Int, Float, Float>?, open: String, frozen: Boolean,
) {
    val board = match.board
    val art = Art(ImageBitmap.imageResource(R.drawable.board), ImageBitmap.imageResource(R.drawable.stone_black), ImageBitmap.imageResource(R.drawable.stone_white))
    var phase by remember { mutableStateOf(if (board.winner != null) Phase.OVER else if (board.moving) Phase.MOVING else if (board.turn == ME) Phase.MINE else Phase.THEIRS) }
    var over by remember { mutableStateOf(board.winner) }
    /** How steady the other hand is in this game. The record moves on when the last flick is made, a moment before the end is shown. */
    val level = remember { match.record.level }
    // The board is not made of things Compose watches: whatever shows it reads this count first, and every change raises it.
    var frame by remember { mutableIntStateOf(0) }
    /** The stone under the finger and how far it is pulled back, and the computer's flick shown before it is made (as a pull the other way). */
    var mine by remember { mutableStateOf(pull) }
    var theirs by remember { mutableStateOf<Triple<Int, Float, Float>?>(null) }
    /** How many flicks I have made: the game waits for this to rise in my turn. */
    var flicks by remember { mutableIntStateOf(0) }
    /** Where the board lies on the canvas, as last laid out. */
    val view = remember { arrayOf(View(0f, 0f, 1f)) }
    var sheet by rememberSaveable { mutableStateOf(open) }
    val going by rememberUpdatedState(awake && sheet == "")
    /** Waits while the game is stopped, or not in front. */
    suspend fun gate() { snapshotFlow { going }.first { it } }
    fun hold() { sheet = "pause"; tell?.invoke("held") }
    fun resume() { sheet = ""; tell?.invoke("resumed") }
    fun away() { sheet = ""; tell?.invoke("leave"); leave() }
    /** A flick was made: what it leads to is written down, and the ads are told of a game that ends with it. */
    fun flicked() { sound.flick(); if (match.flicked() != null) ads.finished() }
    // (Back stops the game rather than leaving it. From the end panel it goes to the title.)
    BackHandler { when { sheet == "rules" -> sheet = "pause"; sheet == "pause" -> resume(); over != null -> away(); else -> hold() } }

    LaunchedEffect(Unit) {
        if (frozen || board.winner != null) return@LaunchedEffect
        val random = Random(System.nanoTime())
        while (true) {
            if (!board.moving) {
                if (board.turn == THEM) {
                    phase = Phase.THEIRS; delay(600); gate()
                    val shot: Shot = withContext(Dispatchers.Default) { choose(board.copy(), level, random) } ?: return@LaunchedEffect
                    // Shown for a moment as the pull that makes it, so that it can be seen coming.
                    gate(); theirs = Triple(shot.stone, -shot.vx / POWER, -shot.vy / POWER); delay(550); gate(); theirs = null
                    if (!board.flick(shot.stone, shot.vx, shot.vy)) return@LaunchedEffect
                    flicked()
                } else {
                    phase = Phase.MINE; val made = flicks
                    snapshotFlow { flicks }.first { it > made }
                }
            }
            // The stones go on by as many ticks as each frame took, so that they slide alike on a fast and on a slow screen.
            phase = Phase.MOVING
            var last = withFrameNanos { it }; var owed = 0f
            while (board.moving) {
                // Stopped, they stand where they are, and go on from there: they end where they would have.
                if (!going) { gate(); last = withFrameNanos { it } }
                val now = withFrameNanos { it }; owed += ((now - last) / 1e9f).coerceIn(0f, .1f); last = now
                var hardest = 0f; val had = board.left(ME); val against = board.left(THEM)
                while (owed >= TICK) { owed -= TICK; board.step(); if (board.hit > hardest) hardest = board.hit }
                if (hardest > 5f) sound.tok(hardest / 130f)
                if (board.left(ME) < had) { sound.out(); feel(Shake.Bad) } else if (board.left(THEM) < against) { sound.out(); feel(Shake.Good) }
                frame++
            }
            frame++
            val winner = board.winner
            if (winner != null) {
                // A game that is over is not kept: the next time, a new board. How it went was written down when the last flick was made.
                over = winner; phase = Phase.OVER
                delay(350); if (winner == ME) { sound.won(); feel(Shake.Good) } else if (winner == THEM) { sound.lost(); feel(Shake.Bad) }
                return@LaunchedEffect
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val wide = maxWidth > maxHeight * 1.15f
        /** How tall the rows of stones left are: smaller in a narrow window. */
        val row = if (maxWidth < 330.dp) 22.dp else 26.dp
        // (The stones left are taken out here, as numbers: a description that only held the board itself would be taken for unchanged, and what is read out would stay as it was.)
        val status = (if (frame >= 0) over else null)?.let { ENDS[it] } ?: phase.says; val leftMine = board.left(ME); val leftTheirs = board.left(THEM)
        val pane: @Composable (Modifier) -> Unit = { m ->
            BoxWithConstraints(m.graphicsLayer {
                // The eye comes up from as low as a stone lies until it looks straight down on the board.
                val low = 1f - risen(); if (low > 0f) { transformOrigin = TransformOrigin(.5f, .5f); rotationX = 62f * low; cameraDistance = 14f; val near = 1f + 2.2f * low * low; scaleX = near; scaleY = near; translationY = size.height * .16f * low * low }
            }) {
                // The board takes most of its place; the rest is table, for stones to slide off onto.
                val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
                val mark = floor(min(w, h) * .86f / SIDE * 4) / 4; val v = View(floor((w - SIDE * mark) / 2), floor((h - SIDE * mark) / 2), mark); view[0] = v
                Canvas(
                    Modifier.fillMaxSize()
                        .semantics { contentDescription = "알까기 판: 내 돌 $leftMine, 상대 돌 $leftTheirs, $status" }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                if (phase != Phase.MINE || board.moving || !going) return@awaitEachGesture
                                val at = view[0]; val fx = (down.position.x - at.left) / at.mark; val fy = (down.position.y - at.top) / at.mark
                                // The nearest of my stones on the board, if the finger came down near enough to one.
                                val i = board.stones.indices.filter { board.stones[it].side == ME && !board.stones[it].out }
                                    .minByOrNull { (board.stones[it].x - fx).let { d -> d * d } + (board.stones[it].y - fy).let { d -> d * d } } ?: return@awaitEachGesture
                                val s = board.stones[i]; if ((s.x - fx) * (s.x - fx) + (s.y - fy) * (s.y - fy) > GRASP * GRASP) return@awaitEachGesture
                                down.consume(); mine = Triple(i, 0f, 0f)
                                try {
                                    while (true) {
                                        val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                        val px = (c.position.x - view[0].left) / view[0].mark - s.x; val py = (c.position.y - view[0].top) / view[0].mark - s.y
                                        if (!c.pressed) {
                                            // A touch that is taken away (a call comes in, the system takes the gesture) arrives as a lifting that is already used up: that is no flick. Nor is one let go once the game was stopped.
                                            if (c.isConsumed || !going) break
                                            // Let go: a flick, the other way from the pull, if it was pulled back far enough to mean one.
                                            if (sqrt(px * px + py * py) >= LEAST && phase == Phase.MINE && board.flick(i, -px * POWER, -py * POWER)) { flicked(); feel(Shake.Tick); flicks++ }
                                            break
                                        }
                                        mine = Triple(i, px, py); c.consume()
                                    }
                                } finally { mine = null }
                            }
                        },
                ) { if (frame >= 0) table(board, art, v, mine ?: theirs) }
                // What a screen reader finds on the board: each stone where it stands.
                if (frame >= 0) for (side in listOf(ME, THEM)) board.stones.filter { it.side == side && !it.out }.forEachIndexed { n, s ->
                    val size = with(LocalDensity.current) { (RADIUS * 2 * mark).toDp() }
                    Box(Modifier.offset { IntOffset((v.x(s.x - RADIUS)).roundToInt(), (v.y(s.y - RADIUS)).roundToInt()) }.size(size)
                        .semantics { contentDescription = "${if (side == ME) "내 돌" else "상대 돌"} ${n + 1}" })
                }
            }
        }
        val their: @Composable (Modifier) -> Unit = { m -> Left(art.white, if (frame >= 0) board.left(THEM) else 0, "상대 돌", m) }
        val my: @Composable (Modifier) -> Unit = { m -> Left(art.black, if (frame >= 0) board.left(ME) else 0, "내 돌", m) }
        val words: @Composable (Modifier) -> Unit = { m ->
            Text(if (over != null) "" else if (phase == Phase.MINE && !match.record.any && flicks == 0) "내 차례\n돌을 당겼다 놓으세요" else if (phase == Phase.MOVING) "" else phase.says,
                m, color = CREAM.copy(alpha = .85f), fontSize = 15.sp, lineHeight = 20.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        val stop: @Composable () -> Unit = { IconButton(::hold, Modifier.size(48.dp).semantics { contentDescription = "잠깐 멈춤" }) { Icon(Icons.Outlined.Pause, null, Modifier.size(26.dp), CREAM.copy(alpha = .9f)) } }
        // (What stands round the board comes up with the eye.)
        val up = Modifier.graphicsLayer { alpha = (risen() * 1.6f - .6f).coerceIn(0f, 1f) }
        if (wide) Row(Modifier.fillMaxSize()) {
            pane(Modifier.weight(1f).fillMaxHeight())
            Column(Modifier.width(210.dp).fillMaxHeight().padding(end = 16.dp, top = 10.dp, bottom = 10.dp).then(up)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { their(Modifier.height(26.dp)); Spacer(Modifier.weight(1f)); stop() }
                Level(level, Modifier.padding(top = 2.dp))
                Spacer(Modifier.weight(1f)); words(Modifier); Spacer(Modifier.weight(1f))
                my(Modifier.height(26.dp))
            }
        } else Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 6.dp).height(56.dp).then(up), verticalAlignment = Alignment.CenterVertically) {
                Column { their(Modifier.height(row)); Level(level, Modifier.padding(top = 6.dp, start = 3.dp)) }
                Spacer(Modifier.weight(1f)); stop()
            }
            pane(Modifier.weight(1f).fillMaxWidth())
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 10.dp).heightIn(min = 48.dp).then(up), verticalAlignment = Alignment.CenterVertically) {
                my(Modifier.height(row)); words(Modifier.weight(1f).padding(start = 14.dp))
            }
        }
    }

    // The end of a game: who won, how the games have gone, and how steady the next hand is. (Between two games is where a full-screen ad may come, now and then.)
    if (sheet == "") over?.let { winner ->
        Panel(ENDS[winner], null, 0f) {
            Text("이긴 판 ${match.record.won} · 진 판 ${match.record.lost}" + if (match.record.drawn > 0) " · 비긴 판 ${match.record.drawn}" else "", fontSize = 15.sp, color = CREAM.copy(alpha = .85f), textAlign = TextAlign.Center)
            Row(Modifier.padding(top = 10.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) { Text("다음 상대", fontSize = 15.sp, color = CREAM.copy(alpha = .85f)); Level(match.record.level, Modifier.padding(start = 10.dp)) }
            Wide("한 판 더", true) { ads.between { tell?.invoke("again"); match.fresh() } }
            TextButton({ ads.between { away() } }, Modifier.padding(top = 4.dp).heightIn(min = 48.dp)) { Text("처음 화면으로", fontSize = 15.sp) }
        }
    }
    if (sheet == "pause") Panel("잠깐 멈춤", ::resume) {
        Wide("계속하기", true, ::resume)
        Spacer(Modifier.height(8.dp)); Wide("놀이 방법", false) { sheet = "rules" }
        Row(
            Modifier.padding(top = 4.dp).width(210.dp).heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).toggleable(soundOn, role = Role.Switch) { setSound() }.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
        ) { Text("소리", fontSize = 16.sp, color = CREAM); Switch(soundOn, null) }
        TextButton(::away, Modifier.padding(top = 4.dp).heightIn(min = 48.dp)) { Text("처음 화면으로", fontSize = 15.sp) }
    }
    if (sheet == "rules") Panel("놀이 방법", { sheet = "pause" }) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { for (line in RULES) Text(line, fontSize = 14.sp, lineHeight = 21.sp, color = CREAM.copy(alpha = .92f)) }
        TextButton({ sheet = "pause" }, Modifier.padding(top = 6.dp).heightIn(min = 48.dp)) { Text("닫기", fontSize = 15.sp) }
    }
}

/** A panel over the table. A touch beside it closes it, if it can be closed. `dim` is how dark the table under it grows. */
@Composable
private fun Panel(title: String, close: (() -> Unit)?, dim: Float = .5f, content: @Composable ColumnScope.() -> Unit) = Box(
    Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)).pointerInput(close) { detectTapGestures { close?.invoke() } }.safeDrawingPadding().padding(20.dp), contentAlignment = Alignment.Center,
) {
    Column(
        Modifier.widthIn(max = 330.dp).clip(RoundedCornerShape(20.dp)).background(PANEL).border(1.5.dp, CREAM.copy(alpha = .22f), RoundedCornerShape(20.dp)).pointerInput(Unit) { detectTapGestures { } }.semantics { paneTitle = title }.verticalScroll(rememberScrollState()).padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, Modifier.padding(bottom = 12.dp).semantics { heading() }, fontSize = 23.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, color = CREAM, textAlign = TextAlign.Center)
        content()
    }
}
@Composable
private fun Wide(text: String, first: Boolean, onClick: () -> Unit) = Button(
    onClick, Modifier.width(210.dp).heightIn(min = 52.dp), shape = RoundedCornerShape(26.dp), colors = if (first) ButtonDefaults.buttonColors(CREAM, PANEL) else ButtonDefaults.buttonColors(CREAM.copy(alpha = .14f), CREAM),
) { Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold) }

/** The stones a side has left on the board, in a row; the ones it has lost are faint rings. */
@Composable
private fun Left(image: ImageBitmap, left: Int, whose: String, modifier: Modifier) =
    Canvas(modifier.aspectRatio(EACH * 1.12f).semantics { contentDescription = "$whose ${left}개" }) {
        val d = size.height
        for (n in 0 until EACH) {
            val at = Offset(d * (.5f + 1.12f * n), d / 2)
            if (n < left) picture(image, at, d) else drawCircle(CREAM.copy(alpha = .28f), d * .42f, at, style = Stroke(d * .07f))
        }
    }

/** How steady the opponent's hand is, as dots. */
@Composable
internal fun Level(level: Int, modifier: Modifier = Modifier) =
    Canvas(modifier.size(width = (LEVELS * 13).dp, height = 12.dp).semantics { contentDescription = "상대 실력 $level/$LEVELS" }) {
        val d = size.height * .7f
        for (n in 0 until LEVELS) {
            val at = Offset(size.height / 2 + n * size.width / LEVELS, size.height / 2)
            if (n < level) drawCircle(CREAM.copy(alpha = .9f), d / 2, at) else drawCircle(CREAM.copy(alpha = .45f), d / 2 - d * .09f, at, style = Stroke(d * .18f))
        }
    }

/** How the game is played, for whoever asks in the middle of one. */
private val RULES = listOf(
    "내 돌(검은 돌)을 누른 채 뒤로 당겼다 놓으면, 당긴 반대쪽으로 튕겨 나가요. 멀리 당길수록 세게 나가요.",
    "점선은 아무것에도 닿지 않을 때 돌이 가는 길이에요. 동그라미가 멈추는 자리예요.",
    "판 밖으로 나간 돌은 그 판에서 빠져요. 내 돌도 마찬가지예요.",
    "한 번씩 번갈아 튕겨요. 상대 돌을 모두 판 밖으로 내보내면 이겨요.",
    "이기면 다음 상대는 손이 더 정확해지고, 지면 덜 정확해져요.",
)
