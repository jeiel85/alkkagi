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
    fun play(run: Run, most: Int = 60, see: (Event) -> Unit = {}): Int {
        var n = 0
        while (!run.lost && run.desk <= most && n++ < 4000) {
            when (run.phase) { Phase.AIM -> if (run.ready && bot != Bot.MASH) run.bang() else { val s = shot(run); if (s == null || !run.flick(s.stone, s.vx, s.vy)) return run.desk - 1 }; Phase.WON -> { run.offers().firstOrNull()?.let(run::add); run.next() }; else -> { var k = 0; while ((run.phase == Phase.ROLL || run.phase == Phase.THEIRS) && k++ < 2000) run.step(1f / 60) } }
            run.events.forEach(see); run.events.clear()
        }
        return run.desk - 1
    }
    private companion object { val POWERS = floatArrayOf(.55f, .78f, 1f) }
}

/** One who plays run after run and tries for the goals. `then` is told after each: the run, the goals and the minutes gone by. */
fun career(bot: Bot, seed: Int, runs: Int, then: (Int, Goals, Double) -> Unit) { val goals = Goals(); val save = Save(); var t = 0.0; repeat(runs) { t += one(bot, seed * 1009 + it, goals, save) / 60; goals.fresh.clear(); then(it, goals, t) } }
/** How many are done after each run, the minutes, and for how many runs each goal stood open. */
fun pace(runs: Int, who: Int = 5, bots: List<Pair<Bot, Int>> = listOf(Bot.MASH to runs, Bot.CASUAL to runs, Bot.SKILLED to runs / 4)) {
    for ((bot, many) in bots) {
        val done = Array(many) { IntArray(who) }; val min = DoubleArray(many); val open = IntArray(Goal.entries.size)
        (0 until who).toList().parallelStream().forEach { w -> val seen = IntArray(Goal.entries.size); career(bot, w + 1, many) { n, g, t -> done[n][w] = g.finished; synchronized(min) { min[n] += t / who }; for (i in 0 until Goals.OPEN) g[i]?.let { seen[it.ordinal]++ } }; synchronized(open) { seen.forEachIndexed { i, v -> open[i] += v } } }
        println("$bot, goals done after a run: " + done.indices.filter { it < 5 || it % 5 == 4 }.joinToString("  ") { "${it + 1}: ${done[it].sorted()[who / 2]} (%.0f min)".format(min[it]) }); println("   runs each stood open: " + Goal.entries.joinToString(" ") { "$it %.1f".format(open[it.ordinal].toFloat() / who) })
    }
}
/** One run of a bot that also tries for the goals; about how many seconds a person takes for it. */
private fun one(bot: Bot, seed: Int, goals: Goals, save: Save): Double {
    goals.begin(); val run = Run(seed); var flicks = 0; val watch = Watch(goals, run) { Kind.entries.count { save.felled[it.ordinal] + run.felled[it.ordinal] > 0 } }
    val won = Player(bot, seed).play(run, 21) { if (it is Event.Theirs || it is Event.Again || it is Event.Won) flicks++; watch.see(it) }; for (k in Kind.entries) save.fell(k, run.felled[k.ordinal]); save.note(run.score, won); return 12 + flicks * 6.0 + won * 6
}

/** ./gradlew :game:balance -Pruns=12 */
fun main(args: Array<String>) {
    val runs = args.firstOrNull()?.toInt() ?: 12
    for (b in listOf(Bot.MASH, Bot.CASUAL)) { val p = (1..40).toList().parallelStream().map { val r = Run(it * 31); Pair(Player(b, it).play(r, 30), r.score) }.toList(); println("$b: desks ${p.map { it.first }.sorted().let { "${it[10]} ${it[20]} ${it[30]}" }}, score ${p.map { it.second }.sorted()[20]}") }
    pace(runs, 3, listOf(Bot.MASH to runs, Bot.CASUAL to runs, Bot.SKILLED to runs / 4))
}
