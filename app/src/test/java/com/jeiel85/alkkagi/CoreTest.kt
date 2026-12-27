package com.jeiel85.alkkagi

import com.jeiel85.alkkagi.core.BOUNCE
import com.jeiel85.alkkagi.core.Board
import com.jeiel85.alkkagi.core.Breaks
import com.jeiel85.alkkagi.core.DRAG
import com.jeiel85.alkkagi.core.EACH
import com.jeiel85.alkkagi.core.FASTEST
import com.jeiel85.alkkagi.core.LEVELS
import com.jeiel85.alkkagi.core.ME
import com.jeiel85.alkkagi.core.NOBODY
import com.jeiel85.alkkagi.core.RADIUS
import com.jeiel85.alkkagi.core.Record
import com.jeiel85.alkkagi.core.SIDE
import com.jeiel85.alkkagi.core.SLOWEST
import com.jeiel85.alkkagi.core.THEM
import com.jeiel85.alkkagi.core.TICK
import com.jeiel85.alkkagi.core.best
import com.jeiel85.alkkagi.core.choose
import com.jeiel85.alkkagi.ui.LESSONS
import com.jeiel85.alkkagi.ui.Match
import com.jeiel85.alkkagi.ui.POWER
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random

class CoreTest {
    /** Plays until everything is at rest; gives the ticks it took. Fails if it never rests, and if at any tick two stones on the board lie in each other or the stones gain speed. */
    private fun rest(b: Board, limit: Int = 4000): Int {
        var t = 0; var energy = b.stones.sumOf { (it.vx * it.vx + it.vy * it.vy).toDouble() }
        while (b.step()) {
            t++; assertTrue("comes to rest", t < limit)
            val now = b.stones.sumOf { (it.vx * it.vx + it.vy * it.vy).toDouble() }; assertTrue("no speed from nowhere: $energy -> $now", now <= energy * 1.0001 + 1e-3); energy = now
        }
        apart(b); return t
    }
    private fun apart(b: Board) {
        val on = b.stones.filter { !it.out }
        for (s in on) assertTrue("on the board: ${s.x}, ${s.y}", s.x in 0f..SIDE && s.y in 0f..SIDE)
        for (i in on.indices) for (j in i + 1 until on.size) assertTrue("not in each other", far(on[i].x, on[i].y, on[j].x, on[j].y) >= 2 * RADIUS - .01f)
    }
    private fun far(ax: Float, ay: Float, bx: Float, by: Float) = sqrt((ax - bx) * (ax - bx) + (ay - by) * (ay - by))
    /** The speed the wood takes from a moving stone in one tick. */
    private val WOOD = DRAG * TICK
    private fun places(b: Board) = b.stones.map { if (it.out) null else Pair(it.x, it.y) }

    @Test fun `a new game has five stones a side, facing each other, and my flick first`() {
        val b = Board(); assertEquals(2 * EACH, b.stones.size); assertEquals(EACH, b.left(ME)); assertEquals(EACH, b.left(THEM)); assertEquals(ME, b.turn)
        assertFalse(b.moving); assertNull(b.winner); assertFalse(b.step()); apart(b)
        assertTrue(b.stones.take(EACH).all { it.side == ME && it.y > SIDE / 2 }); assertTrue(b.stones.drop(EACH).all { it.side == THEM && it.y < SIDE / 2 })
        // The two sides stand the same way round the middle of the board, and no stone is nearer an edge than three of its own widths.
        for (i in 0 until EACH) { val a = b.stones[i]; val c = b.stones[EACH + i]; assertEquals(SIDE - a.x, c.x, .001f); assertEquals(SIDE - a.y, c.y, .001f) }
        assertTrue(b.stones.all { minOf(it.x, it.y, SIDE - it.x, SIDE - it.y) > 3 * RADIUS })
    }

    @Test fun `a flicked stone slides straight, slows and stops, and then the turn passes`() {
        val b = Board.of(listOf(50f to 80f), listOf(20f to 20f))
        // Not the other side's stone, not a stone that is out, not too faint, and no stone that is not there.
        assertFalse(b.flick(EACH, 0f, 60f)); assertFalse(b.flick(1, 0f, -60f)); assertFalse(b.flick(0, 0f, -(SLOWEST - 1))); assertFalse(b.flick(99, 0f, -60f)); assertFalse(b.flick(0, Float.NaN, 0f))
        assertTrue(b.flick(0, 0f, -80f)); assertTrue(b.moving); assertEquals(ME, b.turn); assertNull(b.winner)
        assertFalse("nothing can be flicked while a stone moves", b.flick(0, 10f, -80f))
        val ticks = rest(b); val s = b.stones[0]
        // It stops after speed / drag seconds, speed squared / twice the drag further on, without leaving its line.
        assertEquals(80f / DRAG / TICK, ticks.toFloat(), 2f); assertEquals(80f - 80f * 80f / (2 * DRAG), s.y, .6f); assertEquals(50f, s.x, .0001f)
        assertEquals(THEM, b.turn); assertFalse(b.moving); assertEquals(0f, b.hit); assertEquals(0, b.fell)
        // Now it is the other side's flick, and mine is refused.
        assertFalse(b.flick(0, 0f, -60f)); assertTrue(b.flick(EACH, 60f, 0f)); rest(b); assertEquals(ME, b.turn)
        // A flick harder than the hardest is the hardest.
        val c = Board.of(listOf(50f to 80f), listOf(20f to 20f)); assertTrue(c.flick(0, 300f, -400f)); assertEquals(FASTEST, c.stones[0].speed, .01f); assertEquals(-4f / 3, c.stones[0].vy / c.stones[0].vx, .001f)
    }

    @Test fun `stones that meet head on swap their speed, a little being lost`() {
        val b = Board.of(listOf(50f to 70f), listOf(50f to 40f)); b.flick(0, 0f, -100f)
        var met = 0; var before = 0f; var closing = 0f
        while (b.step()) {
            // Meeting, they keep between them what they had, but for what the wood takes from each moving stone in a tick.
            if (b.hit > 0f) { met++; closing = b.hit; assertEquals("what they had between them is kept", before, b.stones[0].vy + b.stones[EACH].vy, 2 * WOOD + .01f) }
            before = b.stones[0].vy + b.stones[EACH].vy
            if (met == 1 && b.hit > 0f) {
                // The one that was struck goes on with nearly all of it; the one that struck is left with next to nothing.
                assertEquals(-closing * (1 + BOUNCE) / 2, b.stones[EACH].vy, WOOD + .01f); assertEquals(-closing * (1 - BOUNCE) / 2, b.stones[0].vy, WOOD + .01f)
            }
        }
        assertEquals(1, met); assertTrue("it had slowed before they met: $closing", closing in 60f..99f)
        assertEquals(50f, b.stones[0].x, .001f); assertEquals(50f, b.stones[EACH].x, .001f); assertTrue(b.stones[EACH].y < 40f - 10f); assertTrue(b.stones[0].y in 40f..50f); apart(b)
    }

    @Test fun `a stone struck off its middle goes off to the side, and what the two had is kept`() {
        val b = Board.of(listOf(47f to 70f), listOf(50f to 40f)); b.flick(0, 0f, -110f)
        var sumX = 0f; var sumY = 0f; var met = false
        while (b.step()) {
            val x = b.stones[0].vx + b.stones[EACH].vx; val y = b.stones[0].vy + b.stones[EACH].vy
            if (b.hit > 0f) { met = true; assertEquals(sumX, x, 2 * WOOD + .01f); assertEquals(sumY, y, 2 * WOOD + .01f) }
            sumX = x; sumY = y
        }
        assertTrue(met); apart(b)
        // Struck on its left side, theirs has gone up and to the right; mine, turned aside, up and to the left.
        assertTrue(b.stones[EACH].x > 51f && b.stones[EACH].y < 39f); assertTrue(b.stones[0].x < 46.5f && b.stones[0].y < 50f)
    }

    @Test fun `a stone past the edge is out, and the side with none left has lost`() {
        // Theirs stands near the top edge: struck hard from below it leaves the board, and mine stays on.
        val b = Board.of(listOf(50f to 40f, 20f to 80f), listOf(50f to 8f)); b.flick(0, 0f, -90f)
        var fell = 0; var whenOut = -1; var t = 0
        while (b.step()) { t++; fell += b.fell; if (b.fell > 0) { whenOut = t; assertTrue(b.stones[EACH].out); assertTrue(b.stones[EACH].y < 0f); assertNull("not decided while anything moves", b.winner) } }
        assertEquals(1, fell); assertTrue(whenOut > 0); assertEquals(0, b.left(THEM)); assertEquals(2, b.left(ME)); assertEquals(ME, b.winner); assertFalse(b.stones[0].out)
        // The game is over: the turn does not pass and nothing more can be flicked.
        assertEquals(ME, b.turn); assertFalse(b.flick(0, 0f, 60f)); assertFalse(b.flick(1, 0f, -60f))
        // Out, it stops soon on the cloth, not far past the edge.
        assertTrue(b.stones[EACH].y > -25f)

        // Flicked too hard at nothing, my own stone goes over the edge: I have lost it, and with my last one the game.
        val c = Board.of(listOf(50f to 30f), listOf(20f to 20f)); c.flick(0, 0f, -FASTEST); rest(c); assertTrue(c.stones[0].out); assertEquals(0, c.left(ME)); assertEquals(THEM, c.winner)
        // The last of both gone with one flick: nobody has won.
        // (Struck head on, the flicked stone would stop where it struck: they meet off their middles, and both go over the top edge.)
        val d = Board.of(listOf(50f to 20f), listOf(56f to 10f)); d.flick(0, 0f, -FASTEST); rest(d); assertEquals(0, d.left(ME)); assertEquals(0, d.left(THEM)); assertEquals(NOBODY, d.winner)
        val head = Board.of(listOf(50f to 30f), listOf(50f to 12f)); head.flick(0, 0f, -FASTEST); rest(head); assertEquals(1, head.left(ME)); assertEquals(ME, head.winner)
        // A stone that is out touches nothing: another slides through where it lies.
        val e = Board.of(listOf(50f to 60f, 80f to 80f), listOf(50f to 6f, 20f to 20f)); e.flick(0, 0f, -120f); rest(e); assertTrue(e.stones[EACH].out); val lies = e.stones[EACH].y
        assertEquals(THEM, e.turn); e.flick(EACH + 1, 30f, -14f); rest(e); assertEquals(lies, e.stones[EACH].y, 0f)
    }

    @Test fun `many flicks, the same every time, and nothing ever lies in anything`() {
        fun play(seed: Int): List<Pair<Float, Float>?> {
            val random = Random(seed); val b = Board(); var flicks = 0
            while (b.winner == null && flicks < 60) {
                val mine = b.stones.indices.filter { !b.stones[it].out && b.stones[it].side == b.turn }; val who = b.turn
                // Any way and any strength, but towards the other side and never too faint to be a flick.
                assertTrue(b.flick(mine[random.nextInt(mine.size)], random.nextFloat() * 300 - 150, (if (who == ME) -1 else 1) * (30 + random.nextFloat() * 140)))
                rest(b); flicks++; if (b.winner == null) assertEquals(1 - who, b.turn)
            }
            return places(b)
        }
        for (seed in 1..40) assertEquals(play(seed), play(seed))
        assertTrue((1..40).map { play(it) }.toSet().size > 30)
        // A copy goes its own way and leaves the board it was made of as it was.
        val b = Board(); val before = places(b); val c = b.copy(); c.flick(2, 5f, -150f); rest(c); assertEquals(before, places(b)); assertFalse(b.moving); assertEquals(ME, b.turn); assertTrue(places(c) != before)
    }

    @Test fun `what is written down brings the board back`() {
        val b = Board(); b.flick(2, 8f, -150f); rest(b); b.flick(EACH + 1, -20f, 120f); rest(b)
        val back = Board(b.log); assertEquals(b.turn, back.turn); assertEquals(b.log, back.log)
        for ((s, t) in b.stones.zip(back.stones)) { assertEquals(s.out, t.out); assertEquals(s.side, t.side); if (!s.out) { assertEquals(s.x, t.x, .006f); assertEquals(s.y, t.y, .006f) } }
        assertFalse(back.moving); assertNull(back.winner)
        assertEquals("1;0;1800.8100,3400.7400,5000.8100,6600.7400,8200.8100,8200.1900,6600.2600,5000.1900,3400.2600,1800.1900", Board().log)
        assertEquals("1;1;5000.5000,-,-,-,-,-,2000.2000,-,-,-", Board("1;1;5000.5000,-,-,-,-,-,2000.2000,-,-,-").log)
        // Nonsense, a game that is over, stones off the board or in each other, too few or too many: a new game.
        val fresh = Board().log
        for (bad in listOf("", "x", "2;0;" + fresh.drop(4), "1;2;" + fresh.drop(4), "1;0;", "1;0;1800.8100", fresh + ",100.100", fresh.replace("1800.8100", "1800.10001"), fresh.replace("1800.8100", "-50.8100"),
            fresh.replace("1800.8100", "3500.7400"), fresh.replace("1800.8100", "a.b"), fresh.replace("1800.8100", "1800"), "1;0;-,-,-,-,-,8200.1900,6600.2600,5000.1900,3400.2600,1800.1900", "1;0;1800.8100,-,-,-,-,-,-,-,-,-"))
            assertEquals(bad, fresh, Board(bad).log)
    }

    @Test fun `a perfect hand takes the stone that can be taken, and keeps its own`() {
        // Theirs stand where mine can send one of them off the board: the flick takes one, and my stones stay on.
        val b = Board.of(listOf(50f to 45f, 20f to 80f), listOf(52f to 9f, 15f to 30f)); val shot = best(b); assertNotNull(shot); assertTrue(shot!!.stone < EACH)
        assertTrue(b.flick(shot.stone, shot.vx, shot.vy)); rest(b); assertEquals(1, b.left(THEM)); assertEquals(2, b.left(ME))
        // It plays for the side whose turn it is: theirs takes mine at the bottom edge.
        val c = Board.of(listOf(48f to 92f, 80f to 60f), listOf(50f to 55f, 20f to 20f), turn = THEM); val theirs = best(c)!!; assertTrue(theirs.stone >= EACH); assertTrue(c.flick(theirs.stone, theirs.vx, theirs.vy)); rest(c)
        assertEquals(1, c.left(ME)); assertEquals(2, c.left(THEM))
        // It does not throw its last stone after the other side's last one.
        val d = Board.of(listOf(50f to 30f), listOf(50f to 10f)); val careful = best(d)!!; d.flick(careful.stone, careful.vx, careful.vy); rest(d); assertEquals(ME, d.winner)
        // Nothing to choose while stones move or when the game is over.
        val e = Board(); e.flick(0, 0f, -100f); assertNull(best(e)); assertNull(choose(e, 3, Random(1))); assertNull(best(Board.of(listOf(50f to 50f), emptyList())))
    }

    @Test fun `the computer's flick is always one that can be made, steadier the higher its level`() {
        val b = Board.of(listOf(50f to 45f, 20f to 80f), listOf(52f to 9f, 15f to 30f)); val perfect = best(b)!!
        fun strays(level: Int) = (1..300).map { seed ->
            val s = choose(b, level, Random(seed))!!; assertEquals(perfect.stone, s.stone)
            val speed = sqrt(s.vx * s.vx + s.vy * s.vy); assertTrue(speed >= SLOWEST); assertTrue(b.copy().flick(s.stone, s.vx, s.vy))
            val along = (s.vx * perfect.vx + s.vy * perfect.vy) / speed / sqrt(perfect.vx * perfect.vx + perfect.vy * perfect.vy)
            Math.toDegrees(kotlin.math.acos(along.coerceIn(-1f, 1f).toDouble()))
        }.average()
        val by = (1..LEVELS).map { strays(it) }; assertEquals(by.sortedDescending(), by); assertTrue("level 1 strays ${by[0]}", by[0] in 4.0..9.0); assertTrue("level 5 strays ${by[4]}", by[4] in .5..1.6)
        // Levels out of range are the nearest level, and the same seed is the same flick.
        assertEquals(choose(b, 0, Random(7))!!.vx, choose(b, 1, Random(7))!!.vx, 0f); assertEquals(choose(b, 9, Random(7))!!.vy, choose(b, LEVELS, Random(7))!!.vy, 0f)
        // The steadiest hand usually takes the stone here; the shakiest less often.
        fun takes(level: Int) = (1..60).count { seed -> val c = b.copy(); val s = choose(c, level, Random(seed))!!; c.flick(s.stone, s.vx, s.vy); rest(c); c.left(THEM) == 1 && c.left(ME) == 2 }
        val steady = takes(LEVELS); val shaky = takes(1); assertTrue("steady $steady, shaky $shaky", steady >= 50 && shaky < steady)
    }

    @Test fun `two computers play a game to its end`() {
        for (seed in 1..3) {
            val random = Random(seed); val b = Board(); var flicks = 0
            while (b.winner == null) { val s = choose(b, 4, random)!!; assertTrue(b.flick(s.stone, s.vx, s.vy)); rest(b); flicks++; assertTrue("ends: $flicks", flicks < 120) }
            assertTrue("$flicks flicks", flicks >= 5); assertTrue(b.winner in listOf(ME, THEM, NOBODY)); assertTrue(b.left(ME) == 0 || b.left(THEM) == 0)
        }
    }

    @Test fun `the record counts the games, and the next hand is steadier after a win`() {
        val r = Record(); assertEquals("1;2;0;0;0", r.log)
        r.note(ME); assertEquals(3, r.level); r.note(ME); r.note(ME); r.note(ME); assertEquals(LEVELS, r.level); assertEquals(4, r.won)
        r.note(NOBODY); assertEquals(LEVELS, r.level); assertEquals(1, r.drawn)
        repeat(7) { r.note(THEM) }; assertEquals(1, r.level); assertEquals(7, r.lost); assertEquals("1;1;4;7;1", r.log)
        val back = Record(r.log); assertEquals(r.log, back.log); assertEquals(1, back.level)
        for (bad in listOf("", "x", "2;2;0;0;0", "1;0;0;0;0", "1;6;0;0;0", "1;2;-1;0;0", "1;2;0;0", "1;2;0;0;0;0", "1;2;a;0;0", "1;2;0;0;9999999")) assertEquals(bad, "1;2;0;0;0", Record(bad).log)
    }

    @Test fun `a full-screen ad comes after the first two games, and not again for a while`() {
        val b = Breaks(); assertFalse(b.due(0)); b.finished(); assertFalse(b.due(500)); b.finished(); assertTrue(b.due(500)); b.shown(500); b.finished()
        assertFalse(b.due(501)); assertFalse(b.due(649)); assertTrue(b.due(650))
    }

    @Test fun `a flick is written down with what it leads to as it is made, and a game left with stones on their way is gone on with where they come to rest`() {
        var board = "?"; var record = "?"; val m = Match(keep = { b, r -> board = b; record = r }); assertFalse("nothing was done yet", m.under)
        assertTrue(m.board.flick(2, 0f, -90f)); assertNull(m.flicked()); assertTrue(m.board.moving); assertTrue(m.under); assertTrue(board.startsWith("1;$THEM;")); assertEquals("1;2;0;0;0", record)
        // Opened again from what was written down, and left while the stones still slide: the same board either way.
        val again = Match(board); assertTrue(again.under); assertEquals(board, again.board.log)
        repeat(20) { m.board.step() }; assertTrue(m.board.moving); m.settle(); assertFalse(m.board.moving); assertEquals(board, m.board.log); assertTrue(m.under)
        // Left at rest nothing changes; the turn that came next is still to be made.
        m.settle(); assertEquals(board, m.board.log); assertEquals(THEM, m.board.turn)
        // A new game leaves nothing of it, and the games counted as they were.
        m.fresh(); assertFalse(m.under); assertEquals("", board); assertEquals(Board().log, m.board.log); assertEquals("1;2;0;0;0", record)
    }

    @Test fun `the flick that ends a game counts it at once, and there is nothing to go on with`() {
        var board = "?"; var record = "?"; val before = Record("1;3;4;2;1")
        val m = Match("1;0;3000.6600,5800.3000,-,-,-,5800.1000,-,-,-,-", before) { b, r -> board = b; record = r }; assertTrue(m.under)
        assertTrue(m.board.flick(1, 0f, -120f)); assertEquals(ME, m.flicked()); assertTrue("still to be seen", m.board.moving); assertNull(m.board.winner)
        assertEquals("", board); assertEquals("1;4;5;2;1", record); assertEquals(5, m.record.won); assertFalse(m.under)
        m.settle(); assertEquals(ME, m.board.winner); assertFalse(m.under); assertEquals("the title is told by a new record, not by one that changed", 4, before.won)
        m.fresh(); assertNull(m.board.winner); assertEquals("1;4;5;2;1", record)
    }

    @Test fun `wiping the record forgets the count and the opponent's level, and keeps the game under way`() {
        var board = "?"; var record = "?"; val m = Match("", Record("1;5;12;9;2")) { b, r -> board = b; record = r }; assertTrue(m.record.any)
        m.wipe(); assertEquals("1;2;0;0;0", record); assertEquals("", board); assertFalse(m.record.any); assertEquals(2, m.record.level)
        m.board.flick(2, 0f, -90f); m.flicked(); val under = board; m.wipe(); assertEquals("a game under way is kept", under, board); assertTrue(m.under)
        assertFalse(Record().any); assertTrue(Record("1;2;0;0;1").any); assertTrue(Record("1;1;0;1;0").any)
    }

    @Test fun `a new game begins with the board that was asked for, and that alone is nothing to go on with`() {
        val from = "1;0;5000.3000,2000.7200,-,-,-,5000.1200,-,-,-,-"; val m = Match(from = from); assertEquals(from, m.board.log); assertFalse(m.under)
        m.board.flick(1, 0f, 45f); m.flicked(); assertTrue(m.under); m.fresh(); assertEquals(from, m.board.log); assertFalse(m.under)
    }

    @Test fun `the flicks shown on the how-to-play page end as is said of them`() {
        val ends = LESSONS.map { l -> val b = Board.of(l.mine, l.theirs); assertTrue(b.flick(0, -l.x * POWER, -l.y * POWER)); rest(b); Triple(b.stones[0].out, b.left(ME) - l.mine.size, b.left(THEM) - l.theirs.size) }
        assertEquals(listOf(Triple(false, 0, 0), Triple(false, 0, -1), Triple(true, -1, 0)), ends)
    }

    /** The board new games begin with in the second part of tools/play.py (its FROM): one sure flick from the end, and yet one that a flick elsewhere and the computer's answer do not end. */
    @Test fun `the board the check on the emulator begins with ends with its first stone's flick, and with no other`() {
        val from = "1;0;5000.3200,3100.2400,6900.2400,2000.7200,8000.7200,5000.1400,-,-,-,-"; assertEquals(from, Board(from).log)
        // Pulled straight back, a little askew and a little more or less far, as a finger does: always won, with every stone of mine left.
        for (askew in -4..4) for (far in 19..25) { val b = Board(from); assertTrue(b.flick(0, askew * .25f * POWER, -far * POWER)); rest(b); assertEquals("$askew $far", ME, b.winner); assertEquals(EACH, b.left(ME)) }
        for (seed in 1..300) {
            val b = Board(from); val random = Random(seed); assertTrue(b.flick(3, (random.nextFloat() - .5f) * POWER, (7.5f + random.nextFloat()) * POWER)); rest(b); assertNull(b.winner); assertEquals(THEM, b.turn)
            val s = choose(b, 2, random)!!; assertTrue(b.flick(s.stone, s.vx, s.vy)); rest(b); assertNull("seed $seed", b.winner); assertEquals(ME, b.turn)
        }
    }
}
