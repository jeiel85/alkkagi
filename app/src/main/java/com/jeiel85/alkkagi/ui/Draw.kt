package com.jeiel85.alkkagi.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.jeiel85.alkkagi.core.Board
import com.jeiel85.alkkagi.core.DRAG
import com.jeiel85.alkkagi.core.FASTEST
import com.jeiel85.alkkagi.core.ME
import com.jeiel85.alkkagi.core.RADIUS
import com.jeiel85.alkkagi.core.SIDE
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** The cloth of the table, the letters, and the panels that lie over the table. */
val FELT = Color(0xFF2B5F48)
val CREAM = Color(0xFFF4EBD8)
val PANEL = Color(0xFF1D4433)

class Art(val board: ImageBitmap, val black: ImageBitmap, val white: ImageBitmap)

/** Where the board lies on the canvas: its left and top, and how many dots a mark is. */
class View(val left: Float, val top: Float, val mark: Float) {
    fun x(marks: Float) = left + marks * mark
    fun y(marks: Float) = top + marks * mark
}

/** How fast a stone leaves for how far it was pulled back (marks a second for each mark): pulled back 30 marks it goes as fast as a stone can. */
const val POWER = FASTEST / 30f

fun DrawScope.picture(image: ImageBitmap, middle: Offset, width: Float, alpha: Float = 1f) {
    val w = width; val h = width * image.height / image.width
    drawImage(image, dstOffset = IntOffset((middle.x - w / 2).roundToInt(), (middle.y - h / 2).roundToInt()), dstSize = IntSize(w.roundToInt(), h.roundToInt()), alpha = alpha)
}

/**
 * The table: the board with its shadow, the stones that have left it (fading as they slow on the cloth), the stones on it, and over them the line of a flick about to be made:
 * `pulled` is the stone and how far, in marks, it is pulled back from where it stands (a finger's pull, or the computer's flick shown before it is made).
 */
fun DrawScope.table(board: Board, art: Art, v: View, pulled: Triple<Int, Float, Float>?) {
    val side = SIDE * v.mark; val r = RADIUS * v.mark
    drawRoundRect(Color.Black.copy(alpha = .28f), Offset(v.left - r * .1f, v.top + r * .35f), Size(side + r * .2f, side + r * .1f), CornerRadius(r * .5f))
    drawImage(art.board, dstOffset = IntOffset(v.left.roundToInt(), v.top.roundToInt()), dstSize = IntSize(side.roundToInt(), side.roundToInt()))
    drawRect(Color(0xFF7A4E22), Offset(v.left, v.top), Size(side, side), style = Stroke(v.mark * .5f))
    for (pass in 0..1) for (s in board.stones) {
        if (s.out != (pass == 0)) continue
        val at = Offset(v.x(s.x), v.y(s.y)); val image = if (s.side == ME) art.black else art.white
        if (s.out) { val seen = (s.speed / 55f).coerceIn(0f, 1f); if (seen > 0f) picture(image, at, r * 1.9f, seen); continue }
        drawCircle(Color.Black.copy(alpha = .3f), r * 1.02f, at + Offset(r * .16f, r * .3f))
        picture(image, at, r * 2.06f)
    }
    val (i, px, py) = pulled ?: return
    val s = board.stones.getOrNull(i) ?: return; if (s.out) return
    val pull = sqrt(px * px + py * py); if (pull < .5f) return
    val at = Offset(v.x(s.x), v.y(s.y)); val ux = -px / pull; val uy = -py / pull
    // The pull: a band back to the finger, and a ring round the stone that is wider the harder the flick.
    val speed = (pull * POWER).coerceAtMost(FASTEST); val strength = speed / FASTEST
    drawLine(CREAM.copy(alpha = .55f), at, Offset(v.x(s.x + px), v.y(s.y + py)), v.mark * .7f)
    drawCircle(CREAM.copy(alpha = .9f), r * (1.15f + .35f * strength), at, style = Stroke(v.mark * (.5f + .5f * strength)))
    // The way it would go: dots to where it would stop if it met nothing, or to the edge of the board if it would go over it.
    val far = speed * speed / (2 * DRAG); var d = RADIUS + 2f
    while (d < far) {
        val x = s.x + ux * d; val y = s.y + uy * d; if (x < 0f || x > SIDE || y < 0f || y > SIDE) break
        drawCircle(CREAM.copy(alpha = .85f * (1f - d / far * .6f)), v.mark * .6f, Offset(v.x(x), v.y(y))); d += 3f
    }
    val ex = s.x + ux * far; val ey = s.y + uy * far
    if (ex in 0f..SIDE && ey in 0f..SIDE) drawCircle(CREAM.copy(alpha = .7f), r, Offset(v.x(ex), v.y(ey)), style = Stroke(v.mark * .4f))
}
