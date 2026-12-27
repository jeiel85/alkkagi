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
}
