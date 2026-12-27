package com.jeiel85.alkkagi.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.jeiel85.alkkagi.R
import com.jeiel85.alkkagi.core.Board
import com.jeiel85.alkkagi.core.Record
import com.jeiel85.alkkagi.core.SIDE
import com.jeiel85.alkkagi.core.TICK
import com.jeiel85.alkkagi.shop.Offer
import com.jeiel85.alkkagi.shop.Shop
import com.jeiel85.alkkagi.shop.Why
import kotlinx.coroutines.delay

private const val POLICY = "https://jeiel85.github.io/alkkagi/privacy.html"
private val DEEP = Color(0xFF15352A)
private val SHEET = Color(0xFF285644)
private val LINE = Color(0x26F4EBD8)
private val FAINT = Color(0xFFBCCBBB)
private val HOT = Color(0xFFFFA48C)
private val HONEY = Color(0xFFF2B04C)

/** A page over the title: a notice on the dark cloth the board lies on, with the page's name over it. What it holds scrolls. */
@Composable
private fun Page(name: String, close: () -> Unit, content: @Composable ColumnScope.() -> Unit) = Column(
    // (A touch on the page goes no further: the title is under it.)
    Modifier.fillMaxSize().background(PANEL).pointerInput(Unit) { detectTapGestures { } }.semantics { paneTitle = name }, horizontalAlignment = Alignment.CenterHorizontally,
) {
    Box(
        Modifier.fillMaxWidth().background(DEEP).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).height(56.dp).padding(horizontal = 4.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        IconButton(close, Modifier.size(48.dp)) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "돌아가기", tint = CREAM) }
        Text(name, Modifier.padding(start = 52.dp).semantics { heading() }, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = CREAM)
    }
    Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)).padding(horizontal = 18.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 500.dp).fillMaxWidth(), content = content)
    }
}
@Composable
private fun Plate(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(SHEET).padding(horizontal = 16.dp, vertical = 6.dp), content = content)
/** The name of a part of a page, with a stone before it. */
@Composable
private fun Head(text: String) = Row(Modifier.padding(start = 2.dp, top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    Image(ImageBitmap.imageResource(R.drawable.stone_white), null, Modifier.size(15.dp)); Text(text, Modifier.padding(start = 8.dp).semantics { heading() }, fontSize = 16.sp, fontWeight = FontWeight.Black, color = CREAM)
}

// ---------------------------------------------------------------- how to play

/** A flick that is shown over and over: the board it is made on, which way and how far the stone is pulled back (in marks), and what is said of it. */
internal class Lesson(val says: String, val x: Float, val y: Float, val mine: List<Pair<Float, Float>>, val theirs: List<Pair<Float, Float>>)
internal val LESSONS = listOf(
    Lesson("당긴 반대쪽으로 튕겨 나가요. 멀리 당길수록 세요", -5f, 17f, listOf(42f to 64f, 78f to 74f), listOf(50f to 34f, 24f to 24f)),
    Lesson("상대 돌을 판 밖으로 밀어내면 그 돌은 빠져요", 4f, 21f, listOf(60f to 56f, 24f to 76f), listOf(51f to 10f, 80f to 26f)),
    Lesson("너무 세면 내 돌이 나가요. 나간 내 돌도 빠져요", -3f, 24f, listOf(56f to 58f, 26f to 74f), listOf(34f to 22f, 76f to 34f)),
)

/** How to play: a stone that is pulled back and let go by itself, over and over, and the few things there are to know besides. */
@Composable
fun How(frozen: Boolean = false, close: () -> Unit) = Page("놀이 방법", close) {
    val art = Art(ImageBitmap.imageResource(R.drawable.board), ImageBitmap.imageResource(R.drawable.stone_black), ImageBitmap.imageResource(R.drawable.stone_white))
    var lesson by remember { mutableIntStateOf(0) }; val board = remember(lesson) { LESSONS[lesson].let { Board.of(it.mine, it.theirs) } }
    // How far the stone is pulled back, whether it is held, and a count that is raised whenever the stones have moved (Compose does not watch the board itself).
    val pull = remember { Animatable(if (frozen) 1f else 0f) }; var held by remember { mutableStateOf(frozen) }; var frame by remember { mutableIntStateOf(0) }
    if (!frozen) LaunchedEffect(lesson) {
        val l = LESSONS[lesson]; pull.snapTo(0f); delay(700); held = true; pull.animateTo(1f, tween(900, easing = FastOutSlowInEasing)); delay(380); held = false
        board.flick(0, -l.x * POWER, -l.y * POWER); var last = withFrameNanos { it }; var owed = 0f
        while (board.moving) { val now = withFrameNanos { it }; owed += ((now - last) / 1e9f).coerceIn(0f, .1f); last = now; while (owed >= TICK) { owed -= TICK; board.step() }; frame++ }
        delay(1500); lesson = (lesson + 1) % LESSONS.size
    }
    Plate {
        Canvas(Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp).widthIn(max = 320.dp).fillMaxWidth().aspectRatio(1f).semantics { contentDescription = "돌을 당겼다 놓는 모습" }) {
            if (frame < 0) return@Canvas
            val l = LESSONS[lesson]; val v = View(size.width * .05f, size.width * .05f, size.width * .9f / SIDE); val s = board.stones[0]
            table(board, art, v, if (held) Triple(0, l.x * pull.value, l.y * pull.value) else null)
            // The finger that pulls.
            if (held) { val at = Offset(v.x(s.x + l.x * pull.value), v.y(s.y + l.y * pull.value)); drawCircle(CREAM.copy(alpha = .45f), v.mark * 6f, at); drawCircle(CREAM, v.mark * 6f, at, style = Stroke(v.mark * .7f)) }
        }
        Text(LESSONS[lesson].says, Modifier.padding(vertical = 10.dp).fillMaxWidth().heightIn(min = 44.dp), fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, color = CREAM, textAlign = TextAlign.Center)
    }
    Head("이기려면")
    Plate { Text("한 번씩 번갈아 튕겨요. 상대 돌을 모두 판 밖으로 내보내면 이겨요.", Modifier.padding(vertical = 10.dp), fontSize = 15.sp, lineHeight = 22.sp, color = CREAM) }
    Head("상대 실력")
    Plate {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Level(3); Text("이기면 다음 상대는 손이 더 정확해지고, 지면 덜 정확해져요.", Modifier.padding(start = 14.dp), fontSize = 15.sp, lineHeight = 22.sp, color = CREAM)
        }
    }
    Spacer(Modifier.height(10.dp))
}

// ---------------------------------------------------------------- settings

/**
 * The settings: sound and the shakes in the hand, taking the ads away for good (`buy` opens Play's sheet), and the games won and lost, which can be wiped (`wipe`).
 * What is shown about the ads is what the shop knows: a price to buy at only when Play named one.
 */
@Composable
fun Settings(taste: Taste, shop: Shop, record: Record, version: String, buy: () -> Unit, wipe: () -> Unit, close: () -> Unit) = Page("설정", close) {
    var asking by remember { mutableStateOf(false) }
    Plate { Toggle("소리", taste.sound) { taste.sound(it) }; HorizontalDivider(color = LINE); Toggle("진동", taste.feel) { taste.feel(it) } }

    Head("기록")
    Plate {
        if (record.any) {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 2.dp)) { Count("이긴 판", "${record.won}번"); Count("진 판", "${record.lost}번"); if (record.drawn > 0) Count("비긴 판", "${record.drawn}번") }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp), Arrangement.Center, Alignment.CenterVertically) { Text("다음 상대", fontSize = 13.sp, color = FAINT); Level(record.level, Modifier.padding(start = 10.dp)) }
        } else Text("아직 기록이 없어요", Modifier.padding(top = 14.dp), fontSize = 15.sp, color = CREAM)
        TextButton({ asking = true }, Modifier.heightIn(min = 48.dp), enabled = record.any, contentPadding = PaddingValues()) { Text("기록 지우기", fontSize = 15.sp, color = if (record.any) HOT else FAINT.copy(alpha = .5f)) }
    }

    Head("광고")
    Plate {
        val offer = shop.offer
        Text("광고 영구 제거", Modifier.padding(top = 10.dp), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = CREAM)
        Text("한 번 사면 이 게임의 광고가 모두 사라져요.", Modifier.padding(top = 3.dp), fontSize = 14.sp, lineHeight = 20.sp, color = FAINT)
        when (offer) {
            Offer.Owned -> Row(Modifier.padding(top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, null, Modifier.size(22.dp), tint = HONEY); Text("광고를 지웠어요", Modifier.padding(start = 6.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = CREAM)
            }
            is Offer.Open -> Button(buy, Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(26.dp), colors = ButtonDefaults.buttonColors(HONEY, DEEP)) { Text("${offer.price}에 사기", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            else -> Text(
                when (offer) {
                    Offer.Waiting -> "결제가 끝나기를 기다리고 있어요."
                    is Offer.Closed -> when (offer.why) { Why.NoPlay -> "이 기기에서는 Play 결제를 쓸 수 없어요."; Why.NotOnSale -> "아직 판매를 시작하지 않았어요."; Why.NoAnswer -> "Play 스토어에 닿지 못했어요." }
                    else -> "Play 스토어에 물어보는 중이에요."
                },
                Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(DEEP).padding(horizontal = 12.dp, vertical = 10.dp), fontSize = 14.sp, color = CREAM,
            )
        }
        // (Asked again, Play also finds a purchase that was made on another device.)
        if (offer != Offer.Owned) TextButton({ shop.ask() }, Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues()) { Text("구매 복원", fontSize = 15.sp, color = CREAM) } else Spacer(Modifier.height(2.dp))
    }
    Policy()
    Text("버전 $version", Modifier.fillMaxWidth(), fontSize = 13.sp, color = FAINT, textAlign = TextAlign.Center)

    if (asking) AlertDialog(
        onDismissRequest = { asking = false }, title = { Text("기록을 지울까요?") }, text = { Text("이긴 판과 진 판의 수가 지워지고, 상대 실력도 처음으로 돌아가요.") },
        confirmButton = { TextButton({ asking = false; wipe() }) { Text("지우기", color = HOT) } }, dismissButton = { TextButton({ asking = false }) { Text("닫기", color = CREAM) } }, containerColor = PANEL,
    )
}

/** A number of the record over what it counts. */
@Composable
private fun RowScope.Count(what: String, number: String) = Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
    // (Set by the line the letters stand on: with and without Hangul in it a line is not as high.)
    Text(number, Modifier.paddingFromBaseline(top = 22.sp), fontSize = 19.sp, fontWeight = FontWeight.Black, color = CREAM, maxLines = 1); Text(what, Modifier.padding(top = 2.dp), fontSize = 12.sp, color = FAINT, textAlign = TextAlign.Center)
}

/** The way to the privacy policy, which is a page on the web. Where nothing can open it, its address is written out to be read. */
@Composable
private fun Policy() {
    val context = LocalContext.current; var bare by remember { mutableStateOf(false) }
    TextButton({ try { context.startActivity(Intent(Intent.ACTION_VIEW, POLICY.toUri())) } catch (_: ActivityNotFoundException) { bare = true } }, Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 48.dp)) { Text("개인정보처리방침", fontSize = 15.sp, color = CREAM) }
    if (bare) Text(POLICY, Modifier.padding(bottom = 10.dp).fillMaxWidth(), fontSize = 14.sp, color = CREAM, textAlign = TextAlign.Center)
}
@Composable
private fun Toggle(name: String, on: Boolean, set: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(on, role = Role.Switch, onValueChange = set), verticalAlignment = Alignment.CenterVertically,
) { Text(name, Modifier.weight(1f), fontSize = 16.sp, color = CREAM); Switch(on, null, colors = SwitchDefaults.colors(checkedThumbColor = DEEP, checkedTrackColor = HONEY, uncheckedTrackColor = DEEP, uncheckedThumbColor = FAINT, uncheckedBorderColor = FAINT)) }

// ---------------------------------------------------------------- credits

/** Who made the game, and what it is made with. */
@Composable
fun Credits(version: String, close: () -> Unit) = Page("만든 이들", close) {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Name(64.dp)
        Text("버전 $version", Modifier.padding(top = 12.dp), fontSize = 13.sp, color = FAINT)
    }
    Head("만든 곳")
    Plate { Line("기획 · 개발", "EL Studio"); HorizontalDivider(color = LINE); Line("그림", "이미지 생성 AI로 그렸어요"); HorizontalDivider(color = LINE); Line("소리", "게임 안에서 만들어 내는 소리예요") }
    Head("쓰인 것들")
    Plate {
        Line("Jetpack Compose · AndroidX", "Apache License 2.0"); HorizontalDivider(color = LINE); Line("Kotlin · kotlinx.coroutines", "Apache License 2.0"); HorizontalDivider(color = LINE)
        Line("Google Mobile Ads SDK", "Google"); HorizontalDivider(color = LINE); Line("Google Play Billing Library", "Google")
    }
    Text("© 2026 EL Studio", Modifier.padding(top = 20.dp).fillMaxWidth(), fontSize = 13.sp, color = FAINT, textAlign = TextAlign.Center)
}

@Composable
private fun Line(what: String, who: String) = Column(Modifier.fillMaxWidth().padding(vertical = 10.dp).semantics(mergeDescendants = true) {}) {
    Text(what, fontSize = 13.sp, color = FAINT); Text(who, Modifier.padding(top = 2.dp), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = CREAM)
}
