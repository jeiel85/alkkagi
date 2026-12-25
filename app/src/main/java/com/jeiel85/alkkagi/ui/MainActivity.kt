package com.jeiel85.alkkagi.ui

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.jeiel85.alkkagi.R
import com.jeiel85.alkkagi.core.Board
import com.jeiel85.alkkagi.core.EACH
import com.jeiel85.alkkagi.core.LEVELS
import com.jeiel85.alkkagi.core.ME
import com.jeiel85.alkkagi.core.NOBODY
import com.jeiel85.alkkagi.core.RADIUS
import com.jeiel85.alkkagi.core.Record
import com.jeiel85.alkkagi.core.SIDE
import com.jeiel85.alkkagi.core.Shot
import com.jeiel85.alkkagi.core.THEM
import com.jeiel85.alkkagi.core.TICK
import com.jeiel85.alkkagi.core.choose
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    private lateinit var sound: Sound

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = Sound(this)
        val kept = getSharedPreferences("play", Context.MODE_PRIVATE)
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        setContent {
            val record = remember { Record(kept.getString("record", "").orEmpty()) }
            var on by remember { mutableStateOf(kept.getBoolean("sound", true)) }
            sound.on = on
            MaterialTheme(darkColorScheme(primary = CREAM, onPrimary = PANEL, surface = PANEL, onSurface = CREAM)) {
                Table(kept.getString("board", "").orEmpty(), record, sound, on, setSound = { on = !on; kept.edit { putBoolean("sound", on) } },
                    save = { board, games -> kept.edit { putString("board", board); putString("record", games) } })
            }
        }
    }
    override fun onDestroy() { sound.release(); super.onDestroy() }
}

/** Where a game is: my flick, theirs, stones on their way, or over. */
private enum class Phase(val says: String) { MINE("내 차례"), THEIRS("상대 차례"), MOVING("돌이 움직이는 중"), OVER("끝") }
private val ENDS = listOf("이겼어요", "졌어요", "비겼어요")
/** How near a stone a finger must come down to take hold of it, and how far it must be pulled back for a flick, in marks. */
private const val GRASP = RADIUS * 2.4f
private const val LEAST = 2.5f
private const val RULES = "내 돌(검은 돌)을 누른 채 뒤로 당겼다 놓으면, 당긴 반대쪽으로 튕겨 나가요. 멀리 당길수록 세게 나가요.\n\n" +
    "점선은 아무것에도 닿지 않을 때 돌이 가는 길이에요. 동그라미가 멈추는 자리예요.\n\n" +
    "판 밖으로 나간 돌은 그 판에서 빠져요. 내 돌도 마찬가지예요.\n\n" +
    "한 번씩 번갈아 튕겨요. 상대 돌을 모두 판 밖으로 내보내면 이겨요.\n\n" +
    "이기면 다음 상대는 손이 더 정확해지고, 지면 덜 정확해져요."

/**
 * The whole game: a board on a table, stones to pull back and let go, and the computer's flick in its turn.
 * `set`, `pull`, `open` and `frozen` are asked for by the previews only: a board set up by hand, a stone already pulled back, the rules or the question about a new game
 * lying open, and time standing still.
 */
@Composable
internal fun Table(saved: String, record: Record, sound: Sounds, soundOn: Boolean, setSound: () -> Unit, save: (String, String) -> Unit,
                   set: Board? = null, pull: Triple<Int, Float, Float>? = null, open: String = "", frozen: Boolean = false) {
    val art = Art(ImageBitmap.imageResource(R.drawable.board), ImageBitmap.imageResource(R.drawable.stone_black), ImageBitmap.imageResource(R.drawable.stone_white))
    /** Which game this is since the app was opened: a new number is a new board. */
    var game by remember { mutableIntStateOf(0) }
    var sheet by remember { mutableStateOf(open) }   // "rules", "new", or nothing open

    key(game) {
        val board = remember { if (game > 0) Board() else set ?: Board(saved) }
        var phase by remember { mutableStateOf(if (board.winner != null) Phase.OVER else if (board.moving) Phase.MOVING else if (board.turn == ME) Phase.MINE else Phase.THEIRS) }
        var over by remember { mutableStateOf(board.winner) }
        /** How steady the other hand is in this game. The record moves on when the last flick is made, a moment before the end is shown. */
        val level = remember { record.level }
        // The board is not made of things Compose watches: whatever shows it reads this count first, and every change raises it.
        var frame by remember { mutableIntStateOf(0) }
        /** The stone under the finger and how far it is pulled back, and the computer's flick shown before it is made (as a pull the other way). */
        var mine by remember { mutableStateOf(pull) }
        var theirs by remember { mutableStateOf<Triple<Int, Float, Float>?>(null) }
        /** How many flicks I have made: the game waits for this to rise in my turn. */
        var flicks by remember { mutableIntStateOf(0) }
        /** Where the board lies on the canvas, as last laid out. */
        val view = remember { arrayOf(View(0f, 0f, 1f)) }

        LaunchedEffect(Unit) {
            if (frozen || board.winner != null) return@LaunchedEffect
            val random = Random(System.nanoTime())
            /**
             * What the flick just made leads to is written down at once, before it is shown: the stones go the same way every time, so a copy of the board played to its rest
             * is the board as it will be. Leaving the game while stones are on their way cannot take a flick back; a game that the flick ends is counted here.
             */
            fun settle() {
                val end = board.copy(); var ticks = 0; while (end.step() && ticks++ < 8000) Unit
                val winner = end.winner
                if (winner != null) { record.note(winner); save("", record.log) } else save(end.log, record.log)
            }
            while (true) {
                if (!board.moving) {
                    if (board.turn == THEM) {
                        phase = Phase.THEIRS; delay(600)
                        val shot: Shot = withContext(Dispatchers.Default) { choose(board.copy(), level, random) } ?: return@LaunchedEffect
                        // Shown for a moment as the pull that makes it, so that it can be seen coming.
                        theirs = Triple(shot.stone, -shot.vx / POWER, -shot.vy / POWER); delay(550); theirs = null
                        if (!board.flick(shot.stone, shot.vx, shot.vy)) return@LaunchedEffect
                        sound.flick()
                    } else {
                        phase = Phase.MINE; val made = flicks
                        snapshotFlow { flicks }.first { it > made }
                    }
                    settle()
                }
                // The stones go on by as many ticks as each frame took, so that they slide alike on a fast and on a slow screen.
                phase = Phase.MOVING
                var last = withFrameNanos { it }; var owed = 0f
                while (board.moving) {
                    val now = withFrameNanos { it }; owed += ((now - last) / 1e9f).coerceIn(0f, .1f); last = now
                    var hardest = 0f; var fell = 0
                    while (owed >= TICK) { owed -= TICK; board.step(); if (board.hit > hardest) hardest = board.hit; fell += board.fell }
                    if (hardest > 5f) sound.tok(hardest / 130f)
                    if (fell > 0) sound.out()
                    frame++
                }
                frame++
                val winner = board.winner
                if (winner != null) {
                    // A game that is over is not kept: the next time, a new board. How it went was written down when the last flick was made.
                    over = winner; phase = Phase.OVER
                    delay(350); if (winner == ME) sound.won() else if (winner == THEM) sound.lost()
                    return@LaunchedEffect
                }
            }
        }

        BoxWithConstraints(Modifier.fillMaxSize().background(FELT).safeDrawingPadding()) {
            val wide = maxWidth > maxHeight * 1.15f
            /** How tall the rows of stones left are: smaller in a narrow window, so that the three buttons beside them keep their size. */
            val row = if (maxWidth < 330.dp) 19.dp else 26.dp
            // (The stones left are taken out here, as numbers: a description that only held the board itself would be taken for unchanged, and what is read out would stay as it was.)
            val status = (if (frame >= 0) over else null)?.let { ENDS[it] } ?: phase.says; val leftMine = board.left(ME); val leftTheirs = board.left(THEM)
            val pane: @Composable (Modifier) -> Unit = { m ->
                BoxWithConstraints(m) {
                    // The board takes most of its place; the rest is table, for stones to slide off onto.
                    val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
                    val mark = floor(min(w, h) * .86f / SIDE * 4) / 4; val v = View(floor((w - SIDE * mark) / 2), floor((h - SIDE * mark) / 2), mark); view[0] = v
                    Canvas(
                        Modifier.fillMaxSize()
                            .semantics { contentDescription = "알까기 판: 내 돌 $leftMine, 상대 돌 $leftTheirs, $status" }
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown()
                                    if (phase != Phase.MINE || board.moving) return@awaitEachGesture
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
                                                // A touch that is taken away (a call comes in, the system takes the gesture) arrives as a lifting that is already used up: that is no flick.
                                                if (c.isConsumed) break
                                                // Let go: a flick, the other way from the pull, if it was pulled back far enough to mean one.
                                                if (sqrt(px * px + py * py) >= LEAST && phase == Phase.MINE && board.flick(i, -px * POWER, -py * POWER)) { sound.flick(); flicks++ }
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
                Text(if (over != null) "" else if (phase == Phase.MINE && record.won + record.lost + record.drawn == 0 && flicks == 0) "내 차례 · 돌을 뒤로 당겼다 놓으세요" else if (phase == Phase.MOVING) "" else phase.says,
                    m, color = CREAM.copy(alpha = .85f), fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            val buttons: @Composable () -> Unit = {
                Act(Icons.AutoMirrored.Outlined.HelpOutline, "놀이 방법") { sheet = "rules" }
                Act(Icons.Outlined.Refresh, "새 판") { if (over != null || board.log == Board().log) game++ else sheet = "new" }
                Act(if (soundOn) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff, if (soundOn) "소리 끄기" else "소리 켜기", setSound)
            }
            if (wide) Row(Modifier.fillMaxSize()) {
                pane(Modifier.weight(1f).fillMaxHeight())
                Column(Modifier.width(210.dp).fillMaxHeight().padding(end = 16.dp, top = 10.dp, bottom = 10.dp)) {
                    their(Modifier.height(30.dp)); Level(level, Modifier.padding(top = 8.dp))
                    Spacer(Modifier.weight(1f)); words(Modifier); Spacer(Modifier.weight(1f))
                    my(Modifier.height(30.dp)); Row(Modifier.padding(top = 6.dp)) { buttons() }
                }
            } else Column(Modifier.fillMaxSize()) {
                // Their stones with their steadiness under them, so that the row fits a narrow window beside the three buttons.
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 6.dp).height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column { their(Modifier.height(row)); Level(level, Modifier.padding(top = 6.dp, start = 3.dp)) }
                    Spacer(Modifier.weight(1f)); buttons()
                }
                pane(Modifier.weight(1f).fillMaxWidth())
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 10.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    my(Modifier.height(row)); words(Modifier.weight(1f).padding(start = 14.dp))
                }
            }

            // The end of a game: who won, how the games have gone, and how steady the next hand is.
            over?.let { winner ->
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Surface(Modifier.widthIn(max = 300.dp).semantics { paneTitle = ENDS[winner] }, shape = RoundedCornerShape(22.dp), color = PANEL.copy(alpha = .96f), shadowElevation = 8.dp) {
                        Column(Modifier.padding(horizontal = 26.dp, vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(ENDS[winner], fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = CREAM)
                            Text("이긴 판 ${record.won} · 진 판 ${record.lost}" + if (record.drawn > 0) " · 비긴 판 ${record.drawn}" else "", fontSize = 14.sp, color = CREAM.copy(alpha = .8f), modifier = Modifier.padding(top = 8.dp))
                            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("다음 상대", fontSize = 14.sp, color = CREAM.copy(alpha = .8f)); Level(record.level, Modifier.padding(start = 10.dp))
                            }
                            Button({ game++ }, Modifier.padding(top = 16.dp)) { Text("한 판 더") }
                        }
                    }
                }
            }

            if (sheet != "") {
                BackHandler { sheet = "" }
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .5f)).pointerInput(Unit) { detectTapGestures { sheet = "" } }, contentAlignment = Alignment.Center) {
                    Surface(Modifier.padding(24.dp).widthIn(max = 360.dp).pointerInput(Unit) { detectTapGestures { } }.semantics { paneTitle = if (sheet == "rules") "놀이 방법" else "새 판" },
                        shape = RoundedCornerShape(22.dp), color = PANEL) {
                        Column(Modifier.padding(start = 22.dp, end = 14.dp, top = 20.dp, bottom = 8.dp)) {
                            if (sheet == "rules") {
                                Text("놀이 방법", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = CREAM)
                                Text(RULES, Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(top = 10.dp, end = 8.dp), fontSize = 14.sp, lineHeight = 21.sp, color = CREAM.copy(alpha = .9f))
                                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.End) { TextButton({ sheet = "" }) { Text("닫기") } }
                            } else {
                                Text("새 판을 시작할까요?", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = CREAM)
                                Text("하던 판은 없어지고, 이긴 판과 진 판은 그대로예요.", fontSize = 14.sp, color = CREAM.copy(alpha = .8f), modifier = Modifier.padding(top = 6.dp, end = 8.dp))
                                Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.End) {
                                    TextButton({ sheet = "" }) { Text("그만두기") }
                                    TextButton({ sheet = ""; save("", record.log); game++ }) { Text("새 판") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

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
private fun Level(level: Int, modifier: Modifier) =
    Canvas(modifier.size(width = (LEVELS * 13).dp, height = 12.dp).semantics { contentDescription = "상대 실력 $level/$LEVELS" }) {
        val d = size.height * .7f
        for (n in 0 until LEVELS) {
            val at = Offset(size.height / 2 + n * size.width / LEVELS, size.height / 2)
            if (n < level) drawCircle(CREAM.copy(alpha = .9f), d / 2, at) else drawCircle(CREAM.copy(alpha = .45f), d / 2 - d * .09f, at, style = Stroke(d * .18f))
        }
    }

@Composable
private fun Act(icon: ImageVector, name: String, act: () -> Unit) =
    Box(Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClick = act).semantics { contentDescription = name }, contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(24.dp), tint = CREAM.copy(alpha = .9f))
    }
