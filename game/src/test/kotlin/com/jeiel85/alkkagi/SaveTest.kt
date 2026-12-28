package com.jeiel85.alkkagi

import com.jeiel85.alkkagi.core.*
import com.jeiel85.alkkagi.view.Words
import org.junit.Assert.*
import org.junit.Test

class SaveTest {
    @Test fun `what is written is read again`() {
        val s = Save(); s.earn(2000); assertTrue(s.buy(Gear.THUMB)); assertTrue(s.buy(Gear.THUMB)); assertTrue(s.buy(Stone.WALNUT)); s.fell(Kind.CLOCK, 3); assertFalse(s.note(500, 4)); assertTrue(s.note(900, 3)); assertFalse(s.note(100, 9))
        val r = Save(s.line); assertEquals(s.line, r.line); assertEquals(900, r.best); assertEquals(9, r.desks); assertEquals(3, r.runs); assertEquals(2, r[Gear.THUMB]); assertEquals(Stone.WALNUT, r.stone); assertEquals(3, r.felled[Kind.CLOCK.ordinal]); assertEquals(2000 - 60 - 120 - 360, r.coins)
    }
    @Test fun `a line that makes no sense begins anew`() { val good = Save().also { it.earn(10) }.line; for (bad in listOf("", "3", "nonsense", good.replaceFirst("3;", "2;"), good.replace(";10;", ";-10;"), "$good;1", good.dropLast(2), good.replace(";0,0,0,0,0;", ";9,0,0,0,0;"), good.replace(";1,0,0,0,0,0;0;", ";1,0,0,0,0,0;3;"))) assertEquals(bad, Save().line, Save(bad).line); assertEquals(10, Save(good).coins) }
    @Test fun `nothing is bought without the coins or twice`() { val s = Save(); assertFalse(s.buy(Gear.EYE)); assertFalse(s.buy(Stone.MARBLE)); s.earn(150); assertTrue(s.buy(Stone.MARBLE)); assertEquals(0, s.coins); s.earn(500); assertFalse(s.buy(Stone.MARBLE)); s.use(Stone.JADE); assertEquals(Stone.MARBLE, s.stone); s.earn(5000); repeat(9) { s.buy(Gear.EYE) }; assertEquals(Gear.EYE.most, s[Gear.EYE]) }
    @Test fun `wiping leaves the first stone`() { val s = Save(); s.earn(5000); s.buy(Stone.JADE); s.buy(Gear.PURSE); s.note(7, 7); s.wipe(); assertEquals(Save().line, s.line); assertTrue(s.has(Stone.GO)) }
    @Test fun `what is bought makes a difference`() {
        val none = IntArray(Gear.entries.size); val one = IntArray(Gear.entries.size) { 1 }; val a = Run(3, none); val b = Run(3, one); assertEquals(a.stones + 1, b.stones); assertTrue(b.power > a.power); assertTrue(b.full < a.full); assertTrue(Rules.coins(5, 900, 1, 0) > Rules.coins(5, 900, 0, 0))
        for (s in Stone.entries) s.trick?.let { assertEquals(1, Run(3, none, s)[it]) }; assertTrue(Run(3, none, Stone.RIVER).world.stones[0].mass > a.world.stones[0].mass)
    }
    @Test fun `everything has words of its own`() { for (said in listOf(Place.entries.map { Words.name(it) }, Kind.entries.map { Words.name(it) }, Trick.entries.map { Words.name(it) }, Trick.entries.map { Words.effect(it) }, Gear.entries.map { Words.name(it) }, Gear.entries.map { Words.effect(it, 1) }, Stone.entries.map { Words.name(it) }, Stone.entries.map { Words.effect(it) })) { assertEquals(said.size, said.toSet().size); assertTrue(said.none { it.isBlank() }) } }
    @Test fun `no ad before the second run is over nor soon after another`() { val b = Breaks(); assertFalse(b.due(1000)); b.finished(); assertFalse(b.due(1000)); b.finished(); assertTrue(b.due(1000)); b.shown(1000); assertFalse(b.due(1179)); assertTrue(b.due(1180)) }

    @Test fun `a run goes on just as it stood`() {
        var won = 0; var lost = 0; var lines = 0
        for (seed in 1..8) {
            val gear = IntArray(Gear.entries.size) { minOf(seed % 3, Gear.entries[it].most) }; val r = Run(seed, gear, Stone.entries[seed % Stone.entries.size]); val who = Player(if (seed % 3 == 0) Bot.MASH else Bot.CASUAL, seed); var n = 0
            fun Run.lies() = world.pieces.map { listOf(it.id, it.kind, it.x, it.y, it.r, it.mass, it.hold, it.wait, it.turn) }
            fun same(): Run {
                lines++; val q = Run.read(r.line)!!; assertEquals(r.line, q.line); assertEquals(r.phase, q.phase); assertEquals(r.lies(), q.lies()); assertSame(r.world.desk, q.world.desk); assertEquals(r.stones, q.stones); assertEquals(r.full, q.full); assertEquals(r.power, q.power, 0f); assertEquals(r.ready, q.ready); for (t in Trick.entries) assertEquals(r[t], q[t])
                assertEquals("the same dice every time", q.offers(), Run.read(r.line)!!.offers()); return Run.read(r.line)!!
            }
            while (!r.lost && r.desk < 12 && n++ < 400) {
                if (r.phase == Phase.WON) { won++; same(); r.offers().firstOrNull()?.let(r::add); same().next(); r.next(); r.events.clear(); continue }
                val q = same(); if (r.ready) { r.bang(); q.bang() } else { val s = who.shot(r)!!; r.flick(s.stone, s.vx, s.vy); q.flick(q.world.pieces.first { it.id == s.stone.id }, s.vx, s.vy) }
                // The same flick ends the same way (what the things then do is up to other dice).
                while (r.phase == Phase.ROLL) r.step(1f / 60); while (q.phase == Phase.ROLL) q.step(1f / 60); assertEquals(r.phase, q.phase); assertEquals(r.score, q.score); assertEquals(r.gauge, q.gauge); if (r.phase == Phase.THEIRS) assertEquals(r.lies(), q.lies()); while (r.moving) r.step(1f / 60); r.events.clear()
            }
            if (r.lost) { lost++; val q = same(); q.revive(); assertEquals(Phase.AIM, q.phase); assertEquals(Rules.MORE, q.stones) }
        }
        assertTrue("won $won", won > 10); assertTrue("lost $lost", lost > 2); assertTrue("lines $lines", lines > 60)
    }
    @Test fun `a line of a run that makes no sense is not believed`() {
        val good = Run(7).line; assertNotNull(Run.read(good)); val p = good.split(";"); val first = p[17].split("/")[0].split(",")
        fun with(i: Int, v: String) = p.toMutableList().also { it[i] = v }.joinToString(";")
        fun piece(i: Int, v: String) = with(17, (listOf(first.toMutableList().also { it[i] = v }.joinToString(",")) + p[17].split("/").drop(1)).joinToString("/"))
        for (bad in listOf("", "x", "$good;1", with(0, "2"), with(1, "0"), with(2, "1"), with(2, "2"), with(2, "3"), with(2, "9"), with(3, "7"), with(4, "-1"), with(4, "99"), with(11, "2"), with(12, "1"), with(13, "1"), with(14, "0"), with(14, p[14].replaceFirst("0", "99")), with(15, p[15] + ",0"), with(16, "1"), with(17, ""), with(17, p[17] + "/" + p[17].split("/")[0]), piece(1, "99"), piece(3, "NaN"), piece(3, "44"), piece(5, "0"), piece(6, "-1"))) assertNull(bad, Run.read(bad))
    }

    @Test fun `goals are counted, paid once, and make room for the next`() {
        val g = Goals(); val all = Goal.entries; assertEquals(all.take(Goals.OPEN), (0 until Goals.OPEN).map { g[it] })
        fun open(s: Sort): Int { while (true) { val i = (0 until Goals.OPEN).firstOrNull { g[it]?.sort == s && g[it]!!.need > 2 }; if (i != null) return i; g.skip((0 until Goals.OPEN).first { g[it] != null }) } }
        val i = open(Sort.ALL); val a = g[i]!!; g.add(a, a.need - 1); assertEquals(a.need - 1, g.far(i)); assertTrue("skipping pays nothing", g.fresh.isEmpty()); g.add(a); assertEquals(listOf(a), g.fresh.toList()); g.add(a, 50); assertEquals("only once", 1, g.fresh.size); assertEquals("stays until the run is over", a, g[i])
        val closed = all.last(); g.top(closed, closed.need); assertFalse("one that is not open does not count", g.has(closed)); g.begin(); assertNotEquals(a, g[i]); assertEquals(0, g.far(i)); assertTrue(g.turn().isEmpty())
        val j = open(Sort.RUN); val b = g[j]!!; g.top(b, 2); g.top(b, 1); assertEquals(2, g.far(j)); g.begin(); assertEquals("anew in every run", 0, g.far(j)); g.fail(b); g.top(b, b.need); assertFalse("given away in this run", g.has(b)); assertEquals(-1, Goals(g.line).far(j)); g.begin(); g.top(b, b.need); assertTrue(g.has(b))
        val k = open(Sort.ONCE); val c = g[k]!!; g.top(c, c.need - 1); g.begin(); assertEquals("the most at a time stays", c.need - 1, g.far(k))
    }
    @Test fun `goals are kept, and a line of them that makes no sense is not believed`() {
        val g = Goals(); val a = g[0]!!; val b = g[1]!!; g.top(a, a.need - 1); g.top(b, b.need); val again = Goals(g.line); assertEquals(g.line, again.line); assertTrue(again.has(b)); assertEquals(a.need - 1, again.far(0)); assertEquals(1, again.finished)
        val none = Goals().line; val p = g.line.split(";"); for (bad in listOf("", "x", "2;" + p.drop(1).joinToString(";"), g.line + ";1", "1;1,1;${p[2]};${p[3]}", "1;${p[1]};0,0,1;${p[3]}", "1;${p[1]};0,1,99;${p[3]}", "1;${p[1]};${p[2]};0,-2,0", "1;${p[1]};${p[2]};0,0")) assertEquals("read: $bad", none, Goals(bad).line)
        val more = Goals("1;${p[1]};${p[2]};999999,${p[3].split(",").drop(1).joinToString(",")}"); assertEquals("asked for less than it was", a.need - 1, more.far(0)); assertFalse(more.has(a))
        while (!g.all) g.skip((0 until Goals.OPEN).first { g[it] != null }); val end = Goals(g.line); assertTrue(end.all); assertNull(end[0]); assertEquals(Goal.entries.size, end.finished); end.begin(); assertNull(end[0]); g.wipe(); assertEquals(none, g.line)
        assertEquals("each has words of its own", Goal.entries.size, Goal.entries.map(Words::goal).toSet().size)
    }

    @Test fun `the first goals come at once, the last ones only to who has learned to play`() {
        val new = (1..3).toList().parallelStream().map { w -> ArrayList<Int>().also { career(Bot.CASUAL, w, 4) { _, g, _ -> it += g.finished } } }.toList(); assertTrue("something in the first run: $new", new.all { it[0] >= 1 }); assertTrue("$new", new.sumOf { it.last() } >= 12); assertTrue("not all at once $new", new.all { it.last() < Goal.entries.size / 2 })
    }
}
