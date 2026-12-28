package com.jeiel85.alkkagi.core

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** One thing on the desk. Without a kind it is a stone of the player; a shade is a stone's double, which is gone when it stops. */
class Piece(val id: Int, val kind: Kind?, var x: Float, var y: Float, var r: Float, var mass: Float, var hold: Float, val shade: Boolean = false) {
    var vx = 0f; var vy = 0f
    /** Turns until it acts. */
    var wait = 0
    /** How far it is turned, in degrees (only to be seen). */
    var turn = 0f; var spin = 0f
    /** How often it may still come back from the edge in this flick. */
    var bands = 0
    val mine get() = kind == null
    val speed get() = hypot(vx, vy)
    fun copy() = Piece(id, kind, x, y, r, mass, hold, shade).also { it.vx = vx; it.vy = vy; it.wait = wait; it.turn = turn; it.spin = spin; it.bands = bands }
}

/** What happened, for whoever shows it. */
sealed class Event {
    /** Two things met (one is null: it met something that does not move), so hard. */
    class Hit(val a: Piece, val b: Piece?, val x: Float, val y: Float, val hard: Float) : Event()
    class Fell(val p: Piece, val combo: Int, val gain: Int) : Event()
    /** A stone was thrown back by the rubber band at the edge. */
    class Banded(val p: Piece) : Event()
    class Burst(val x: Float, val y: Float, val mine: Boolean) : Event()
    class Split(val p: Piece) : Event()
    class Zap(val from: Piece, val to: Piece) : Event()
    class Gone(val p: Piece) : Event()
    /** A thing does what it does. */
    class Act(val p: Piece) : Event()
    class Came(val p: Piece) : Event()
    class Again(val combo: Int) : Event()
    class Banged(val power: Float) : Event()
    class Back(val left: Int) : Event()
    object Mine : Event()
    object Theirs : Event()
    class Won(val gain: Int, val flicks: Int) : Event()
    object Lost : Event()
}

/** Everything on one desk, how it slides, meets and falls. Time goes in fixed steps, and nothing here is left to chance: the same flick on a copy ends the same way. */
class World(val desk: Desk, private val tricks: IntArray) {
    val pieces = ArrayList<Piece>()
    val events = ArrayList<Event>()
    private var next = 1
    /** The number the next piece gets. */
    val last get() = next
    /** Puts back on the desk what was written down. */
    fun back(all: List<Piece>, last: Int) { pieces.clear(); pieces += all; next = last }
    /** Whether the stone's first hit of this flick is still to come. */
    var fresh = false
    /** Whether a flick of the player is under way (only then the player's tricks work). */
    var ours = false
    /** Hits since the last flick, for the gauge. */
    var hits = 0
    /** Fallen since they were last counted. */
    val fallen = ArrayList<Piece>()

    fun has(t: Trick) = tricks[t.ordinal]
    fun copy() = World(desk, tricks).also { w -> pieces.forEach { w.pieces += it.copy() }; w.next = next; w.fresh = fresh; w.ours = ours }

    fun stone(x: Float, y: Float, shade: Boolean = false) = Piece(next++, null, x, y, .52f * (1 + .12f * has(Trick.BIG)), (if (shade) .8f else 1f) * (1 + .35f * has(Trick.HEAVY)), 1f - .2f * has(Trick.OIL), shade).also { pieces += it }
    /** (The farther one has come, the heavier things are.) */
    fun thing(k: Kind, x: Float, y: Float, desk: Int = 1) = Piece(next++, k, x, y, k.r, k.mass * Rules.heft(desk), k.hold).also { pieces += it }
    val stones get() = pieces.filter { it.mine && !it.shade }
    val things get() = pieces.filter { !it.mine }
    val still get() = pieces.none { it.vx != 0f || it.vy != 0f }

    fun flick(p: Piece, vx: Float, vy: Float) {
        ours = true; fresh = true; hits = 0; for (q in pieces) if (q.mine) q.bands = has(Trick.BAND)
        p.vx = vx; p.vy = vy; p.spin = (if (vx >= 0) -1 else 1) * p.speed * 22f
        // Doubles of the stone fan out beside it.
        for (i in 0 until has(Trick.TWIN) * 2) { val a = (if (i % 2 == 0) 1 else -1) * (.24f + .2f * (i / 2)); val c = cos(a); val s = sin(a); stone(p.x, p.y, true).also { it.vx = vx * c - vy * s; it.vy = vx * s + vy * c; it.spin = p.spin; it.bands = has(Trick.BAND) } }
    }
    /** Pushes a thing away from a place. */
    private fun shove(q: Piece, x: Float, y: Float, v: Float) { val d = hypot(q.x - x, q.y - y).coerceAtLeast(.01f); q.vx += (q.x - x) / d * v; q.vy += (q.y - y) / d * v; limit(q) }
    private fun limit(q: Piece) { val s = q.speed; if (s > FAST) { q.vx *= FAST / s; q.vy *= FAST / s } }
    fun burst(x: Float, y: Float, wide: Float, power: Float, mine: Boolean) { events += Event.Burst(x, y, mine); for (q in pieces) { if (mine && q.mine) continue; val d = hypot(q.x - x, q.y - y) - q.r; if (d < wide) shove(q, x, y, power * (1 - .6f * max(0f, d) / wide) / (.55f + .45f * q.mass)) } }
    /** The fist on the desk: every thing of theirs jumps away from the middle, or from where it is safe to the nearest edge. */
    fun bang(power: Float) { ours = true; fresh = false; events += Event.Banged(power); for (q in pieces) if (!q.mine) { val e = .05f; val gx = desk.inside(q.x + e, q.y) - desk.inside(q.x - e, q.y); val gy = desk.inside(q.x, q.y + e) - desk.inside(q.x, q.y - e); val l = hypot(gx, gy); val v = power / (.6f + .4f * sqrt(q.mass)); if (l > .001f) { q.vx -= gx / l * v; q.vy -= gy / l * v } else q.vy += v; q.spin += v * 40f; limit(q) } }

    fun step(dt: Float = DT) {
        val n = pieces.size
        for (p in pieces) if (p.vx != 0f || p.vy != 0f) {
            val s = p.speed; val slow = GRIP * p.hold * dt; if (s <= slow) { p.vx = 0f; p.vy = 0f; p.spin = 0f } else { val k = 1 - slow / s; p.vx *= k; p.vy *= k; p.x += p.vx * dt; p.y += p.vy * dt; p.turn += p.spin * dt; p.spin *= 1 - 1.2f * dt }
        }
        var broke: ArrayList<Piece>? = null
        for (i in 0 until n) for (j in i + 1 until n) { val a = pieces[i]; val b = pieces[j]; val hard = meet(a, b); if (hard > 0f && ours) for (q in arrayOf(a, b)) if ((q.kind == Kind.GARLIC && hard > 6f) || (q.kind == Kind.BATTERY && hard > 6.5f)) { if (broke == null) broke = ArrayList(); if (q !in broke) broke += q } }
        for (b in desk.blocks) for (p in pieces) { val dx = p.x - b[0]; val dy = p.y - b[1]; val d = hypot(dx, dy); val over = p.r + b[2] - d; if (over > 0 && d > 0) { val nx = dx / d; val ny = dy / d; p.x += nx * over; p.y += ny * over; val v = p.vx * nx + p.vy * ny; if (v < 0) { p.vx -= 1.75f * v * nx; p.vy -= 1.75f * v * ny; if (-v > .8f) events += Event.Hit(p, null, p.x - nx * p.r, p.y - ny * p.r, -v) } } }
        broke?.forEach { q -> if (pieces.remove(q)) { fallen += q
            if (q.kind == Kind.BATTERY) burst(q.x, q.y, 2.4f, 11f, false)
            else { events += Event.Split(q); val way = kotlin.math.atan2(q.vy, q.vx); fallen -= q; for (k in 0 until 3) { val a = way + (k - 1) * .9f; thing(Kind.CLOVE, q.x + cos(a) * .4f, q.y + sin(a) * .4f).also { it.wait = 2; it.vx = q.vx * .6f + cos(a) * 3f; it.vy = q.vy * .6f + sin(a) * 3f; it.spin = 300f } } } } }
        // Whose middle is past the edge falls.
        val it = pieces.toTypedArray()
        for (p in it) {
            if (p.shade && p.vx == 0f && p.vy == 0f) { pieces -= p; events += Event.Gone(p); continue }
            if (desk.inside(p.x, p.y) >= 0f) continue
            if (p.mine && p.bands > 0) { val e = .05f; val gx = desk.inside(p.x + e, p.y) - desk.inside(p.x - e, p.y); val gy = desk.inside(p.x, p.y + e) - desk.inside(p.x, p.y - e); val l = hypot(gx, gy).coerceAtLeast(.0001f); val v = p.vx * gx / l + p.vy * gy / l; if (v < 0) { p.bands--; p.vx -= 1.95f * v * gx / l; p.vy -= 1.95f * v * gy / l; p.x += gx / l * .08f; p.y += gy / l * .08f; events += Event.Banded(p); continue } }
            pieces -= p; if (!p.shade) fallen += p else events += Event.Gone(p)
            if (ours && !p.mine && has(Trick.SPARK) > 0) { pieces.filter { q -> !q.mine }.sortedBy { q -> hypot(q.x - p.x, q.y - p.y) }.take(has(Trick.SPARK)).forEach { q -> events += Event.Zap(p, q); val e = .05f; val gx = desk.inside(q.x + e, q.y) - desk.inside(q.x - e, q.y); val gy = desk.inside(q.x, q.y + e) - desk.inside(q.x, q.y - e); val l = hypot(gx, gy).coerceAtLeast(.0001f); q.vx -= gx / l * 6f / (.5f + .5f * q.mass); q.vy -= gy / l * 6f / (.5f + .5f * q.mass) } }
        }
    }

    /** Two things that touch part again, and hand on their speed. Says how hard they met (0: not at all). */
    private fun meet(a: Piece, b: Piece): Float {
        val dx = b.x - a.x; val dy = b.y - a.y; val s = a.r + b.r; if (abs(dx) >= s || abs(dy) >= s) return 0f; val d2 = dx * dx + dy * dy; if (d2 >= s * s) return 0f; if (a.mine && b.mine && (a.shade || b.shade)) return 0f
        val d = sqrt(d2).coerceAtLeast(.0001f); val nx = dx / d; val ny = dy / d; val over = s - d; val all = a.mass + b.mass; a.x -= nx * over * b.mass / all; a.y -= ny * over * b.mass / all; b.x += nx * over * a.mass / all; b.y += ny * over * a.mass / all
        val v = (a.vx - b.vx) * nx + (a.vy - b.vy) * ny; if (v <= 0f) return 0f
        val both = !a.mine && !b.mine; var e = .9f; if (ours && both) e += .16f * has(Trick.DOMINO); if (a.kind == Kind.SPRING || b.kind == Kind.SPRING) e = 1.35f
        val j = (1 + e) * v / (1 / a.mass + 1 / b.mass); a.vx -= j / a.mass * nx; a.vy -= j / a.mass * ny; b.vx += j / b.mass * nx; b.vy += j / b.mass * ny; limit(a); limit(b)
        val side = (a.vx - b.vx) * -ny + (a.vy - b.vy) * nx; a.spin += side * 14f; b.spin += side * 14f
        for ((p, q) in arrayOf(a to b, b to a)) if (p.mine && q.kind == Kind.YAKGWA) { p.vx = 0f; p.vy = 0f; p.spin = 0f }
        if (v > .35f) { val hx = a.x + nx * a.r; val hy = a.y + ny * a.r; events += Event.Hit(a, b, hx, hy, v); if (ours) hits++
            if (ours && fresh && a.mine != b.mine) { fresh = false; if (has(Trick.BLAST) > 0) burst(hx, hy, 1.7f + .35f * has(Trick.BLAST), 4f + 2.2f * has(Trick.BLAST), true) } }
        return v
    }

    /** Lets everything run until it lies still. */
    fun settle() { var n = 0; while (!still && n++ < 4000) step(COARSE) }

    /** Where a flicked stone would go if it met nothing: points on its way, the last where it stops, falls or first touches something, and what that is. */
    fun path(p: Piece, vx: Float, vy: Float): Pair<List<Float>, Piece?> {
        val q = p.copy(); q.vx = vx; q.vy = vy; val out = arrayListOf(q.x, q.y); var bands = has(Trick.BAND); var n = 0
        while (n++ < 3000) {
            val s = q.speed; val slow = GRIP * q.hold * DT; if (s <= slow) break; val k = 1 - slow / s; q.vx *= k; q.vy *= k; q.x += q.vx * DT; q.y += q.vy * DT
            for (b in desk.blocks) { val dx = q.x - b[0]; val dy = q.y - b[1]; val d = hypot(dx, dy); if (d < q.r + b[2]) { val nx = dx / d; val ny = dy / d; val v = q.vx * nx + q.vy * ny; if (v < 0) { q.vx -= 1.75f * v * nx; q.vy -= 1.75f * v * ny; out += q.x; out += q.y } } }
            val o = pieces.firstOrNull { it !== p && !it.shade && hypot(it.x - q.x, it.y - q.y) < it.r + q.r }; if (o != null) { out += q.x; out += q.y; return out to o }
            if (desk.inside(q.x, q.y) < 0f) { if (bands-- <= 0) break; val e = .05f; val gx = desk.inside(q.x + e, q.y) - desk.inside(q.x - e, q.y); val gy = desk.inside(q.x, q.y + e) - desk.inside(q.x, q.y - e); val l = hypot(gx, gy).coerceAtLeast(.0001f); val v = q.vx * gx / l + q.vy * gy / l; if (v >= 0) break; q.vx -= 1.95f * v * gx / l; q.vy -= 1.95f * v * gy / l; q.x += gx / l * .08f; q.y += gy / l * .08f; out += q.x; out += q.y }
        }
        out += q.x; out += q.y; return out to null
    }
    companion object { const val DT = 1f / 240; /** For looking ahead. */ const val COARSE = 1f / 120; const val GRIP = 15f; const val FAST = 26f }
}
