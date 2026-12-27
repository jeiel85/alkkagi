package com.jeiel85.alkkagi.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeiel85.alkkagi.R
import com.jeiel85.alkkagi.core.*
import com.jeiel85.alkkagi.shop.*

private object Mute : Sounds { override fun flick() {}; override fun tok(hard: Float) {}; override fun out() {}; override fun won() {}; override fun lost() {} }

@Composable
private fun Look(content: @Composable () -> Unit) = MaterialTheme(darkColorScheme(primary = CREAM, onPrimary = PANEL, surface = PANEL, onSurface = CREAM)) { Box(Modifier.fillMaxSize().background(FELT)) { content() } }

/** The table as pictures, for looking at it without a device: `android preview render` draws each of these. Time stands still in all of them. `then` is done with the board before it is shown. */
@Composable
private fun Screen(board: String = "", record: String = "", pull: Triple<Int, Float, Float>? = null, open: String = "", then: (Board) -> Unit = {}) = Look {
    Table(remember { Match(board, Record(record)).also { then(it.board) } }, Mute, true, {}, pull = pull, open = open, frozen = true)
}

/** A game some flicks in: three of mine and four of theirs left, here and there on the board. */
private const val MID = "1;0;3000.6600,5800.4800,7800.8400,-,-,2200.3000,4700.1800,7000.3400,8800.1200,-"
/** One flick before the end: my stone under their last one, which stands near the edge. */
private const val LAST = "1;0;3000.6600,5800.3000,-,-,-,5800.1000,-,-,-,-"
/** The same the other way round. */
private const val LOSING = "1;1;5800.9000,-,-,-,-,2200.3000,5800.7000,7000.3400,-,-"
private fun Board.play(stone: Int, vx: Float, vy: Float, ticks: Int = 8000) { flick(stone, vx, vy); var t = 0; while (t++ < ticks && step()) Unit }

@Preview(widthDp = 360, heightDp = 760) @Composable fun Start() = Screen()
@Preview(widthDp = 360, heightDp = 760) @Composable fun Aiming() = Screen(record = "1;2;1;0;0", pull = Triple(2, 4f, 17f))
@Preview(widthDp = 360, heightDp = 760) @Composable fun Theirs() = Screen(MID.replaceFirst("1;0", "1;1"), "1;3;2;1;0")
/** Stones on their way: my flick has just struck one of theirs, which is going over the top edge, and mine slides on. */
@Preview(widthDp = 360, heightDp = 760) @Composable fun Flying() = Screen("1;0;3000.6600,5800.4800,7800.8400,-,-,2200.3000,4700.1800,7000.3400,6000.1000,-", "1;3;2;1;0") { it.play(1, 6f, -150f, 46) }
@Preview(widthDp = 360, heightDp = 760) @Composable fun Won() = Screen(LAST, "1;4;3;1;0") { it.play(1, 0f, -120f) }
@Preview(widthDp = 360, heightDp = 760) @Composable fun Lost() = Screen(LOSING, "1;2;3;2;1") { it.play(EACH + 1, 0f, 120f) }
@Preview(widthDp = 360, heightDp = 760) @Composable fun Paused() = Screen(MID, "1;3;2;1;0", open = "pause")
@Preview(widthDp = 360, heightDp = 760) @Composable fun Rules() = Screen(MID, "1;3;2;1;0", open = "rules")
@Preview(widthDp = 800, heightDp = 380) @Composable fun Wide() = Screen(MID, "1;3;2;1;0", pull = Triple(1, -6f, 14f))
@Preview(widthDp = 320, heightDp = 480) @Composable fun Small() = Screen(MID, "1;1;0;2;0")

/** The screens around the table. A shop that says what it is told to, and no ads: neither can be had where the pictures are drawn. */
@Composable
private fun Shell(first: Screen = Screen.Title, page: String = "", record: String = "1;3;12;9;0", offer: Offer = Offer.Closed(Why.NotOnSale), going: Boolean = false, ads: Ads = NoAds, along: Float = 0f) = Look {
    val shop = remember { object : Shop { override val offer = offer; override fun buy(activity: android.app.Activity) {}; override fun ask() {} } }
    App(remember { Match(if (going) MID else "", Record(record)) }, Mute, remember { Taste(true, true) { _, _ -> } }, shop, ads, {}, "0.2.1", first = first, page = page, along = along, frozen = true)
}
/** A band where the ad would be, drawn grey. */
private object Band : Ads {
    override val on = true
    @Composable override fun Banner(modifier: Modifier) = Box(modifier.fillMaxWidth().height(58.dp).background(Color(0x99000000)), contentAlignment = Alignment.Center) { Text("광고 자리", color = Color.White, fontSize = 13.sp) }
    override fun finished() {}
    override fun between(then: () -> Unit) = then()
}
@Preview(widthDp = 411, heightDp = 914) @Composable fun Mark() = Shell(Screen.Logo)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Menu() = Shell(record = "", ads = Band)
@Preview(widthDp = 411, heightDp = 914) @Composable fun MenuGoing() = Shell(going = true, ads = Band)
/** The flicked stone on its way up the board; the row struck; the eye rising. */
@Preview(widthDp = 411, heightDp = 914) @Composable fun Flicked() = Shell(along = .34f)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Struck() = Shell(Screen.Play, along = 1.1f)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Rising() = Shell(Screen.Play, along = 1.28f)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Risen() = Shell(Screen.Play, along = 1.6f)
@Preview(widthDp = 411, heightDp = 914) @Composable fun HowTo() = Shell(page = "how")
@Preview(widthDp = 411, heightDp = 914) @Composable fun Setting() = Shell(page = "settings")
@Preview(widthDp = 411, heightDp = 914) @Composable fun SettingSale() = Shell(page = "settings", record = "", offer = Offer.Open("₩2,500"))
@Preview(widthDp = 411, heightDp = 914) @Composable fun SettingOwned() = Shell(page = "settings", offer = Offer.Owned)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Credit() = Shell(page = "credits")
@Preview(widthDp = 914, heightDp = 411) @Composable fun MenuWide() = Shell(going = true, ads = Band)
@Preview(widthDp = 320, heightDp = 480) @Composable fun MenuSmall() = Shell(going = true, ads = Band)
@Preview(widthDp = 360, heightDp = 640) @Composable fun MenuShort() = Shell(going = true, ads = Band)
@Preview(widthDp = 411, heightDp = 914, fontScale = 1.6f) @Composable fun MenuLarge() = Shell(ads = Band)
@Preview(widthDp = 600, heightDp = 960) @Composable fun MenuTablet() = Shell(ads = Band)

// ---------------------------------------------------------------- the store's pictures (tools/store.sh)
private const val PHONE = "spec:width=1080px,height=1920px,dpi=420"
private const val COVER = "spec:width=1024px,height=500px,dpi=160"
/** The wide picture at the head of the store page: along the board, the name in the light over its far edge, a black stone in front and the row of white ones, two of them already flying. */
@Preview(device = COVER) @Composable fun StoreCover() = Box(Modifier.fillMaxSize()) {
    val picture = ImageBitmap.imageResource(R.drawable.title); val black = ImageBitmap.imageResource(R.drawable.low_black); val white = ImageBitmap.imageResource(R.drawable.low_white)
    Canvas(Modifier.fillMaxSize()) {
        val o = Outlook(size.width, size.height, 0f, size.height, density); val edge = o.edge
        room(picture, o); pebble(white, Offset(size.width * .845f, edge - 88f), 92f, 24f, shadow = false); wood(picture, o)
        for (x in listOf(.1f, .235f, .75f, .92f)) pebble(white, Offset(size.width * x, edge + 2f), 104f, if (x == .75f) 13f else 0f)
        pebble(black, Offset(size.width * .5f, size.height * .79f), 268f)
    }
    Box(Modifier.align(Alignment.TopCenter).offset(y = 6.dp)) { Name(138.dp) }
}
@Preview(device = PHONE) @Composable fun Store1() = Shell()
@Preview(device = PHONE) @Composable fun Store2() = Screen(MID, "1;3;2;1;0", pull = Triple(1, -6f, 14f))
@Preview(device = PHONE) @Composable fun Store3() = Screen("1;0;3000.6600,5800.4800,7800.8400,-,-,2200.3000,4700.1800,7000.3400,6000.1000,-", "1;3;2;1;0") { it.play(1, 6f, -150f, 46) }
@Preview(device = PHONE) @Composable fun Store4() = Screen(LAST, "1;4;3;1;0") { it.play(1, 0f, -120f) }
@Preview(device = PHONE) @Composable fun Store5() = Shell(page = "how")
