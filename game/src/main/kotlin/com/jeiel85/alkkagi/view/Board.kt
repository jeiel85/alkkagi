package com.jeiel85.alkkagi.view

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.math.Interpolation
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.utils.Align
import com.jeiel85.alkkagi.core.Desk
import com.jeiel85.alkkagi.core.Event
import com.jeiel85.alkkagi.core.Kind
import com.jeiel85.alkkagi.core.Phase
import com.jeiel85.alkkagi.core.Piece
import com.jeiel85.alkkagi.core.Rules
import com.jeiel85.alkkagi.core.Run
import com.jeiel85.alkkagi.core.Stone
import com.jeiel85.alkkagi.core.Trick
import com.jeiel85.alkkagi.core.Way
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** The desk as it is seen, heard and felt: a finger pulls a stone back and lets go, things meet, teeter and fall to the floor far below. */
class Board(private val kit: Kit, private val ui: Ui, private val feel: Feel, private val slab: Slab, val run: Run, private val stone: Stone, private val eye: Int) {
    private val bits = Bits(kit); private val faces = Faces(kit); private val dice = Random(4); private val cam = OrthographicCamera()
    var time = 0f; private set
    /** Since the desk was won or the run lost. */
    var done = 0f; private set
    /** The first desk of the first run explains itself. */
    var taught = true
    /** Without the score and the like at the top: something is being chosen there. */
    var bare = false
    private val looks = HashMap<Int, Look>()
    private fun look(p: Piece) = looks.getOrPut(p.id) { Look(p.id) }
    /** Over the edge: first it tips, then it drops past the desk and grows small. */
    private class Drop(val p: Piece, var x: Float, var y: Float, val vx: Float, val vy: Float) { var age = 0f; var landed = false }
    private val drops = ArrayList<Drop>()
    private class Ring(val x: Float, val y: Float, val wide: Float, val color: Color, val life: Float) { var age = 0f }
    private val rings = ArrayList<Ring>()
    private class Bolt(val x0: Float, val y0: Float, val x1: Float, val y1: Float) { var age = 0f }
    private val bolts = ArrayList<Bolt>()
    private var shake = 0f; private var stop = 0f; private var pace = 1f; private var zoom = 1f; private var fx = 0f; private var fy = 0f; private var fist = -1f; private var struck = false
    private var sign = ""; private var signFor = 0f; private var signColor = Ink.RED; private var shownScore = 0f; private var gaugePop = 0f; private var scorePop = 0f; private var ready = false; private var enter = 0f

    // ---- Where things are
    private val k get() = min((ui.w - .16f) / Desk.W, (ui.high - 2.9f - ui.low - 1.75f) / Desk.H)
    private val ox get() = ui.w / 2 - Desk.W * k / 2
    private val oy get() = ui.low + 1.85f + max(0f, (ui.high - 2.9f - ui.low - 1.85f - Desk.H * k) / 2)
    fun sx(x: Float) = ox + x * k
    fun sy(y: Float) = oy + y * k
    private fun bx(x: Float) = (x - ox) / k
    private fun by(y: Float) = (y - oy) / k

    init { meet() }
    fun meet() { looks.clear(); drops.clear(); rings.clear(); bolts.clear(); held = null; done = 0f; zoom = 1f; fist = -1f; struck = false; run.events.clear(); signFor = 0f; ready = run.ready; enter = 0f; run.world.pieces.forEachIndexed { i, p -> look(p).born = -.25f - i * .09f } }
    fun again() { done = 0f; looks.keys.retainAll(run.world.pieces.map { it.id }.toSet()); say("다시 한 번!", Ink.RED, 1.1f); feel.sound("won", .7f, 1.2f) }

    // ---- The finger
    private var held: Piece? = null; private var tx = 0f; private var ty = 0f; private var notch = 0; private var from = 0f to 0f
    /** The flick that would be made now: as far as the finger has pulled, the other way. */
    private fun pull(): Triple<Float, Float, Float> { val dx = from.first - tx; val dy = from.second - ty; val l = hypot(dx, dy); if (l < .45f) return Triple(0f, 0f, 0f); val f = min(1f, l / REACH); val v = f * run.power; return Triple(dx / l * v, dy / l * v, f) }
    fun down(x: Float, y: Float) {
        if (run.phase != Phase.AIM || fist >= 0f || enter < .5f) return; val a = bx(x); val b = by(y); val near = run.world.stones.minByOrNull { hypot(it.x - a, it.y - b) } ?: return
        // (Whoever does not touch a stone pulls the nearest one, from wherever the finger is.)
        held = near; from = if (hypot(near.x - a, near.y - b) < 1.3f) near.x to near.y else a to b; tx = a; ty = b; notch = 0; feel.sound("tick", .5f, .8f); feel.knock(6, .2f)
    }
    fun drag(x: Float, y: Float) { if (held == null) return; tx = bx(x); ty = by(y); val n = (pull().third * 8).toInt(); if (n != notch) { if (n > notch) { feel.sound("tick", .35f + n * .05f, .8f + n * .1f); feel.knock(5, .15f + n * .05f) }; notch = n } }
    fun up() { val p = held ?: return; held = null; val (vx, vy, f) = pull(); if (f <= 0f) return; if (run.flick(p, vx, vy)) { feel.sound("flick", .4f + .6f * f, .9f + .3f * f); feel.knock(16, .3f + .5f * f); shake = max(shake, .12f * f); bits.dust(sx(p.x), sy(p.y), 5, 2.5f * f, DUST); see() } }
    fun cancel() { held = null }
    /** Takes the sign away. */
    fun hush() { signFor = 0f }
    fun bang() { if (run.phase == Phase.AIM && run.ready && fist < 0f) { held = null; fist = 0f; struck = false; feel.sound("whoosh", .8f, .8f) } }

    fun step(real: Float) {
        time += real; enter += real; bits.step(real); signFor = max(0f, signFor - real); shake = max(0f, shake - real * (1.4f + shake * 4f)); gaugePop = max(0f, gaugePop - real * 5f); scorePop = max(0f, scorePop - real * 5f); shownScore += (run.score - shownScore) * min(1f, real * 9f)
        rings.removeAll { it.age += real; it.age >= it.life }; bolts.removeAll { it.age += real; it.age > .28f }
        if (fist >= 0f) { fist += real; if (!struck && fist > .24f) { struck = true; run.bang(); see() }; if (fist > .85f) fist = -1f }
        // Time slows where something teeters at the edge, most of all the last one.
        val w = run.world; var goal = 1f; var focus: Piece? = null
        if (run.phase == Phase.ROLL) { val edge = w.pieces.filter { !it.shade && it.speed in .6f..14f && w.desk.inside(it.x, it.y) < .75f && w.desk.inside(it.x + it.vx * .08f, it.y + it.vy * .08f) < w.desk.inside(it.x, it.y) }; focus = edge.firstOrNull { !it.mine } ?: edge.firstOrNull(); if (focus != null) goal = if (!focus.mine && w.things.size == 1) .16f else if (focus.kind?.boss == true) .22f else .5f }
        if (stop > 0f) { stop -= real; goal = .05f }
        pace += (goal - pace) * min(1f, real * 18f); val dt = real * pace; val near = if (focus != null && goal < .3f) .72f else if (held != null) 1f - .03f * pull().third else 1f; zoom += (near - zoom) * min(1f, real * 6f)
        if (focus != null && goal < .3f) { fx += (sx(focus.x) - ui.w / 2 - fx) * min(1f, real * 7f); fy += (sy(focus.y) - ui.h / 2 - fy) * min(1f, real * 7f) } else { fx -= fx * min(1f, real * 5f); fy -= fy * min(1f, real * 5f) }
        run.step(dt); see()
        for (p in w.pieces) { val l = look(p); val aim = held; val t = if (aim != null && p !== aim) aim else if (p.mine) w.things.minByOrNull { hypot(it.x - p.x, it.y - p.y) } else w.stones.minByOrNull { hypot(it.x - p.x, it.y - p.y) }; val dx = (t?.x ?: p.x) - p.x; val dy = (t?.y ?: p.y) - p.y; val d = max(.01f, hypot(dx, dy)); if (l.born < 0f) l.born = min(.001f, l.born + real) else l.step(if (p.speed > .1f) dt else real, p, dx / d * .8f, dy / d * .8f) }
        for (d in drops) { d.age += real * min(1f, pace * 1.6f); d.x += d.vx * real * pace; d.y += d.vy * real * pace; val l = look(d.p); l.turn += real * pace * (if (d.vx > 0) -1 else 1) * 330f; if (!d.landed && d.age > FALL) { d.landed = true; val heavy = d.p.r * 1.4f; feel.sound("land", min(1f, .35f + heavy * .3f), 1.25f - heavy * .3f); bits.dust(below(d).first, below(d).second, 5, 1.2f, DUST, .8f) } }
        drops.removeAll { it.age > FALL + .5f }
        if (run.phase == Phase.WON || run.phase == Phase.LOST) { if (drops.none { !it.landed }) done += real }
    }

    /** Turns what has happened into what is seen, heard and felt. */
    private fun see() {
        if (run.events.isEmpty()) return; val list = ArrayList(run.events); run.events.clear()
        for (e in list) when (e) {
            is Event.Hit -> { val h = min(1f, e.hard / 16f); val x = sx(e.x); val y = sy(e.y); val b = e.b; for (p in listOfNotNull(e.a, b)) { if (!p.mine) feel.sound(sound(p.kind!!), .25f + .75f * h, 1.18f - p.r * .22f + dice.nextFloat() * .08f) else feel.sound("clack", .2f + .8f * h, .94f + dice.nextFloat() * .14f); if (h > .2f) look(p).hit = .5f + h * .6f }
                if (b == null) feel.sound("block", h); feel.knock((6 + 14 * h).toInt(), .2f + .6f * h); if (h > .18f) { bits.dust(x, y, (3 + 6 * h).toInt(), 2f + 4f * h, DUST, .8f); rings += Ring(x, y, .5f + 1.1f * h, Color.WHITE, .22f) }; if (h > .45f) { shake = max(shake, h * .3f); stop = max(stop, .03f + .05f * h); bits.splinters(x, y, (6 * h).toInt() + 2, 9f * h, Ink.GOLD, .9f) } }
            is Event.Fell -> { val p = e.p; val s = max(3f, p.speed); val a = if (p.speed > .3f) p.vx / p.speed to p.vy / p.speed else 0f to -1f; if (p.kind != Kind.BATTERY || run.world.desk.inside(p.x, p.y) < 0f) { drops += Drop(p, p.x, p.y, a.first * s * .8f, a.second * s * .8f); feel.sound(if (p.mine) "oops" else "fall", if (p.mine) .8f else .55f, 1.35f - p.r * .45f) }
                if (!p.mine) { val x = sx(p.x).coerceIn(1.2f, ui.w - 1.2f); val y = sy(p.y).coerceIn(ui.low + 2f, ui.high - 3.4f); if (e.gain > 0) bits.word("+${e.gain}", x, y, if (e.combo > 1) .72f else .54f, if (e.combo > 1) Ink.GOLD else Ink.PAPER); scorePop = 1f; feel.sound("got", .7f, min(1.9f, .9f + .16f * e.combo)); if (e.combo >= 2) { say(when (e.combo) { 2 -> "둘 한꺼번에!"; 3 -> "셋 와르르!"; 4 -> "넷 싹쓸이!"; else -> "${e.combo}개 대청소!" }, if (e.combo > 2) Ink.RED else Ink.BLUE, 1.1f); shake = max(shake, .2f + .08f * e.combo); bits.strips(x, y, 8 * e.combo, 1f, 11f) }; if (p.kind!!.boss) { shake = 1f; stop = .16f; bits.strips(ui.w / 2, ui.h * .6f, 60, 4f, 14f); feel.sound("boom", .9f, .8f); feel.knock(120, 1f) } } }
            is Event.Banded -> { feel.sound("band", .9f, .95f + dice.nextFloat() * .1f); rings += Ring(sx(e.p.x), sy(e.p.y), 1.2f, Ink.GREEN, .3f) }
            is Event.Burst -> { feel.sound("boom", if (e.mine) .75f else 1f, if (e.mine) 1.25f else .95f); shake = max(shake, .55f); stop = max(stop, .06f); val x = sx(e.x); val y = sy(e.y); rings += Ring(x, y, 2.6f, Ink.GOLD, .34f); bits.dust(x, y, 16, 8f, SMOKE, 1.7f); bits.splinters(x, y, 14, 15f, Ink.GOLD, 1.3f); feel.knock(60, .9f) }
            is Event.Split -> { feel.sound("soft", 1f, .8f); bits.splinters(sx(e.p.x), sy(e.p.y), 12, 8f, Ink.PAPER, 1.1f); looks.remove(e.p.id) }
            is Event.Zap -> { feel.sound("zap", .7f, .9f + dice.nextFloat() * .3f); bolts += Bolt(sx(e.from.x), sy(e.from.y), sx(e.to.x), sy(e.to.y)) }
            is Event.Gone -> bits.dust(sx(e.p.x), sy(e.p.y), 6, 1.6f, Color.WHITE, .9f)
            is Event.Act -> { val x = sx(e.p.x); val y = sy(e.p.y); when (e.p.kind!!.way) { Way.CHARGE -> feel.sound("grunt", .8f, 1.5f - e.p.r * .55f); Way.RING -> { feel.sound("alarm"); for (n in 1..3) rings += Ring(x, y, 2.5f * n, Ink.RED, .3f + .12f * n); shake = max(shake, .4f); feel.knock(90, .7f) }; Way.PULL -> { feel.sound("magnet"); rings += Ring(x, y, 6f, Ink.BLUE, .45f) }; Way.CALL -> { feel.sound("grunt", 1f, .6f); feel.sound("metal", .8f, .6f) } }; bits.dust(x, y, 6, 2.4f, DUST) }
            is Event.Came -> { look(e.p).born = 0f; feel.sound("pop", .7f, if (e.p.mine) 1f else .7f); rings += Ring(sx(e.p.x), sy(e.p.y), 1.2f, Color.WHITE, .3f) }
            is Event.Again -> { say("한 번 더!", Ink.GOLD, 1.1f); feel.sound("again"); feel.knock(30, .5f) }
            is Event.Banged -> { shake = 1f; stop = .1f; feel.sound("bang"); feel.knock(140, 1f); for (n in 1..3) rings += Ring(ui.w / 2, sy(6.5f), 3.2f * n, Color.WHITE, .25f + .1f * n); bits.dust(ui.w / 2, sy(6.5f), 22, 10f, DUST, 1.8f) }
            is Event.Back -> { feel.sound("pop", .9f, 1.3f); bits.word("돌아왔어요", ui.w / 2, ui.low + 2.6f, .5f, Ink.GREEN) }
            Event.Mine -> Unit
            Event.Theirs -> Unit
            is Event.Won -> { say(if (Rules.boss(run.desk)) "주인을 떨어뜨렸어요!" else "책상을 비웠어요!", Ink.GREEN, 9f); feel.sound("won"); bits.strips(ui.w / 2, ui.h * .55f, 46, 4f, 14f); feel.knock(60, .7f) }
            Event.Lost -> { say("알이 다 떨어졌어요", Ink.DARK, 9f); feel.sound("lost") }
        }
        if (run.ready && !ready) { feel.sound("full"); gaugePop = 1f }; ready = run.ready
        // The band's last hits may have come from things that are no longer there.
        val live = run.world.pieces.map { it.id }.toHashSet().also { s -> drops.forEach { s += it.p.id } }; looks.keys.retainAll(live)
    }
    private fun sound(k: Kind) = when (k) { Kind.ERASER, Kind.CAP -> "rubber"; Kind.BUTTON, Kind.PEBBLE -> "clack"; Kind.GARLIC, Kind.CLOVE, Kind.TOMATO, Kind.YAKGWA -> "soft"; Kind.ICE -> "glass"; Kind.SPRING -> "spring"; Kind.LID, Kind.KETTLE, Kind.IRON, Kind.CLOCK, Kind.LOCK -> "iron"; else -> "metal" }
    private fun say(s: String, color: Color, long: Float) { sign = s; signColor = color; signFor = long }

    // ---- What is seen
    fun draw() {
        val w = run.world; val r = time; cam.setToOrtho(false, ui.w, ui.h); cam.zoom = zoom; cam.position.set(ui.w / 2 + fx * (1 - zoom) * 2.4f + sin(r * 71f) * shake * .28f, ui.h / 2 + fy * (1 - zoom) * 2.4f + sin(r * 83f + 1) * shake * .28f, 0f); cam.update(); kit.batch.projectionMatrix = cam.combined
        // The floor lies far below: it moves less than the desk.
        val p = kit.picture("floor${run.place.ordinal}"); val z = max(ui.w / p.regionWidth, ui.h / p.regionHeight) * 1.12f; kit.draw(p, ui.w / 2 - (cam.position.x - ui.w / 2) * .5f, ui.h / 2 - (cam.position.y - ui.h / 2) * .5f, p.regionWidth * z, p.regionHeight * z)
        for (d in drops) if (d.age > TIP) fallen(d)
        slab.draw(w.desk, kit.picture("desk${run.place.ordinal}"), ox, oy, k, ui.px / zoom)
        for (b in w.desk.blocks) { val x = sx(b[0]); val y = sy(b[1]); val d = b[2] * 2.12f * k; kit.draw(kit.soft, x + .2f, y - .32f, d * 1.5f, d * 1.5f, 0f, Color.BLACK, .8f); ui.fit("block${min(2, run.place.ordinal)}", x, y, d, d) }
        val all = w.pieces.filter { look(it).born >= 0f }.sortedByDescending { it.y }; for (q in all) faces.shadow(q, sx(q.x), sy(q.y), k, jump(q))
        if (run.phase == Phase.AIM && fist < 0f) for (s in w.stones) { val t = 1 + .05f * sin(r * 5f); val d = (s.r * 2 + .34f) * k * t; ring(sx(s.x), sy(s.y), d, if (held == null || held === s) 1f else .3f, Ink.GOLD) }
        threat(); val hit = aim()
        for (q in all) faces.draw(q, stone, look(q), mood(q, hit), sx(q.x) + if (held === q) sin(r * 60f) * .02f * pull().third else 0f, sy(q.y) + jump(q) * k, k * (1 + jump(q) * .35f))
        for (q in all) if (!q.mine) count(q)
        for (d in drops) if (d.age <= TIP) { val t = d.age / TIP; faces.draw(d.p, stone, look(d.p), Mood.OUT, sx(d.x), sy(d.y), k * (1 + .12f * sin(t * MathUtils.PI))) }
        for (o in rings) { val t = o.age / o.life; ring(o.x, o.y, o.wide * 2 * Interpolation.pow2Out.apply(t), 1 - t, o.color, .16f * (1 - t) + .03f) }
        for (b in bolts) bolt(b); bits.draw(); fist(); bits.words(ui.px / zoom)
        kit.batch.projectionMatrix = ui.cam.combined; bottom(); if (!bare) head(); if (signFor > 0f) sign(); teach()
    }
    /** How high something hops: just before it runs, or as it is thrown up by the fist. */
    private fun jump(p: Piece): Float { val b = if (struck && fist in .24f..(.54f) && !p.mine) sin((fist - .24f) / .3f * MathUtils.PI) * .5f else 0f; return b + if (run.phase == Phase.AIM && !p.mine && p.wait <= 1 && p.speed < .1f) abs(sin(time * 7f + p.id)) * .05f else 0f }
    private fun mood(p: Piece, target: Piece?): Mood { val l = look(p); return when { l.hit > 0f && p.speed < 9f && !p.mine -> Mood.DIZZY; p === target -> Mood.SCARED; run.world.desk.inside(p.x, p.y) < p.r * .55f && (p.speed > .3f || p.mine) -> Mood.SCARED; p.mine && (p.speed > .5f || held === p) -> Mood.GLAD; !p.mine && (p.wait <= 1 || (run.phase == Phase.THEIRS && p.speed > .5f)) -> Mood.ANGRY; else -> Mood.CALM } }
    private fun ring(x: Float, y: Float, d: Float, alpha: Float, color: Color, wide: Float = .07f) { val n = 28; var px = x + d / 2; var py = y; for (i in 1..n) { val a = i * MathUtils.PI2 / n; val qx = x + MathUtils.cos(a) * d / 2; val qy = y + MathUtils.sin(a) * d / 2; kit.line(px, py, qx, qy, wide, color, alpha); px = qx; py = qy } }
    /** Something about to run at a stone shows whither. */
    private fun threat() { if (run.phase != Phase.AIM || held != null) return; for (p in run.world.things) if (p.wait <= 1 && p.kind!!.way == Way.CHARGE && look(p).born >= .9f) { val s = run.world.stones.minByOrNull { hypot(it.x - p.x, it.y - p.y) } ?: continue; val d = hypot(s.x - p.x, s.y - p.y); val n = max(1, ((d - p.r - s.r) / .34f).toInt()); for (i in 0 until n) { val t = (p.r + .15f + (i + time * 1.4f % 1f) * .34f) / d; if (t < 1 - s.r / d) kit.draw(kit.disc, sx(MathUtils.lerp(p.x, s.x, t)), sy(MathUtils.lerp(p.y, s.y, t)), .13f, .13f, 0f, Ink.RED, .85f) } } }
    /** The way of the flick that would be made now, what it meets, and whither that goes. Says what is met. */
    private fun aim(): Piece? {
        val p = held ?: return null; val (vx, vy, f) = pull(); val x = sx(p.x); val y = sy(p.y); if (f <= 0f) return null
        val dx = vx / hypot(vx, vy); val dy = vy / hypot(vx, vy); val hot = if (f < .5f) HEAT[0].cpy().lerp(HEAT[1], f * 2) else HEAT[1].cpy().lerp(HEAT[2], f * 2 - 1); val back = f * REACH * .8f * k
        kit.line(x, y, x - dx * back, y - dy * back, .30f, Ink.DARK, .8f); kit.line(x, y, x - dx * back, y - dy * back, .18f, hot); kit.draw(kit.disc, x - dx * back, y - dy * back, .62f, .62f, 0f, Ink.DARK, .8f); kit.draw(kit.disc, x - dx * back, y - dy * back, .48f, .48f, 0f, hot)
        val (at, hit) = run.world.path(p, vx, vy); var px = at[0]; var py = at[1]; var run0 = time * 2f % 1f * .42f
        for (i in 2 until at.size step 2) { val qx = at[i]; val qy = at[i + 1]; val l = hypot(qx - px, qy - py); while (run0 < l) { val t = run0 / l; kit.draw(kit.disc, sx(MathUtils.lerp(px, qx, t)) + .02f, sy(MathUtils.lerp(py, qy, t)) - .03f, .17f, .17f, 0f, Ink.DARK, .55f); kit.draw(kit.disc, sx(MathUtils.lerp(px, qx, t)), sy(MathUtils.lerp(py, qy, t)), .14f, .14f, 0f, Ink.PAPER); run0 += .42f }; run0 -= l; px = qx; py = qy }
        ring(sx(px), sy(py), p.r * 2 * k, .9f, if (hit == null && run.world.desk.inside(px, py) < 0f) Ink.RED else Ink.PAPER, .06f)
        if (hit != null) { val hx = hit.x - px; val hy = hit.y - py; val l = max(.01f, hypot(hx, hy)); arrow(hit.x + hx / l * hit.r, hit.y + hy / l * hit.r, hx / l, hy / l, .9f + .75f * min(2, eye), Ink.GOLD)
            if (eye >= 3) { val c = run.world.copy(); c.flick(c.pieces.first { it.id == p.id }, vx, vy); c.settle(); c.pieces.firstOrNull { it.id == p.id }?.let { ring(sx(it.x), sy(it.y), it.r * 2 * k, .5f, Ink.GREEN) } } }
        return hit
    }
    private fun arrow(x: Float, y: Float, dx: Float, dy: Float, long: Float, color: Color) { val x1 = sx(x + dx * long); val y1 = sy(y + dy * long); for ((w, c) in arrayOf(.2f to Ink.DARK, .11f to color)) { kit.line(sx(x), sy(y), x1, y1, w, c, .95f); for (m in intArrayOf(-1, 1)) kit.line(x1 + dx * .04f, y1 + dy * .04f, x1 - (dx * .7f - dy * .6f * m) * .36f, y1 - (dy * .7f + dx * .6f * m) * .36f, w, c, .95f) } }
    /** How many turns until it acts, on a slip of paper beside it. */
    private fun count(p: Piece) { if (run.phase != Phase.AIM || look(p).born < 1f) return; val now = p.wait <= 1; val x = sx(p.x + p.r * .78f); val y = sy(p.y + p.r * .82f) + jump(p); val d = if (now) .56f + .05f * sin(time * 9f) else .44f; kit.draw(kit.disc, x + .03f, y - .04f, d, d, 0f, Color.BLACK, .5f); kit.draw(kit.disc, x, y, d, d, 0f, if (now) Ink.RED else Ink.PAPER); ui.title(if (now) "!" else "${p.wait}", x, y, d * .62f, if (now) Ink.PAPER else Ink.DARK) }
    private fun below(d: Drop): Pair<Float, Float> { val t = ((d.age - TIP) / (FALL - TIP)).coerceIn(0f, 1f); val e = t * t; val x = sx(d.x); val y = sy(d.y) - e * 1.1f; return MathUtils.lerp(x, ui.w / 2 + (x - ui.w / 2) * .92f, e) to MathUtils.lerp(y, ui.h / 2 + (y - ui.h / 2) * .92f, e) }
    private fun fallen(d: Drop) { val t = ((d.age - TIP) / (FALL - TIP)).coerceIn(0f, 1f); val z = MathUtils.lerp(1.05f, .26f, 1 - (1 - t) * (1 - t)); val (x, y) = below(d); val gone = ((d.age - FALL) / .5f).coerceIn(0f, 1f); faces.draw(d.p, stone, look(d.p), Mood.OUT, x, y, k * z, 1 - gone); if (t > .4f) kit.draw(kit.soft, x, y, d.p.r * 2.6f * k * z, d.p.r * 2.6f * k * z, 0f, Color.BLACK, (t - .4f) * .5f * (1 - gone)) }
    private fun bolt(b: Bolt) { val a = 1 - b.age / .28f; var x = b.x0; var y = b.y0; val n = 7; for (i in 1..n) { val t = i / n.toFloat(); val j = if (i == n) 0f else .34f; val qx = MathUtils.lerp(b.x0, b.x1, t) + (dice.nextFloat() - .5f) * j * 2; val qy = MathUtils.lerp(b.y0, b.y1, t) + (dice.nextFloat() - .5f) * j * 2; kit.line(x, y, qx, qy, .18f, Ink.GOLD, a * .6f); kit.line(x, y, qx, qy, .07f, Color.WHITE, a); x = qx; y = qy } }
    private fun fist() { if (fist < 0f) return; val z = if (fist < .24f) MathUtils.lerp(2.6f, 1f, Interpolation.pow3In.apply(fist / .24f)) else 1f + Interpolation.pow2In.apply(((fist - .45f) / .4f).coerceIn(0f, 1f)) * 1.2f; val a = min(1f, fist * 8f) * (1 - ((fist - .55f) / .3f).coerceIn(0f, 1f)); val y = sy(6.3f) - (z - 1) * 2.5f; kit.draw(kit.soft, ui.w / 2 + z * .5f, y - z * .9f, 6.4f * z, 6.4f * z, 0f, Color.BLACK, .75f * a / z); ui.fit("fist", ui.w / 2, y, 5f * z, 5.4f * z, alpha = a) }

    // ---- Round the desk
    private fun head() {
        val h = ui.h - ui.high + 1.95f; kit.draw(kit.picture("band"), ui.w / 2, ui.h - h / 2, ui.w + .5f, h); val y = ui.high - .52f; ui.title("${run.desk}번째 책상", .42f, y, .54f, Ink.DARK, Align.left, within = 3.2f); ui.words(Words.name(run.place) + if (run.lap > 0) " · ${run.lap + 1}바퀴" else "", .42f, y - .62f, .36f, Ink.CARD, Align.left, within = 3f)
        // Five desks to a place, the last with its owner.
        val at = (run.desk - 1) % Rules.DESKS; for (n in 0 until Rules.DESKS) { val x = ui.w / 2 + (n - 2) * .62f; val d = if (n == Rules.DESKS - 1) .46f else .32f; kit.draw(kit.disc, x, y + .02f, d + .1f, d + .1f, 0f, Ink.DARK); kit.draw(kit.disc, x, y + .02f, d, d, 0f, if (n < at) Ink.GREEN else if (n == at) Ink.GOLD else Ink.PAPER); if (n == Rules.DESKS - 1) ui.title("!", x, y + .02f, .3f, if (n == at) Ink.DARK else Ink.RED) }
        ui.title("%,d".format((shownScore + .5f).toInt()), ui.w - 1.55f, y, .54f * (1 + scorePop * .16f), Ink.DARK, Align.right, within = 2.3f)
        val had = Trick.entries.filter { run[it] > 0 }; for ((n, t) in had.withIndex()) { val x = ui.w - 1.85f - (had.size - 1 - n) * min(.66f, (ui.w - 5.4f) / had.size); ui.fit("trick${t.ordinal}", x, y - .68f, .64f, .64f) }
    }
    private fun bottom() {
        val y = ui.low + .92f; kit.batch.setColor(Ink.NIGHT.r, Ink.NIGHT.g, Ink.NIGHT.b, .8f); kit.batch.draw(kit.fade, 0f, ui.low + 2.4f, ui.w, -2.4f - ui.low)
        // What is left in the pouch.
        for (n in 0 until run.pouch) ui.fit("stone${stone.ordinal}", .85f + n * .72f, y, .92f, .92f); ui.words(if (run.pouch > 0) "남은 알 ${run.pouch}" else "남은 알이 없어요", .42f, y - .72f, .32f, Ink.CREAM, Align.left)
        val x = ui.w - 1.35f; val f = run.gauge / run.full.toFloat(); val on = run.ready && run.phase == Phase.AIM; val z = 1.62f * (1 + gaugePop * .3f + if (run.ready) .05f * sin(time * 8f) else 0f)
        if (on) { ui.spot("쾅", x - 1.25f, ui.low, 2.5f, 2.3f) { bang() }; kit.draw(kit.soft, x, y + .15f, 3.6f, 3.6f, 0f, Ink.GOLD, .7f) }
        kit.plate(x - 3.75f, y - .24f, 2.75f, .48f, .2f, Ink.NIGHT, .85f); if (f > .06f) kit.plate(x - 3.69f, y - .18f, 2.63f * f, .36f, .16f, if (run.ready) Ink.GOLD else Ink.RED); ui.fit("fist", x, y + .12f, z, z, if (run.ready) Color.WHITE else Ink.ASH); ui.title(if (run.ready) "쾅!" else "책상 쾅", x - 2.35f, y + .56f, if (run.ready) .5f else .34f, if (run.ready) Ink.GOLD else Ink.CREAM, shade = Ink.NIGHT)
    }
    private fun sign() { val y = ui.high - 3.1f; val a = min(1f, signFor * 5f); kit.draw(kit.picture("tape"), ui.w / 2 + .08f, y - .12f, 7.8f, 1.45f, -1.5f, Ink.NIGHT, .5f * a); kit.draw(kit.picture("tape"), ui.w / 2, y, 7.8f, 1.45f, -1.5f, signColor, a); ui.title(sign, ui.w / 2, y, .8f, if (signColor === Ink.GOLD) Ink.DARK else Ink.PAPER, alpha = a, within = 6.8f) }
    /** What the first desks have to say, with a finger that shows it. */
    private fun teach() {
        if (taught || run.phase != Phase.AIM || run.desk > 2 || signFor > 0f) return
        val t = when { run.desk == 1 && run.flicks == 0 -> "알을 뒤로 당겼다 놓으면 튕겨 나가요"; run.desk == 1 && run.flicks < 3 -> "물건을 책상 밖으로 떨어뜨려요"; run.desk == 2 && run.flicks == 0 -> "숫자는 물건이 덤벼들 때까지 남은 차례예요"; run.desk == 2 && run.flicks == 1 -> "한 번에 둘을 떨어뜨리면 한 번 더 튕겨요"; else -> return }
        ui.panel(ui.w / 2, ui.high - 3f, 8.8f, 1f, Ink.PAPER); ui.words(t, ui.w / 2, ui.high - 3f, .42f, Ink.DARK, within = 8f)
        if (run.flicks == 0 && run.desk == 1 && held == null) { val s = run.world.stones.minByOrNull { abs(it.x - 5f) + abs(it.y - 2f) } ?: return; val c = time % 2f; val f = Interpolation.pow2Out.apply((c / 1.1f).coerceIn(0f, 1f)); val a = if (c < 1.2f) 1f else max(0f, 1 - (c - 1.2f) * 5f); val x = sx(s.x); val y = sy(s.y) - f * 1.9f; kit.line(sx(s.x), sy(s.y), x, y, .14f, Ink.GOLD, a); ui.fit("hand", x + .75f, y - .85f, 2f, 2f, alpha = a) }
    }
    /** For tools/play.py: whose turn it is, and where stones and things lie, in parts of the screen. */
    val where get() = "at " + run.world.stones.joinToString(",") { spot(it) } + " of " + run.world.things.joinToString(",") { spot(it) }
    private fun spot(p: Piece) = "%.3f:%.3f".format(java.util.Locale.ROOT, sx(p.x) / ui.w, 1 - sy(p.y) / ui.h)
    /** The finger's way for a flick, for whoever plays by itself: from the stone to where it is let go. */
    fun back(p: Piece, vx: Float, vy: Float) = sx(p.x - vx / run.power * REACH) to sy(p.y - vy / run.power * REACH)

    private companion object {
        /** How far the finger pulls for the hardest flick; how long something tips, and falls. */
        const val REACH = 3.3f; const val TIP = .13f; const val FALL = 1.05f
        val DUST: Color = Color.valueOf("E8D8C0"); val SMOKE: Color = Color.valueOf("6A5E62"); val HEAT = arrayOf(Color.valueOf("7FB069"), Color.valueOf("FFC65A"), Color.valueOf("E0402C"))
    }
}
