package com.jeiel85.alkkagi.core

import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/*
 * Alkkagi: two sides take turns flicking one of their stones across a square board, to knock the other side's stones off it.
 * A stone that leaves the board is out of the game, whoever flicked. A side with no stone left on the board has lost.
 * Lengths are in marks: the board is SIDE marks each way and (0,0) is its top left corner. My stones start near the bottom (large y), theirs near the top.
 * Time goes in ticks of TICK seconds, and nothing is left to chance, so that the same flicks always end the same way.
 */
const val SIDE = 100f
const val RADIUS = 4.6f
const val TICK = 1f / 120
/** The fastest and the slowest a stone can be flicked (marks a second); how much speed it loses each second sliding on the wood; how much of their closing speed two stones keep when they meet. */
const val FASTEST = 170f
const val SLOWEST = 10f
const val DRAG = 85f
const val BOUNCE = .92f
const val ME = 0
const val THEM = 1
/** Neither side has a stone left: the last flick took the last of both. */
const val NOBODY = 2
/** How many stones a side begins with. */
const val EACH = 5

class Stone(val side: Int, var x: Float, var y: Float) {
    var vx = 0f
    var vy = 0f
    /** Off the board. It slides a little way on over the table, but touches nothing any more. */
    var out = false
    val speed get() = sqrt(vx * vx + vy * vy)
}

class Board private constructor(val stones: List<Stone>, turn: Int) {
    /** Whose flick comes next. */
    var turn = turn; private set
    /** The hardest meeting of two stones in the last tick (the speed they closed at; 0 if none met), and how many stones left the board in it. */
    var hit = 0f; private set
    var fell = 0; private set
    /** A flick is on its way: when everything has come to rest, the turn passes. */
    private var flying = false

    /** The board as it was written down, or a new one if that is not a board a game can go on from. */
    constructor(saved: String = "") : this(read(saved) ?: fresh(), read(saved)?.let { saved.split(";")[1].toInt() } ?: ME)

    val moving get() = stones.any { it.vx != 0f || it.vy != 0f }
    /** How many stones a side still has on the board. */
    fun left(side: Int) = stones.count { it.side == side && !it.out }
    /** Who has won (ME, THEM, or NOBODY if the last of both went together), once everything is at rest; nothing while the game goes on. */
    val winner: Int? get() {
        if (moving) return null
        val mine = left(ME); val theirs = left(THEM)
        return when { mine == 0 && theirs == 0 -> NOBODY; theirs == 0 -> ME; mine == 0 -> THEM; else -> null }
    }

    /**
     * Sets a stone going. Only while everything is at rest and the game goes on, only a stone on the board of the side whose turn it is,
     * and not fainter than SLOWEST; a flick harder than FASTEST is taken as FASTEST. Gives whether the stone was flicked.
     */
    fun flick(stone: Int, vx: Float, vy: Float): Boolean {
        val s = stones.getOrNull(stone) ?: return false; val speed = sqrt(vx * vx + vy * vy)
        if (moving || winner != null || s.out || s.side != turn || !(speed >= SLOWEST)) return false
        val k = if (speed > FASTEST) FASTEST / speed else 1f
        s.vx = vx * k; s.vy = vy * k; flying = true
        return true
    }

    /** One tick. Gives whether anything is still moving after it. */
    fun step(): Boolean {
        hit = 0f; fell = 0
        if (!moving) return false
        for (s in stones) { s.x += s.vx * TICK; s.y += s.vy * TICK }
        // Stones that have run into each other part again: each keeps what it had across the line between them, and along it they swap, a little being lost.
        for (i in stones.indices) {
            val a = stones[i]; if (a.out) continue
            for (j in i + 1 until stones.size) {
                val b = stones[j]; if (b.out) continue
                val dx = b.x - a.x; val dy = b.y - a.y; val d2 = dx * dx + dy * dy
                if (d2 >= 4 * RADIUS * RADIUS || d2 == 0f) continue
                val d = sqrt(d2); val nx = dx / d; val ny = dy / d; val closing = (a.vx - b.vx) * nx + (a.vy - b.vy) * ny
                if (closing > 0f) {
                    val push = closing * (1 + BOUNCE) / 2
                    a.vx -= push * nx; a.vy -= push * ny; b.vx += push * nx; b.vy += push * ny
                    if (closing > hit) hit = closing
                }
                val apart = (2 * RADIUS - d) / 2; a.x -= nx * apart; a.y -= ny * apart; b.x += nx * apart; b.y += ny * apart
            }
        }
        for (s in stones) {
            // Out once its middle is past the edge. On the cloth of the table it stops soon.
            if (!s.out && (s.x < 0f || s.x > SIDE || s.y < 0f || s.y > SIDE)) { s.out = true; fell++ }
            val v = s.speed; if (v == 0f) continue
            val lose = DRAG * TICK * if (s.out) 4 else 1
            if (v <= lose) { s.vx = 0f; s.vy = 0f } else { val k = (v - lose) / v; s.vx *= k; s.vy *= k }
        }
        val still = !moving
        if (still && flying) { flying = false; if (winner == null) turn = 1 - turn }
        return !still
    }

    /** The same board, to try a flick on without touching this one. */
    fun copy() = Board(stones.map { s -> Stone(s.side, s.x, s.y).also { it.vx = s.vx; it.vy = s.vy; it.out = s.out } }, turn).also { it.flying = flying }

    /** The board as it stands, to be written down: `1;turn;` and each stone's place in hundredths of a mark, or `-` for a stone that is out. Speeds are not kept: it is written at rest. */
    val log get() = "1;$turn;" + stones.joinToString(",") { if (it.out) "-" else "${(it.x * 100).roundToInt()}.${(it.y * 100).roundToInt()}" }

    companion object {
        /** A new game: five stones a side in a shallow zigzag, mine below and theirs above, and my flick first. */
        private fun fresh() = (0 until EACH).map { Stone(ME, 18f + 16f * it, if (it % 2 == 0) 81f else 74f) } + (0 until EACH).map { Stone(THEM, 82f - 16f * it, if (it % 2 == 0) 19f else 26f) }

        /** Stones as written down, or nothing if what is written is not a board a game can go on from: every stone on the board, none in another, a stone left on either side. */
        private fun read(saved: String): List<Stone>? {
            val parts = saved.split(";"); if (parts.size != 3 || parts[0] != "1" || parts[1] !in listOf("0", "1")) return null
            val places = parts[2].split(","); if (places.size != 2 * EACH) return null
            val stones = places.mapIndexed { i, p ->
                val side = if (i < EACH) ME else THEM
                if (p == "-") Stone(side, -50f, -50f).also { it.out = true }
                else {
                    val xy = p.split(".").map { it.toIntOrNull() ?: return null }; if (xy.size != 2 || xy.any { it !in 0..(SIDE * 100).toInt() }) return null
                    Stone(side, xy[0] / 100f, xy[1] / 100f)
                }
            }
            val on = stones.filter { !it.out }
            if (on.none { it.side == ME } || on.none { it.side == THEM }) return null
            for (i in on.indices) for (j in i + 1 until on.size) { val dx = on[i].x - on[j].x; val dy = on[i].y - on[j].y; if (dx * dx + dy * dy < (2 * RADIUS - .1f) * (2 * RADIUS - .1f)) return null }
            return stones
        }

        /** A board set up by hand, for trying things out (the tests and the pictures of the screens): where each side's stones stand, the rest being out. */
        fun of(mine: List<Pair<Float, Float>>, theirs: List<Pair<Float, Float>>, turn: Int = ME): Board {
            fun side(side: Int, at: List<Pair<Float, Float>>) = (0 until EACH).map { i -> at.getOrNull(i)?.let { Stone(side, it.first, it.second) } ?: Stone(side, -50f, -50f).also { it.out = true } }
            return Board(side(ME, mine) + side(THEM, theirs), turn)
        }
    }
}

/** A flick: which stone, and how fast which way. */
class Shot(val stone: Int, val vx: Float, val vy: Float)

/** How good a board is for a side once a flick has been played out on a copy of it. Winning is worth everything; a stone taken a little less than a stone lost. */
private fun worth(board: Board, shot: Shot): Float {
    val side = board.turn; val b = board.copy(); val mine = b.left(side); val theirs = b.left(1 - side)
    if (!b.flick(shot.stone, shot.vx, shot.vy)) return Float.NEGATIVE_INFINITY
    var ticks = 0; while (b.step() && ticks++ < 4000) Unit
    if (b.left(1 - side) == 0) return if (b.left(side) > 0) 1000f else -50f
    if (b.left(side) == 0) return -1000f
    // Stones near an edge are the next to go: theirs there is good, mine there is bad.
    var edge = 0f
    for (s in b.stones) if (!s.out) { val risk = (1f - minOf(s.x, s.y, SIDE - s.x, SIDE - s.y) / 28f).coerceAtLeast(0f); edge += if (s.side == side) -risk else risk }
    return (theirs - b.left(1 - side)) * 10f - (mine - b.left(side)) * 11f + edge * 2f
}

/**
 * The flick a perfect hand would make for the side whose turn it is: each of its stones at each of the other side's, straight at its middle and a little to either side of it,
 * at four speeds, every one played out on a copy of the board; the best is taken (the first found among equals). Nothing if the game is over or stones are moving.
 */
fun best(board: Board): Shot? {
    if (board.moving || board.winner != null) return null
    var top: Shot? = null; var most = Float.NEGATIVE_INFINITY
    for ((i, mine) in board.stones.withIndex()) {
        if (mine.out || mine.side != board.turn) continue
        for (theirs in board.stones) {
            if (theirs.out || theirs.side == board.turn) continue
            val dx = theirs.x - mine.x; val dy = theirs.y - mine.y; val far = sqrt(dx * dx + dy * dy); if (far == 0f) continue
            for (aside in AIMS) {
                // A point beside the other stone's middle, across the line to it.
                val ax = dx - dy / far * aside * RADIUS; val ay = dy + dx / far * aside * RADIUS; val a = sqrt(ax * ax + ay * ay)
                for (speed in SPEEDS) {
                    val shot = Shot(i, ax / a * speed, ay / a * speed); val w = worth(board, shot)
                    if (w > most) { most = w; top = shot }
                }
            }
        }
    }
    return top
}
private val AIMS = floatArrayOf(0f, -.7f, .7f)
private val SPEEDS = floatArrayOf(70f, 100f, 135f, FASTEST)

/** How far a hand of each level (1 the shakiest, LEVELS the steadiest) strays: the usual error of its aim, in degrees, and of its strength, as a part of it. */
const val LEVELS = 5
private val SHAKE = floatArrayOf(7.5f, 5.2f, 3.6f, 2.3f, 1.2f)
private val SLIP = floatArrayOf(.2f, .15f, .1f, .07f, .04f)

/** The flick the computer makes: the best one, made with a hand as unsteady as its level says. */
fun choose(board: Board, level: Int, random: Random): Shot? {
    val shot = best(board) ?: return null; val l = level.coerceIn(1, LEVELS) - 1
    fun bell() = (random.nextFloat() + random.nextFloat() + random.nextFloat() + random.nextFloat() - 2f) * 1.73f  // about a bell curve, one wide
    val turn = bell() * SHAKE[l] * (Math.PI / 180).toFloat(); val k = (1f + bell() * SLIP[l]).coerceIn(.5f, 1.5f)
    val vx = (shot.vx * cos(turn) - shot.vy * sin(turn)) * k; val vy = (shot.vx * sin(turn) + shot.vy * cos(turn)) * k
    // Never so faint that it is no flick at all.
    val speed = sqrt(vx * vx + vy * vy); val up = if (speed < SLOWEST * 1.5f) SLOWEST * 1.5f / speed else 1f
    return Shot(shot.stone, vx * up, vy * up)
}

/** How the games have gone, and how steady the next opponent's hand is: steadier after a game won, shakier after a game lost. */
class Record(saved: String = "") {
    var level = 2; private set
    var won = 0; private set
    var lost = 0; private set
    var drawn = 0; private set
    /** Whether a game was ever played to its end. */
    val any get() = won + lost + drawn > 0

    init {
        val p = saved.split(";").map { it.toIntOrNull() }
        if (p.size == 5 && p[0] == 1 && null !in p && p[1] in 1..LEVELS && p.drop(2).all { it!! in 0..999_999 }) { level = p[1]!!; won = p[2]!!; lost = p[3]!!; drawn = p[4]!! }
    }

    /** A game has ended. */
    fun note(winner: Int) {
        when (winner) { ME -> { won = (won + 1).coerceAtMost(999_999); level = (level + 1).coerceAtMost(LEVELS) }; THEM -> { lost = (lost + 1).coerceAtMost(999_999); level = (level - 1).coerceAtLeast(1) }; else -> drawn = (drawn + 1).coerceAtMost(999_999) }
    }
    val log get() = "1;$level;$won;$lost;$drawn"
}
