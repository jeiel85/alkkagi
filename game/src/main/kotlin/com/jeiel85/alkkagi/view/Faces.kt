package com.jeiel85.alkkagi.view

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.math.MathUtils
import com.jeiel85.alkkagi.core.Kind
import com.jeiel85.alkkagi.core.Piece
import com.jeiel85.alkkagi.core.Stone
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class Mood { CALM, /** It is aimed at, or stands at the edge. */ SCARED, /** It acts with the next turn. */ ANGRY, /** It was hit. */ DIZZY, /** It falls. */ OUT, /** It flies along. */ GLAD }

/** What a thing is doing with its eyes and limbs; kept from frame to frame. */
class Look(seed: Int) {
    /** The black of its eyes rolls about as in glued-on toy eyes: -1 to 1. */
    var ex = 0f; var ey = 0f; private var evx = 0f; private var evy = 0f; private var lvx = 0f; private var lvy = 0f
    var turn = 0f; var hit = 0f; var born = 0f; var swing = seed * 1.7f; private var blink = 1f + seed % 5; val shut get() = blink < .12f
    /** `tx`, `ty`: which way it looks. */
    fun step(dt: Float, p: Piece, tx: Float, ty: Float) {
        born = min(1f, born + dt * 4f); hit = max(0f, hit - dt); blink -= dt; if (blink < 0f) blink = 1.8f + abs(sin(swing * 7f)) * 3f
        val moving = p.speed > .1f; swing += dt * if (moving) 16f else 5f
        if (moving) turn = (turn + p.spin * dt) % 360f else { if (turn > 180f) turn -= 360f; if (turn < -180f) turn += 360f; turn -= turn * min(1f, dt * 9f) }
        val ax = (p.vx - lvx).coerceIn(-9f, 9f); val ay = (p.vy - lvy).coerceIn(-9f, 9f); lvx = p.vx; lvy = p.vy
        evx += -ax * 2.2f + ((tx - ex) * 70f - evx * 7f) * dt; evy += -ay * 2.2f + ((ty - ey) * 70f - evy * 7f) * dt; ex += evx * dt; ey += evy * dt
        val l = hypot(ex, ey); if (l > 1f) { ex /= l; ey /= l; val o = evx * ex + evy * ey; if (o > 0) { evx -= 1.6f * o * ex; evy -= 1.6f * o * ey } }
    }
}

/** Draws the things: photographs of small objects with toy eyes glued on and limbs drawn with a marker. */
class Faces(private val kit: Kit) {
    private var cx = 0f; private var cy = 0f; private var c = 1f; private var s = 0f; private var k = 1f; private var fade = 1f
    private fun x(lx: Float, ly: Float) = cx + (lx * c - ly * s) * k
    private fun y(lx: Float, ly: Float) = cy + (lx * s + ly * c) * k
    private fun pen(x0: Float, y0: Float, x1: Float, y1: Float, wide: Float, ink: Color) = kit.line(x(x0, y0), y(x0, y0), x(x1, y1), y(x1, y1), wide * k, ink, fade)
    /** A limb: an elbow or knee between two ends, dark round white, so that it shows on any desk. */
    /** The smallest things have thinner limbs. */
    private var slim = 1f
    private fun limb(x0: Float, y0: Float, x1: Float, y1: Float, x2: Float, y2: Float) { for ((w, ink) in arrayOf(.145f * slim to Ink.DARK, .085f * slim to Ink.PAPER)) { pen(x0, y0, x1, y1, w, ink); pen(x1, y1, x2, y2, w, ink); val d = w * k; kit.draw(kit.disc, x(x1, y1), y(x1, y1), d, d, 0f, ink, fade); val h = d * 1.7f; kit.draw(kit.disc, x(x2, y2), y(x2, y2), h, h, 0f, ink, fade) } }

    fun shadow(p: Piece, x: Float, y: Float, k: Float, up: Float = 0f) { val d = p.r * 2.5f * k; kit.draw(kit.soft, x + (.10f + up * .5f) * k, y - (.16f + up * .7f) * k, d * 1.12f, d * 1.08f, 0f, Color.BLACK, .75f / (1 + up)) }
    fun draw(p: Piece, stone: Stone, l: Look, mood: Mood, x: Float, y: Float, unit: Float, alpha: Float = 1f) {
        cx = x; cy = y; val pop = if (l.born < 1f) MathUtils.lerp(.2f, 1f, l.born) + sin(l.born * MathUtils.PI) * .25f else 1f; k = unit * pop; fade = alpha; c = MathUtils.cosDeg(l.turn); s = MathUtils.sinDeg(l.turn); val r = p.r; slim = if (r < .4f) .74f else 1f; val w = sin(l.swing); val boss = p.kind?.boss == true
        // Limbs, beneath the thing itself.
        if (!p.mine && !p.shade) { val a = r * .86f; val n = min(.62f, .26f + r * .3f); val run = p.speed > .6f && mood != Mood.DIZZY
            for (m in intArrayOf(-1, 1)) {
                val step = if (run) w * m * .16f else 0f; limb(m * r * .38f, -a * .82f, m * (r * .42f + .03f), -a - n * .42f + step, m * (r * .42f + .14f), -a - n * .62f + step)
                when (mood) { Mood.SCARED, Mood.OUT -> limb(m * a, r * .1f, m * (a + n * .55f), r * .35f, m * (a + n * .5f + w * .1f), r * .4f + n * .8f); Mood.ANGRY -> limb(m * a, r * .1f, m * (a + n * .7f), r * .05f, m * (a + n * .1f), -r * .38f); Mood.DIZZY -> limb(m * a, 0f, m * (a + n * .6f), w * .12f * m, m * (a + n), -.05f + w * .2f * m); else -> limb(m * a, 0f, m * (a + n * .42f), -n * .34f, m * (a + n * .5f), -n * .75f + w * .04f) }
            } }
        val pic = kit.picture(if (p.mine) "stone${stone.ordinal}" else p.kind!!.name.lowercase()); val z = r * (if (p.kind == Kind.CLOVE) 2.75f else 2.1f) * k / max(pic.regionWidth, pic.regionHeight); kit.draw(pic, x, y, pic.regionWidth * z, pic.regionHeight * z, l.turn, Color.WHITE, alpha * if (p.shade) .5f else 1f)
        if (p.shade) return
        // The eyes, larger on small things.
        val e = if (boss) r * .27f else if (r < .4f) r * .33f else max(.15f, r * .30f); val gap = e * 1.08f; val up = r * .12f; val ink = if (p.mine && stone == Stone.GO || p.kind in DARK) Ink.PAPER else Ink.DARK
        for (m in intArrayOf(-1, 1)) { val ox = m * gap; val px = x(ox, up); val py = y(ox, up); val d = 2 * e * k
            if (mood == Mood.OUT) { kit.draw(kit.disc, px, py, d * 1.12f, d * 1.12f, 0f, Ink.DARK, alpha); kit.draw(kit.disc, px, py, d, d, 0f, Color.WHITE, alpha); for (q in intArrayOf(-1, 1)) pen(ox - e * .55f, up - e * .55f * q, ox + e * .55f, up + e * .55f * q, e * .28f, Ink.DARK); continue }
            kit.draw(kit.disc, px + .02f * k, py - .03f * k, d * 1.16f, d * 1.16f, 0f, Ink.DARK, alpha * .9f); kit.draw(kit.disc, px, py, d, d, 0f, Color.WHITE, alpha)
            if (l.shut && mood == Mood.CALM) { kit.draw(kit.disc, px, py, d, d, 0f, LID, alpha); pen(ox - e * .8f, up, ox + e * .8f, up, e * .2f, Ink.DARK); continue }
            val b = when (mood) { Mood.SCARED -> .42f; Mood.GLAD -> .72f; else -> .58f }; val dizzy = mood == Mood.DIZZY; val gx = if (dizzy) MathUtils.cos(l.swing * 2.2f + m) * .8f else l.ex; val gy = if (dizzy) MathUtils.sin(l.swing * 2.2f + m) * .8f else l.ey; val far = e * (1 - b) * .92f * k
            kit.draw(kit.disc, px + gx * far, py + gy * far, d * b, d * b, 0f, Ink.DARK, alpha); kit.draw(kit.disc, px - d * .2f, py + d * .22f, d * .2f, d * .2f, 0f, Color.WHITE, alpha * .95f)
        }
        val by = up + e * 1.42f; when (mood) { Mood.ANGRY -> for (m in intArrayOf(-1, 1)) pen(m * gap * .25f, by - e * .32f, m * (gap + e * .9f), by + e * .42f, e * .34f, ink); Mood.SCARED, Mood.OUT -> for (m in intArrayOf(-1, 1)) pen(m * gap * .4f, by + e * .5f, m * (gap + e * .8f), by + e * .05f, e * .26f, ink); Mood.GLAD -> for (m in intArrayOf(-1, 1)) pen(m * gap * .3f, by - e * .05f, m * (gap + e * .7f), by + e * .2f, e * .3f, ink); else -> Unit }
        val my = up - e * 1.75f; val q = e * .24f
        when (mood) {
            Mood.CALM -> pen(-e * .5f, my, e * .5f, my + e * .05f, q, ink)
            Mood.ANGRY -> { pen(-e * .7f, my - e * .25f, 0f, my + e * .15f, q, ink); pen(0f, my + e * .15f, e * .7f, my - e * .25f, q, ink) }
            Mood.GLAD -> { pen(-e * .7f, my + e * .25f, -e * .2f, my - e * .15f, q, ink); pen(-e * .2f, my - e * .15f, e * .2f, my - e * .15f, q, ink); pen(e * .2f, my - e * .15f, e * .7f, my + e * .25f, q, ink) }
            Mood.DIZZY -> for (n in 0..3) pen((n - 2) * e * .42f, my + (if (n % 2 == 0) 1 else -1) * e * .14f, (n - 1) * e * .42f, my - (if (n % 2 == 0) 1 else -1) * e * .14f, q, ink)
            else -> { val o = e * if (mood == Mood.OUT) 1.0f else .72f; kit.draw(kit.disc, x(0f, my - e * .1f), y(0f, my - e * .1f), o * k * 1.25f, o * k * 1.45f, l.turn, Ink.DARK, alpha); kit.draw(kit.disc, x(0f, my - e * .28f), y(0f, my - e * .28f), o * k * .75f, o * k * .6f, l.turn, Ink.RED, alpha) }
        }
    }
    private companion object { val LID: Color = Color.valueOf("D8C4B0"); val DARK = setOf(Kind.CAP, Kind.CLOCK, Kind.NUT, Kind.LOCK, Kind.IRON, Kind.MAGNET, Kind.YAKGWA, Kind.TOMATO, Kind.KETTLE) }
}
