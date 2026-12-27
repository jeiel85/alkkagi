package com.jeiel85.alkkagi.core

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/** Players by whom the game is measured (see RulesTest) and shown (see Desktop.kt). */
enum class Bot { /** Flicks at anything, somehow. */ MASH, /** Aims at what is nearest to the edge, roughly. */ CASUAL, /** Thinks some flicks through and takes the best. */ SKILLED }
class Shot(val stone: Piece, val vx: Float, val vy: Float)

class Player(private val bot: Bot, seed: Int, private val care: Int = 3) {
    private val dice = Random(seed)
    private fun wobble() = dice.nextFloat() + dice.nextFloat() - 1
    fun shot(run: Run): Shot? {
        val w = run.world; val mine = w.stones; val theirs = w.things; if (mine.isEmpty() || theirs.isEmpty()) return null; val v = run.power
        fun to(s: Piece, x: Float, y: Float, off: Float, p: Float): Shot { val a = atan2(y - s.y, x - s.x) + off; return Shot(s, cos(a) * v * p, sin(a) * v * p) }
        when (bot) {
            Bot.MASH -> { val t = theirs.random(dice); return to(mine.random(dice), t.x, t.y, wobble() * .5f, .5f + .5f * dice.nextFloat()) }
            Bot.CASUAL -> { val t = theirs.minBy { w.desk.inside(it.x, it.y) + dice.nextFloat() }; val s = mine.minBy { hypot(it.x - t.x, it.y - t.y) }; return to(s, t.x, t.y, wobble() * .12f, .72f + .26f * dice.nextFloat()) }
            Bot.SKILLED -> {
                var best: Shot? = null; var top = -999f
                for (s in mine) for (t in theirs) for (o in -(care / 2)..(care / 2)) for (p in POWERS) {
                    val d = hypot(t.x - s.x, t.y - s.y); val off = o * (t.r + s.r) * .5f / max(.5f, d); val shot = to(s, t.x, t.y, off, p); val c = w.copy(); c.flick(c.pieces.first { it.id == s.id }, shot.vx, shot.vy); c.settle()
                    val won = c.fallen.count { !it.mine }; val gone = c.fallen.count { it.mine }; var worth = won * 10f + (if (won >= 2) 7f else 0f) - gone * 11f + (if (c.things.isEmpty()) 12f else 0f)
                    for (q in c.things) worth += .8f / (.25f + max(0f, c.desk.inside(q.x, q.y))); for (q in c.stones) worth -= .5f / (.3f + max(0f, c.desk.inside(q.x, q.y))); if (worth > top) { top = worth; best = shot }
                }
                val b = best!!; val a = atan2(b.vy, b.vx) + wobble() * .03f; val s = hypot(b.vx, b.vy); return Shot(b.stone, cos(a) * s, sin(a) * s)
            }
        }
    }
    /** Plays a run to its end, learning whatever is offered first. Says how many desks were won. */
    fun play(run: Run, most: Int = 60): Int {
        var n = 0
        while (!run.lost && run.desk <= most && n++ < 4000) {
            when (run.phase) { Phase.AIM -> if (run.ready && bot != Bot.MASH) run.bang() else { val s = shot(run); if (s == null || !run.flick(s.stone, s.vx, s.vy)) return run.desk - 1 }; Phase.WON -> { run.offers().firstOrNull()?.let(run::add); run.next() }; else -> { var k = 0; while ((run.phase == Phase.ROLL || run.phase == Phase.THEIRS) && k++ < 2000) run.step(1f / 60) } }
            run.events.clear()
        }
        return run.desk - 1
    }
    private companion object { val POWERS = floatArrayOf(.55f, .78f, 1f) }
}
