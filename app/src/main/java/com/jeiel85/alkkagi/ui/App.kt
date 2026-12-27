package com.jeiel85.alkkagi.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.jeiel85.alkkagi.shop.Ads
import com.jeiel85.alkkagi.shop.Shop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The screens of the game: the studio's mark, the title with its menu, and the table. */
enum class Screen { Logo, Title, Play }

/** A little shake in the hand: a tick (a stone is flicked), a good one (a stone of theirs goes over the edge, a game won), a bad one (a stone of one's own goes, a game lost). */
enum class Shake { Tick, Good, Bad }
private fun View.shake(s: Shake) = performHapticFeedback(when (s) {
    Shake.Tick -> HapticFeedbackConstants.CLOCK_TICK
    Shake.Good -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY
    Shake.Bad -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
})

/** What the player set: sound, and the shakes in the hand. `keep` writes a setting down under its name. */
class Taste(sound: Boolean, feel: Boolean, private val keep: (String, Boolean) -> Unit) {
    var sound by mutableStateOf(sound); private set
    var feel by mutableStateOf(feel); private set
    fun sound(on: Boolean) { sound = on; keep("sound", on) }
    fun feel(on: Boolean) { feel = on; keep("feel", on) }
}

/** How far the way from the title to the table is when nothing of the title is to be seen any more (1: the flicked stone strikes, 2: the table lies flat). */
private const val PARTED = 1.45f

/**
 * The whole game: the studio's mark when it is opened, then the title, where the eye is as low as a stone on the board, and from there the table, looked down on.
 * Between the two a stone is flicked: it slides up the board of the title and strikes the row at its far edge, and as they fly the eye rises until it looks down on the game's own board. Coming back, the eye sinks to the board again.
 * From the title a game is started or gone on with, or how to play, the settings and the credits are opened; from the table back to the title (a game that is not over is kept).
 * `first` is the screen to begin on (the table, when tools/play.py asks for it). `page` is for drawing the title with a page open ("how", "settings", "credits"), `along` for drawing it so far on the way to the table.
 * `tell`, if given, is told which screen is up: "screen title -", "screen title settings", "screen play -".
 */
@Composable
fun App(match: Match, sound: Sounds, taste: Taste, shop: Shop, ads: Ads, buy: () -> Unit, version: String, awake: Boolean = true, first: Screen = Screen.Logo,
        page: String = "", along: Float = 0f, frozen: Boolean = false, tell: ((String) -> Unit)? = null) {
    var screen by rememberSaveable { mutableStateOf(first) }
    var open by rememberSaveable { mutableStateOf(page) }
    val view = LocalView.current; val scope = rememberCoroutineScope()
    val feel = remember(view) { { s: Shake -> if (taste.feel) view.shake(s) } }
    /** How far from the title to the table: to 1 the stone is on its way to the row, to 2 the eye rises. */
    val way = remember { Animatable(if (along > 0f) along else if (screen == Screen.Play) 2f else 0f) }
    var moving by remember { mutableStateOf(false) }
    var home by remember { mutableStateOf(false) }
    /** To the table: `ready` sets up the game there while the title still covers it. */
    fun play(ready: () -> Unit = {}) {
        if (moving) return
        moving = true
        scope.launch {
            try {
                sound.flick(); feel(Shake.Tick); way.animateTo(1f, tween(340, easing = LinearEasing))
                ready(); screen = Screen.Play; sound.tok(1f); feel(Shake.Good)
                launch { delay(150); sound.out() }
                way.animateTo(2f, tween(560, easing = FastOutSlowInEasing))
            } finally { moving = false }
        }
    }
    /** Back to the title. Stones still on their way on the table are put where they come to rest, which is what was written down when they were flicked. */
    fun leave() {
        if (moving) return
        moving = true; home = true
        scope.launch {
            try { way.animateTo(1f, tween(480, easing = FastOutSlowInEasing)); match.settle(); screen = Screen.Title; way.snapTo(0f) } finally { moving = false; home = false }
        }
    }

    if (tell != null) LaunchedEffect(screen, open) { tell("screen ${screen.name.lowercase()} ${if (screen == Screen.Title && open != "") open else "-"}") }

    Box(Modifier.fillMaxSize().background(FELT)) {
        if (screen == Screen.Play) {
            Table(match, sound, taste.sound, setSound = { taste.sound(!taste.sound) }, awake = awake && !moving, ads = ads, feel = feel, leave = ::leave, frozen = frozen, risen = { (way.value - 1f).coerceIn(0f, 1f) }, tell = tell)
            BackHandler(home) { }
        }
        // The title, and what is left of it while the eye rises or sinks. (By then, as under an open page, it is not there for a screen reader: only what it leads to is read and touched.)
        val seen by remember { derivedStateOf { way.value < PARTED } }
        if (screen == Screen.Title || screen == Screen.Play && seen) {
            val there = screen == Screen.Title && open == ""
            Box(Modifier.fillMaxSize().graphicsLayer {
                // (The eye that rises looks down: what was before it goes up out of sight, and the board that was under it is the game's.)
                if (screen == Screen.Play) { val up = (way.value - 1f) / (PARTED - 1f); alpha = ((1f - up) * 1.5f).coerceIn(0f, 1f); translationY = -size.height * .13f * up; scaleX = 1f + .3f * up; scaleY = 1f + .3f * up; transformOrigin = TransformOrigin(.5f, .43f) }
            }.then(if (there) Modifier else Modifier.clearAndSetSemantics { })) {
                Title(match.record, match.under, ads, frozen, flown = { if (home) 0f else way.value }, start = { play { if (match.under || match.board.winner != null) match.fresh() } }, resume = { play() }, show = { open = it })
            }
        }
        if (screen == Screen.Title) {
            // (The page that is going away is still drawn while it goes.)
            var last by remember { mutableStateOf(open) }
            if (open != "") last = open
            BackHandler(open != "") { open = "" }
            AnimatedVisibility(open != "", enter = slideInVertically(tween(340, easing = FastOutSlowInEasing)) { it }, exit = slideOutVertically(tween(260)) { it }) {
                when (last) {
                    "how" -> How(frozen) { open = "" }
                    "settings" -> Settings(taste, shop, match.record, version, buy, wipe = { match.wipe() }) { open = "" }
                    else -> Credits(version) { open = "" }
                }
            }
        }
        // (On the way from one to the other nothing can be touched.)
        if (moving) Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } })
        AnimatedVisibility(screen == Screen.Logo, enter = fadeIn(), exit = fadeOut(tween(360))) { Logo({ if (screen == Screen.Logo) screen = Screen.Title }, frozen) }
    }
}
