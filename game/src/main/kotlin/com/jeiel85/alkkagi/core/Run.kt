package com.jeiel85.alkkagi.core

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class Phase { /** The player may flick. */ AIM, ROLL, /** The things have their turn. */ THEIRS, WON, LOST }

/** A run: desk after desk, until no stone is left. Everything that happens is put into `events`. */
class Run(seed: Int, private val gear: IntArray = IntArray(Gear.entries.size), stone: Stone = Stone.GO, val tricks: IntArray = IntArray(Trick.entries.size)) {
    private val dice = Random(seed)
    var desk = 1; private set
    var phase = Phase.AIM; private set
    lateinit var world: World; private set
    /** Stones that are not on the desk. */
    var pouch = Rules.STONES + gear[Gear.POUCH.ordinal]; private set
    var gauge = 0; private set
    var score = 0; private set
    var flicks = 0; private set
    /** Fallen in this flick so far. */
    var combo = 0; private set
    var bestCombo = 0; private set
    /** How many of each kind have fallen in this run. */
    val felled = IntArray(Kind.entries.size)
    val events = ArrayList<Event>()
    private var backs = 0
    /** As many stones as come back one by one. */
    private val whole = pouch
    private var banging = false
    /** Which of the desks of this place it is. */
    private var spot = 0
    private var free = false
    /** How many must fall at once for another flick: one more each time in a row. */
    var need = 2; private set
    private val queue = ArrayDeque<Piece>()
    private var pause = 0f
    private var owed = 0f

    init { stone.trick?.let { tricks[it.ordinal]++ }; begin() }

    operator fun get(t: Trick) = tricks[t.ordinal]
    val place get() = Rules.place(desk)
    val lap get() = Rules.lap(desk)
    val full get() = Rules.full(this[Trick.FIST], gear[Gear.FIST.ordinal])
    val ready get() = gauge >= full
    /** Every stone there still is. */
    val stones get() = pouch + world.stones.size
    /** The hardest flick. */
    val power get() = Rules.POWER * (1 + .05f * gear[Gear.THUMB.ordinal] + .13f * this[Trick.THUMB])
    val lost get() = phase == Phase.LOST

    /** Lays the desk. */
    private fun begin() {
        val desks = Desk.all.getValue(place); val t = (desk - 1) % Rules.DESKS; spot = if (Rules.boss(desk) || t == 0) 0 else dice.nextInt(desks.size); world = World(desks[spot], tricks)
        backs = this[Trick.CLIMB]; need = 2; free = this[Trick.AGAIN] > 0; flicks = 0; combo = 0; queue.clear()
        val kinds = Kind.entries.filter { it.place == place && !it.boss && it != Kind.CLOVE }
        if (Rules.boss(desk)) { val b = Kind.entries.first { it.place == place && it.boss }; world.thing(b, 5f, 9.6f, desk) }
        // The first desks of a place show what it has, one kind after the other.
        val known = kinds.take(min(kinds.size, 2 + t)); repeat(Rules.count(desk)) { i -> val k = if (i == 0 && t in 1..2) known.last() else known[dice.nextInt(known.size)]; if (k == Kind.PEBBLE) repeat(2) { lay(k) } else lay(k) }
        world.things.forEachIndexed { i, p -> p.wait = (if (desk > 20) 1 else if (desk > 10) 1 + i % 2 else p.kind!!.every + if (p.kind.boss) 0 else i % 2) + this[Trick.FREEZE] }
        deal(false); phase = Phase.AIM
    }
    /** Finds room for a thing: often close to another, so that one may push the next. */
    private fun lay(k: Kind) {
        if (world.things.size >= Rules.CROWD) return
        repeat(80) { n ->
            val near = world.things.filter { !it.kind!!.boss }.randomOrNull(dice); val x: Float; val y: Float
            if (near != null && n < 40 && dice.nextFloat() < .5f) { val a = dice.nextFloat() * 2 * PI.toFloat(); val d = near.r + k.r + .12f + dice.nextFloat() * .5f; x = near.x + cos(a) * d; y = near.y + sin(a) * d } else { x = .8f + dice.nextFloat() * 8.4f; y = 5.4f + dice.nextFloat() * 6.8f }
            if (y > 5f && room(x, y, k.r, .3f)) { world.thing(k, x, y, desk).turn = dice.nextFloat() * 360f; return }
        }
    }
    private fun room(x: Float, y: Float, r: Float, edge: Float) = world.desk.inside(x, y) > r + edge && world.pieces.none { hypot(it.x - x, it.y - y) < it.r + r + .08f } && world.desk.blocks.none { hypot(it[0] - x, it[1] - y) < it[2] + r + .1f }
    /** Puts stones from the pouch on the desk. */
    private fun deal(tell: Boolean) {
        while (pouch > 0 && world.stones.size < Rules.LAID) {
            val at = HOMES.firstOrNull { (x, y) -> room(x, y, .56f, .25f) } ?: (0 until 200).map { .8f + dice.nextFloat() * 8.4f to .9f + dice.nextFloat() * 5f }.firstOrNull { (x, y) -> room(x, y, .56f, .1f) } ?: return
            pouch--; val p = world.stone(at.first, at.second); if (tell) events += Event.Came(p)
        }
    }

    /** Flicks a stone; the speed is held to what the thumb can do. */
    fun flick(p: Piece, vx: Float, vy: Float): Boolean {
        if (phase != Phase.AIM || p !in world.pieces || !p.mine) return false; val s = hypot(vx, vy); if (s < 1.5f) return false; val k = min(1f, power / s)
        flicks++; combo = 0; banging = false; world.fallen.clear(); world.flick(p, vx * k, vy * k); phase = Phase.ROLL; return true
    }
    /** The fist on the desk. It takes no turn. */
    fun bang(): Boolean { if (phase != Phase.AIM || !ready) return false; gauge = 0; combo = 0; banging = true; world.fallen.clear(); world.hits = 0; world.bang(7.5f + 1.6f * this[Trick.FIST]); phase = Phase.ROLL; return true }

    fun step(dt: Float) {
        if (phase != Phase.ROLL && phase != Phase.THEIRS) return
        owed += dt; var n = 0
        while (owed >= World.DT && n++ < 60) { owed -= World.DT; world.step(); count(); if (phase == Phase.THEIRS) turn(World.DT); if (phase == Phase.ROLL && world.still) { after(); return }; if (phase != Phase.ROLL && phase != Phase.THEIRS) return }
        if (n >= 60) owed = 0f
    }
    private fun count() {
        if (world.events.isNotEmpty()) { events += world.events; world.events.clear() }
        if (world.fallen.isEmpty()) { if (phase == Phase.ROLL && !banging && world.hits > 0) { gauge = min(full, gauge + world.hits); world.hits = 0 }; return }
        for (p in world.fallen) if (p.mine) { val back = backs > 0; if (back) { backs--; pouch++ }; events += Event.Fell(p, 0, 0); if (back) events += Event.Back(backs) }
            else { val k = p.kind!!; felled[k.ordinal]++; val own = phase == Phase.ROLL; if (own) { combo++; bestCombo = maxOf(bestCombo, combo) }; val gain = if (own) k.worth * combo else k.worth / 2; score += gain; events += Event.Fell(p, if (own) combo else 0, gain) }
        world.fallen.clear()
    }
    /** All lies still after a flick. */
    private fun after() {
        if (over()) return
        if (banging || combo >= need || free) { if (!banging) { events += Event.Again(combo); if (combo >= need) need++ else free = false }; deal(true); phase = Phase.AIM; return }
        world.ours = false; phase = Phase.THEIRS; pause = .35f; queue.clear(); events += Event.Theirs
        for (p in world.things) { p.wait--; if (p.wait <= 0) queue += p }
    }
    private fun turn(dt: Float) {
        pause -= dt; if (pause > 0f) return
        val p = queue.removeFirstOrNull(); if (p == null) { if (!world.still) return; if (over()) return; deal(true); phase = Phase.AIM; need = 2; events += Event.Mine; return }
        if (p !in world.pieces) return; act(p); pause = .5f
    }
    private fun act(p: Piece) {
        val k = p.kind!!; p.wait = (k.every - if (desk > 10) 1 else 0).coerceAtLeast(1); val near = world.stones.minByOrNull { hypot(it.x - p.x, it.y - p.y) } ?: return; events += Event.Act(p)
        when (k.way) {
            Way.CHARGE -> { val a = atan2(near.y - p.y, near.x - p.x) + (dice.nextFloat() + dice.nextFloat() - 1) * .16f; val far = (hypot(near.x - p.x, near.y - p.y) - near.r - p.r).coerceAtLeast(0f); val hit = k.push * Rules.fury(desk); val v = min(World.FAST, sqrt(hit * hit + 2 * World.GRIP * p.hold * far)); p.vx = cos(a) * v; p.vy = sin(a) * v; p.spin = 200f }
            Way.RING -> for (s in world.stones) { val d = hypot(s.x - p.x, s.y - p.y).coerceAtLeast(.1f); val v = k.push * Rules.fury(desk) * (1.2f - .06f * d); s.vx += (s.x - p.x) / d * v; s.vy += (s.y - p.y) / d * v }
            Way.PULL -> for (s in world.stones) { val d = hypot(s.x - p.x, s.y - p.y).coerceAtLeast(.1f); val v = sqrt(2 * World.GRIP * s.hold * d * .45f); s.vx -= (s.x - p.x) / d * v; s.vy -= (s.y - p.y) / d * v }
            Way.CALL -> { repeat(2) { lay(Kind.NUT) }; world.things.filter { it.kind == Kind.NUT && it.wait <= 0 }.forEach { it.wait = 2; events += Event.Came(it) } }
        }
    }
    /** Whether the desk is won or the run lost. */
    private fun over(): Boolean {
        if (world.things.isEmpty()) { val quick = (Rules.count(desk) + 2 - flicks).coerceAtLeast(0) * 10; val gain = 10 * desk + quick; score += gain; pouch += world.stones.size; world.pieces.removeAll { it.mine }; if (pouch < whole) pouch++; phase = Phase.WON; events += Event.Won(gain, flicks); return true }
        if (stones == 0) { phase = Phase.LOST; events += Event.Lost; return true }
        return false
    }

    /** Whether something is on its way: then there is nothing to write down yet. */
    val moving get() = phase == Phase.ROLL || phase == Phase.THEIRS
    /** The run as it stands while everything lies still, as one line: what is left of it when the system closes the game. */
    val line: String get() = (listOf(1, desk, phase.ordinal, spot, pouch, gauge, score, flicks, combo, bestCombo, backs, if (free) 1 else 0, need, world.last) + listOf(gear, tricks, felled).map { it.joinToString(",") } +
        world.pieces.filter { !it.shade }.joinToString("/") { listOf(it.id, it.kind?.ordinal ?: -1, it.wait, it.x, it.y, it.r, it.mass, it.hold, it.turn).joinToString(",") }).joinToString(";")

    /** Three tricks that can still be learned. */
    fun offers(): List<Trick> = Trick.entries.filter { this[it] < it.most }.shuffled(dice).take(3)
    fun add(t: Trick) { if (this[t] < t.most) tricks[t.ordinal]++ }
    /** On to the next desk. */
    fun next() { if (phase == Phase.WON) { desk++; begin() } }
    /** Goes on with new stones on the same desk. */
    fun revive() { if (phase == Phase.LOST) { pouch = Rules.MORE; phase = Phase.AIM; deal(true) } }
    /** Begins at a later desk (for pictures and tests). */
    fun skip(to: Int) { desk = to; begin0() }
    private fun begin0() { pouch += world.stones.size; begin() }

    companion object {
        private val HOMES = listOf(5f to 1.7f, 3.1f to 2.2f, 6.9f to 2.2f, 4f to 3.4f, 6f to 3.4f)
        /** The run that wrote this line; null where the line makes no sense. */
        fun read(line: String): Run? {
            val p = line.split(";"); if (p.size != 18 || p[0] != "1") return null
            fun numbers(l: List<String>): List<Int>? { return l.map { it.toIntOrNull() ?: return null } }
            val n = numbers(p.subList(1, 14)) ?: return null; val phase = Phase.entries.getOrNull(n[1])?.takeIf { it != Phase.ROLL && it != Phase.THEIRS } ?: return null
            if (n[0] !in 1..500 || n.drop(1).any { it < 0 } || n[3] > 60 || n[10] > 1 || n[11] !in 2..60) return null; val desks = Desk.all.getValue(Rules.place(n[0])); val under = desks.getOrNull(n[2]) ?: return null
            val gear = numbers(p[14].split(",")) ?: return null; val tricks = numbers(p[15].split(",")) ?: return null; val felled = numbers(p[16].split(",")) ?: return null
            if (gear.size != Gear.entries.size || Gear.entries.any { gear[it.ordinal] !in 0..it.most } || tricks.size != Trick.entries.size || Trick.entries.any { tricks[it.ordinal] !in 0..it.most + 1 } || felled.size != Kind.entries.size || felled.any { it < 0 }) return null
            val all = (if (p[17].isEmpty()) emptyList() else p[17].split("/")).map { t ->
                val w = t.split(","); if (w.size != 9) return null; val i = numbers(w.subList(0, 3)) ?: return null; val f = w.subList(3, 9).map { it.toFloatOrNull()?.takeIf { v -> v.isFinite() } ?: return null }
                if (i[0] !in 1 until n[12] || i[1] !in -1 until Kind.entries.size || i[2] !in -9..99 || under.inside(f[0], f[1]) < 0f || f[2] !in .2f..3f || f[3] !in .05f..999f || f[4] !in .01f..9f) return null
                Piece(i[0], Kind.entries.getOrNull(i[1]), f[0], f[1], f[2], f[3], f[4]).also { it.wait = i[2]; it.turn = f[5] } }
            val mine = all.count { it.mine }; if (all.distinctBy { it.id }.size != all.size || all.size > 99 || when (phase) { Phase.AIM -> mine + n[3] == 0 || mine == all.size; Phase.WON -> all.isNotEmpty(); else -> mine + n[3] > 0 || all.isEmpty() }) return null
            // (Dice of its own from here on, the same every time this line is read.)
            val r = Run(line.hashCode(), gear.toIntArray(), Stone.GO, IntArray(Trick.entries.size)); tricks.forEachIndexed { i, v -> r.tricks[i] = v }; felled.forEachIndexed { i, v -> r.felled[i] = v }
            r.desk = n[0]; r.phase = phase; r.spot = n[2]; r.pouch = n[3]; r.gauge = minOf(n[4], r.full); r.score = n[5]; r.flicks = n[6]; r.combo = n[7]; r.bestCombo = n[8]; r.backs = n[9]; r.free = n[10] == 1; r.need = n[11]
            r.world = World(under, r.tricks).also { it.back(all, n[12]) }; r.events.clear(); return r
        }
    }
}
