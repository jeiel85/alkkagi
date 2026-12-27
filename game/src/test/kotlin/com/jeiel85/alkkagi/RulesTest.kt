package com.jeiel85.alkkagi

import com.jeiel85.alkkagi.core.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.hypot

class RulesTest {
    private fun table(vararg t: Trick) = World(Desk.all.getValue(Place.SCHOOL)[0], IntArray(Trick.entries.size).also { a -> t.forEach { a[it.ordinal]++ } })
    private fun World.run() { var n = 0; while (!still && n++ < 9000) step() }

    @Test fun `a stone slides as far as its speed says and stops`() { val w = table(); val s = w.stone(5f, 2f); w.flick(s, 0f, 12f); w.run(); assertEquals(2f + 12f * 12f / (2 * World.GRIP), s.y, .06f); assertEquals(5f, s.x, .001f) }
    @Test fun `a full hit hands its speed on and the thing falls`() { val w = table(); val s = w.stone(5f, 9f); val t = w.thing(Kind.BUTTON, 5f, 11f); w.flick(s, 0f, 14f); w.run(); assertFalse(t in w.pieces); assertTrue(s in w.pieces); assertEquals(listOf(t), w.fallen) }
    @Test fun `a stone that is flicked too hard falls, but not with a rubber band`() {
        val a = table(); val s = a.stone(5f, 9f); a.flick(s, 0f, 17f); a.run(); assertEquals(listOf(s), a.fallen)
        val b = table(Trick.BAND); val r = b.stone(5f, 9f); b.flick(r, 0f, 17f); b.run(); assertTrue(b.fallen.isEmpty()); assertTrue(b.events.any { it is Event.Banded }); assertTrue(r.y < 12.7f)
    }
    @Test fun `nothing is gained or lost in a hit but what the hit takes`() { val w = table(); val a = w.stone(3f, 6f); val b = w.thing(Kind.SHARPENER, 5f, 6.3f); w.flick(a, 12f, 0f); var n = 0; while (b.vx == 0f && n++ < 2000) w.step(); val p = a.mass * a.vx + b.mass * b.vx; assertTrue("$p", p in 10f..12.05f) }
    @Test fun `garlic falls apart, a battery pushes, sticky cake holds the stone`() {
        val g = table(); g.flick(g.stone(5f, 5f), 0f, 16f); g.thing(Kind.GARLIC, 5f, 7f); g.run(); assertEquals(3, (g.pieces + g.fallen).count { it.kind == Kind.CLOVE })
        val b = table(); val far = b.thing(Kind.BUTTON, 6.6f, 7.6f); b.flick(b.stone(5f, 5f), 0f, 16f); b.thing(Kind.BATTERY, 5f, 7f); val x = far.x; b.run(); assertTrue(b.fallen.any { it.kind == Kind.BATTERY }); assertTrue(far !in b.pieces || far.x > x + .5f)
        val y = table(); val s = y.stone(5f, 5f); y.flick(s, 0f, 12f); y.thing(Kind.YAKGWA, 5f, 7f); y.run(); assertTrue(s.y < 5.9f)
    }
    @Test fun `doubles fly beside the stone and are gone afterwards`() { val w = table(Trick.TWIN); w.flick(w.stone(5f, 2f), 0f, 9f); assertEquals(3, w.pieces.size); w.run(); w.step(); assertEquals(1, w.pieces.size); assertTrue(w.fallen.isEmpty()) }
    @Test fun `the fist drives things to the edge and leaves the stones alone`() { val w = table(); val s = w.stone(5f, 2f); val t = w.thing(Kind.BUTTON, 1.1f, 8f); w.bang(9f); w.run(); assertTrue(t in w.fallen); assertEquals(2f, s.y, 0f) }
    @Test fun `the same flick on a copy ends the same way`() { val r = Run(7); val w = r.world; val c = w.copy(); val s = w.stones[0]; w.flick(s, 2f, 16f); c.flick(c.pieces.first { it.id == s.id }, 2f, 16f); w.run(); c.run(); assertEquals(w.pieces.map { Triple(it.id, it.x, it.y) }, c.pieces.map { Triple(it.id, it.x, it.y) }) }
    @Test fun `the way shown is the way taken`() { val r = Run(3); val w = r.world; val s = w.stones[0]; val t = w.things.minBy { hypot(it.x - s.x, it.y - s.y) }; val d = hypot(t.x - s.x, t.y - s.y); val (at, hit) = w.path(s, (t.x - s.x) / d * 17f, (t.y - s.y) / d * 17f); assertNotNull(hit); w.flick(s, (t.x - s.x) / d * 17f, (t.y - s.y) / d * 17f); while (w.events.none { it is Event.Hit }) w.step(); assertEquals(at[at.size - 2], s.x, .12f); assertEquals(at.last(), s.y, .12f) }

    @Test fun `every desk has room for what lies on it, and nothing begins at the edge`() { for (seed in 1..40) for (n in 1..24) { val r = Run(seed).also { it.skip(n) }; val w = r.world; assertTrue("desk $n", w.things.size >= 2); assertEquals(Rules.LAID, w.stones.size); for (p in w.pieces) { assertTrue("$n ${p.kind}", w.desk.inside(p.x, p.y) > p.r * .9f); for (q in w.pieces) if (q !== p) assertTrue(hypot(p.x - q.x, p.y - q.y) >= p.r + q.r) } } }
    @Test fun `two with one flick bring another flick, one does not`() {
        val r = Run(5); val w = r.world; w.things.forEach { w.pieces -= it }; val s = w.stones.first(); w.pieces.removeAll { it !== s }; s.x = 5f; s.y = 9.5f; w.thing(Kind.BUTTON, 4.5f, 11.4f).wait = 9; w.thing(Kind.BUTTON, 5.5f, 11.4f).wait = 9; val left = w.thing(Kind.ERASER, 1.5f, 6f).also { it.wait = 9 }
        r.flick(s, 0f, 16f); var n = 0; while (r.phase == Phase.ROLL && n++ < 3000) r.step(1f / 60); assertEquals(2, r.combo); assertEquals(Phase.AIM, r.phase); assertTrue(r.events.any { it is Event.Again }); assertEquals(9, left.wait); assertEquals(8 + 16, r.score)
        r.flick(r.world.stones.first(), 0f, -2f); n = 0; while (r.phase == Phase.ROLL && n++ < 3000) r.step(1f / 60); assertEquals(Phase.THEIRS, r.phase); assertEquals(8, left.wait)
    }
    @Test fun `without a stone the run is lost, and an ad brings three`() { val r = Run(9); var n = 0; while (!r.lost && n++ < 6000) { if (r.phase == Phase.AIM) r.world.stones.first().let { r.flick(it, 0f, -17f) }; r.step(1f / 60) }; assertTrue(r.lost); val d = r.desk; r.revive(); assertEquals(Phase.AIM, r.phase); assertEquals(Rules.MORE, r.stones); assertEquals(d, r.desk) }
    @Test fun `a won desk brings a stone back and something to learn`() { val r = Run(4); r.world.pieces.removeAll { !it.mine }; r.world.thing(Kind.BUTTON, 5f, 11.9f); r.world.pieces.remove(r.world.stones.last()); val had = r.stones; assertEquals(3, had); r.world.stones.first().let { it.x = 5f; it.y = 9f; r.flick(it, 0f, 13f) }; while (r.phase == Phase.ROLL) r.step(1f / 60); assertEquals(Phase.WON, r.phase); assertEquals(had + 1, r.stones); val o = r.offers(); assertEquals(3, o.toSet().size); r.add(o[0]); assertEquals(1, r[o[0]]); r.next(); assertEquals(2, r.desk); assertEquals(Phase.AIM, r.phase) }

    @Test fun `better players come farther`() {
        fun median(b: Bot, runs: Int, most: Int): Int { val all = (1..runs).map { Player(b, it).play(Run(it * 31), most) }.sorted(); println("bal $b ${all.first()} ${all[runs / 4]} ${all[runs / 2]} ${all[runs * 3 / 4]} ${all.last()}"); return all[runs / 2] }
        val m = median(Bot.MASH, 40, 40); val c = median(Bot.CASUAL, 40, 40); val s = median(Bot.SKILLED, 12, 40); assertTrue("$m $c $s", m in 0..3 && c in 3..8 && s in 9..25)
    }
}
