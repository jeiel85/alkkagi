package com.jeiel85.alkkagi.core

import kotlin.math.max
import kotlin.math.min

/** How a goal is counted: over all runs, anew in every run, or as the most there was at a time. */
enum class Sort { ALL, RUN, ONCE }

/** Things to try, the easy ones first. Later ones ask for what one would not do by oneself. */
enum class Goal(val sort: Sort, val need: Int, val pay: Int) {
    /** Things that fell in one's own turn. */ FELL_8(Sort.ALL, 8, 20), COMBO_2(Sort.ONCE, 2, 20), /** Desks cleared. */ DESK_1(Sort.RUN, 1, 20),
    /** Another flick earned. */ AGAIN_3(Sort.ALL, 3, 25), /** The fist on the desk. */ BANG_1(Sort.ALL, 1, 25), DESK_2(Sort.RUN, 2, 25),
    ERASER_6(Sort.ALL, 6, 30), /** Desks cleared without losing a stone. */ SAFE_1(Sort.ALL, 1, 30), COMBO_3(Sort.ONCE, 3, 30),
    DESK_4(Sort.RUN, 4, 40), /** Desks cleared in a few flicks. */ QUICK_1(Sort.ALL, 1, 40), FELL_80(Sort.ALL, 80, 40),
    /** Bosses. */ BOSS_1(Sort.ALL, 1, 50), /** Fallen by one blow of the fist. */ BANG_2(Sort.ONCE, 2, 50), /** Things of the kitchen. */ TOMATO_6(Sort.ALL, 6, 50),
    SAFE_3(Sort.RUN, 3, 60), DESK_7(Sort.RUN, 7, 60), /** Flicks earned in a row. */ ROW_2(Sort.ONCE, 2, 60),
    COMBO_4(Sort.ONCE, 4, 70), /** Garlic that fell apart. */ GARLIC_4(Sort.ALL, 4, 70), SCORE_1500(Sort.RUN, 1500, 70),
    DESK_10(Sort.RUN, 10, 80), /** Kinds of things that fell so far. */ KINDS_12(Sort.ONCE, 12, 80), QUICK_3(Sort.RUN, 3, 90),
    ROW_3(Sort.ONCE, 3, 90), COMBO_5(Sort.ONCE, 5, 100), /** Batteries. */ BATTERY_4(Sort.ALL, 4, 100), DESK_14(Sort.RUN, 14, 120),
    SCORE_6000(Sort.RUN, 6000, 120), DESK_20(Sort.RUN, 20, 180)
}

/** Three goals at a time. What is done stays in its place until the next run begins (or `turn`). It is written as one line: `1;done (0 or 1),…;the open ones (-1: none left);how far each is (-1: no more in this run)`. */
class Goals(line: String = "") {
    private val done = IntArray(Goal.entries.size)
    private val open = IntArray(OPEN) { it }
    private val count = IntArray(OPEN)
    /** Done since this was last looked at. */
    val fresh = ArrayDeque<Goal>()

    init {
        val p = line.split(";")
        fun numbers(s: String, n: Int, within: IntRange) = s.split(",").map { it.toIntOrNull() ?: -9 }.takeIf { it.size == n && it.all { v -> v in within } }
        if (p.size == 4 && p[0] == "1") {
            val d = numbers(p[1], done.size, 0..1); val o = numbers(p[2], OPEN, -1 until done.size); val c = numbers(p[3], OPEN, -1..Int.MAX_VALUE)
            // (All or nothing: a line that makes no sense is not half believed.)
            if (d != null && o != null && c != null && o.filter { it >= 0 }.let { it.toSet().size == it.size }) { d.forEachIndexed { i, v -> done[i] = v }; o.forEachIndexed { i, v -> open[i] = v }; 
                // (What is asked for may have been more when this was written: one that is still open is never further than just before its end.)
                c.forEachIndexed { i, v -> count[i] = if (o[i] >= 0 && d[o[i]] == 0) min(v, Goal.entries[o[i]].need - 1) else v }; if (o.any { it < 0 }) turn() }
        }
    }
    val line get() = "1;${done.joinToString(",")};${open.joinToString(",")};${count.joinToString(",")}"
    operator fun get(slot: Int): Goal? = open[slot].takeIf { it >= 0 }?.let { Goal.entries[it] }
    /** How far the one in this place is; -1: no more in this run. */
    fun far(slot: Int) = count[slot]
    fun has(g: Goal) = done[g.ordinal] == 1
    val finished get() = done.sum()
    val all get() = finished == done.size

    private fun set(g: Goal, to: (Int) -> Int) {
        val i = open.indexOf(g.ordinal); if (i < 0 || has(g) || count[i] < 0) return
        count[i] = to(count[i]).coerceAtMost(g.need); if (count[i] >= g.need) { done[g.ordinal] = 1; fresh += g }
    }
    fun add(g: Goal, n: Int = 1) = set(g) { it + n }
    fun top(g: Goal, n: Int) = set(g) { max(it, n) }
    /** It cannot be done in this run any more. */
    fun fail(g: Goal) { val i = open.indexOf(g.ordinal); if (i >= 0 && !has(g)) count[i] = -1 }
    /** A run begins. */
    fun begin() { turn(); for (i in open.indices) if (this[i]?.sort == Sort.RUN) count[i] = 0 }
    /** The next ones take the place of those that are done. Says which places changed. */
    fun turn(): List<Int> = open.indices.filter { i -> open[i] < 0 || done[open[i]] == 1 }.filter { i -> val was = open[i]; open[i] = done.indices.firstOrNull { done[it] == 0 && it !in open } ?: -1; count[i] = 0; open[i] != was }
    /** Lets one be, without its coins. */
    fun skip(slot: Int) { val g = this[slot] ?: return; done[g.ordinal] = 1; turn() }
    fun wipe() { done.fill(0); count.fill(0); for (i in open.indices) open[i] = i; fresh.clear() }
    companion object { const val OPEN = 3 }
}

/** Looks on while a run goes on, and counts what the goals ask for. `kinds`: how many kinds of things have fallen so far, in all runs. */
class Watch(private val goals: Goals, private val run: Run, private val kinds: () -> Int) {
    /** A stone was lost on this desk. */
    private var spoilt = false
    private var row = 0
    /** The flick after which the fist came down. */
    private var banged = -1
    fun see(e: Event) {
        when (e) {
            is Event.Fell -> if (e.p.mine) spoilt = true else if (e.combo > 0) {
                goals.add(Goal.FELL_8); goals.add(Goal.FELL_80); for (g in listOf(Goal.COMBO_2, Goal.COMBO_3, Goal.COMBO_4, Goal.COMBO_5)) goals.top(g, e.combo); if (banged == run.flicks) goals.top(Goal.BANG_2, e.combo)
                if (e.p.kind == Kind.ERASER) goals.add(Goal.ERASER_6); if (e.p.kind == Kind.TOMATO) goals.add(Goal.TOMATO_6); if (e.p.kind == Kind.BATTERY) goals.add(Goal.BATTERY_4); goals.top(Goal.KINDS_12, kinds())
            }
            is Event.Split -> goals.add(Goal.GARLIC_4)
            is Event.Again -> if (e.combo > 1) { row++; goals.add(Goal.AGAIN_3); goals.top(Goal.ROW_2, row); goals.top(Goal.ROW_3, row) }
            is Event.Theirs -> row = 0
            is Event.Banged -> { banged = run.flicks; goals.add(Goal.BANG_1) }
            is Event.Won -> {
                for (g in listOf(Goal.DESK_1, Goal.DESK_2, Goal.DESK_4, Goal.DESK_7, Goal.DESK_10, Goal.DESK_14, Goal.DESK_20)) goals.top(g, run.desk); if (Rules.boss(run.desk)) goals.add(Goal.BOSS_1)
                if (!spoilt) { goals.add(Goal.SAFE_1); goals.add(Goal.SAFE_3) }; if (e.flicks <= FEW) { goals.add(Goal.QUICK_1); goals.add(Goal.QUICK_3) }; scored(); spoilt = false; row = 0; banged = -1
            }
            is Event.Lost -> scored()
            else -> Unit
        }
    }
    private fun scored() { goals.top(Goal.SCORE_1500, run.score); goals.top(Goal.SCORE_6000, run.score) }
    companion object { /** So many flicks are few for a desk. */ const val FEW = 3 }
}
