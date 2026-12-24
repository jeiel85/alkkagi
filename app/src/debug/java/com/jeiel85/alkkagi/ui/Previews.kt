package com.jeiel85.alkkagi.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import com.jeiel85.alkkagi.core.Board
import com.jeiel85.alkkagi.core.Record
import com.jeiel85.alkkagi.core.THEM

/** The screens as pictures, for looking at them without a device: `android preview render` draws each of these. Time stands still in all of them. */
@Composable
private fun Screen(board: () -> Board, record: String = "", pull: Triple<Int, Float, Float>? = null, open: String = "") {
    val sound = remember { object : Sounds { override fun flick() {}; override fun tok(hard: Float) {}; override fun out() {}; override fun won() {}; override fun lost() {} } }
    MaterialTheme(darkColorScheme(primary = CREAM, onPrimary = PANEL, surface = PANEL, onSurface = CREAM)) {
        Table("", remember { Record(record) }, sound, true, {}, { _, _ -> }, remember { board() }, pull, open, frozen = true)
    }
}

/** A game some flicks in: three of mine and four of theirs left, here and there on the board. */
private fun middle(turn: Int = 0) = Board.of(listOf(30f to 66f, 58f to 48f, 78f to 84f), listOf(22f to 30f, 47f to 18f, 70f to 34f, 88f to 12f), turn)
/** Stones on their way: my flick has just struck one of theirs, which is going over the top edge, and mine slides on. */
private fun flying() = Board.of(listOf(30f to 66f, 58f to 48f, 78f to 84f), listOf(22f to 30f, 47f to 18f, 70f to 34f, 60f to 10f)).apply { flick(1, 6f, -150f); repeat(46) { step() } }

@Preview(name = "start", widthDp = 360, heightDp = 760) @Composable private fun Start() = Screen({ Board() })
@Preview(name = "aiming", widthDp = 360, heightDp = 760) @Composable private fun Aiming() = Screen({ Board() }, "1;2;1;0;0", pull = Triple(2, 4f, 17f))
@Preview(name = "theirs", widthDp = 360, heightDp = 760) @Composable private fun Theirs() = Screen({ middle(THEM) }, "1;3;2;1;0")
@Preview(name = "flying", widthDp = 360, heightDp = 760) @Composable private fun Flying() = Screen(::flying, "1;3;2;1;0")
@Preview(name = "won", widthDp = 360, heightDp = 760) @Composable private fun Won() = Screen({ Board.of(listOf(30f to 66f, 58f to 30f), emptyList()) }, "1;4;3;1;0")
@Preview(name = "lost", widthDp = 360, heightDp = 760) @Composable private fun Lost() = Screen({ Board.of(emptyList(), listOf(22f to 30f, 47f to 70f, 70f to 34f)) }, "1;2;3;2;1")
@Preview(name = "rules", widthDp = 360, heightDp = 760) @Composable private fun Rules() = Screen({ middle() }, "1;3;2;1;0", open = "rules")
@Preview(name = "new", widthDp = 360, heightDp = 760) @Composable private fun New() = Screen({ middle() }, "1;3;2;1;0", open = "new")
@Preview(name = "wide", widthDp = 800, heightDp = 380) @Composable private fun Wide() = Screen({ middle() }, "1;3;2;1;0", pull = Triple(1, -6f, 14f))
@Preview(name = "small", widthDp = 320, heightDp = 480) @Composable private fun Small() = Screen({ middle() }, "1;1;0;2;0")
