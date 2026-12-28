package com.jeiel85.alkkagi

import com.badlogic.gdx.ApplicationListener
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration
import com.badlogic.gdx.files.FileHandle
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.PixmapIO
import com.badlogic.gdx.graphics.glutils.FrameBuffer
import com.jeiel85.alkkagi.core.Bot
import com.jeiel85.alkkagi.core.Phase
import com.jeiel85.alkkagi.core.Player
import com.jeiel85.alkkagi.core.Shot
import com.jeiel85.alkkagi.view.Bare
import com.jeiel85.alkkagi.view.Game
import com.jeiel85.alkkagi.view.Over
import com.badlogic.gdx.math.Interpolation
import java.util.zip.Deflater
import kotlin.math.min

private val SIZE = (System.getenv("SIZE") ?: "540x1200").split("x").map { it.toInt() }
private val WIDE = SIZE[0]
private val TALL = SIZE[1]

/**
 * No words: the game in a window. "film <folder> <seed> <from> <until> <every> [desk]": the game plays itself without a window,
 * and what is seen between two moments (in seconds) is saved every so many seconds, 540x1200 each (or as large as SIZE=1080x1920 in the environment says). With a desk (1, 2, ...), the moments count from its beginning, and a trick was learned after each before.
 * "pages <folder>": every screen once, as after some runs.
 * "monkey <seed> <minutes>": everything is pressed at random, to see whether something breaks (Monkey.kt).
 */
fun main(args: Array<String>) {
    val config = Lwjgl3ApplicationConfiguration(); config.setTitle("알까기")
    if (args.isEmpty()) { config.setWindowedMode(486, 1080); config.setForegroundFPS(60); Lwjgl3Application(Game(Bare("desktop", false)), config); return }
    config.setInitialVisible(false); config.setWindowedMode(270, 600); config.disableAudio(true)
    if (args[0] == "monkey") monkey(args[1].toInt(), args[2].toFloat(), "3;4870;11;9;99999;1,0,2,1,0;1,1,0,0,0,0;1;41,38,22,17,3,12,30,9,14,6,1,4,2,0,3,0,0,0,0,0,0", WIDE, TALL, config) else if (args[0] == "pages") pages(args[1], config) else film(args[1], args[2].toInt(), args[3].toFloat(), args[4].toFloat(), args[5].toFloat(), args.getOrNull(6)?.toInt() ?: 1, config)
}
/** The hand that plays: it thinks as the skilled bot does, pulls a stone back like a finger, and learns the first thing offered. */
private class Hand(val game: Game, seed: Int) {
    private val player = Player(Bot.SKILLED, seed); private var held = 0f; private var shot: Shot? = null
    fun step(dt: Float) {
        val b = game.board ?: return; val r = b.run; held += dt
        if (game.over == Over.LEARN) { if (held > 1.6f) { held = 0f; game.ui.places.split("|").firstOrNull { it.startsWith("재주") }?.let { game.ui.tap(it.substringBefore(":")) } }; return }
        if (game.over != Over.NONE || r.phase != Phase.AIM) { held = 0f; shot = null; return }
        val s = shot; if (s == null) { if (held > .7f) { held = 0f; if (r.ready) game.ui.tap("쾅") else { shot = player.shot(r); shot?.let { b.down(b.sx(it.stone.x), b.sy(it.stone.y)) } } }; return }
        val (x, y) = b.back(s.stone, s.vx, s.vy); val f = Interpolation.pow2Out.apply(min(1f, held / .5f)); val x0 = b.sx(s.stone.x); val y0 = b.sy(s.stone.y); b.drag(x0 + (x - x0) * f, y0 + (y - y0) * f); if (held > .8f) { b.up(); held = 0f; shot = null }
    }
    fun reach(desk: Int) { val b = game.board!!; val r = b.run; if (desk > 1) { repeat(min(desk - 1, 12)) { r.offers().firstOrNull()?.let(r::add) }; r.skip(desk) }; b.meet() }
}
private fun shoot(buffer: FrameBuffer, path: String) { buffer.begin(); val p = Pixmap.createFromFrameBuffer(0, 0, WIDE, TALL); buffer.end(); PixmapIO.writePNG(FileHandle(path), p, Deflater.BEST_SPEED, true); p.dispose() }

private fun film(out: String, seed: Int, from: Float, until: Float, every: Float, desk: Int, config: Lwjgl3ApplicationConfiguration) {
    val game = Game(Bare()).also { it.seed = seed; it.tick = 1f / 60; it.wide = WIDE; it.tall = TALL }
    Lwjgl3Application(object : ApplicationListener by game {
        override fun render() {
            game.start(); game.board!!.taught = desk > 1; val hand = Hand(game, seed); hand.reach(desk); val buffer = FrameBuffer(Pixmap.Format.RGBA8888, WIDE, TALL, false); var n = 0; var next = from; var t = 0f; val run = game.board!!.run
            while (t < until) { hand.step(1f / 60); buffer.begin(); game.render(); buffer.end(); if (t >= next) { next += every; shoot(buffer, "$out/%03d.png".format(n++)) }; t += 1f / 60 }
            println("$n pictures, desk ${run.desk}, ${run.phase}, stones ${run.stones}, things ${run.world.things.size}, score ${run.score}, most at once ${run.bestCombo}"); buffer.dispose(); Gdx.app.exit()
        }
    }, config)
}

private fun pages(out: String, config: Lwjgl3ApplicationConfiguration) {
    val host = Bare("0.3.0").also { it.write("save", "3;4870;11;9;214;1,0,2,1,0;1,1,0,0,0,0;1;41,38,22,17,3,12,30,9,14,6,1,4,2,0,3,0,0,0,0,0,0"); it.write("goals", "1;1,1,1,1,1,0,1,0,0" + ",0".repeat(21) + ";5,7,8;0,0,2") }
    val game = Game(host).also { it.tick = 1f / 60; it.wide = WIDE; it.tall = TALL; it.seed = 11 }
    Lwjgl3Application(object : ApplicationListener by game {
        override fun render() {
            val buffer = FrameBuffer(Pixmap.Format.RGBA8888, WIDE, TALL, false); var n = 0; val hand = Hand(game, 3)
            fun wait(s: Float, play: Boolean = false) { var t = 0f; while (t < s) { if (play) hand.step(1f / 60); buffer.begin(); game.render(); buffer.end(); t += 1f / 60 } }
            fun shot(name: String, after: Float = 1f) { wait(after); shoot(buffer, "$out/%02d-$name.png".format(n++)) }
            shot("logo", .7f); wait(2.4f); shot("title"); game.show(Over.SHOP); shot("gear", .3f); game.ui.tap("알"); shot("stones", .3f)
            for (o in listOf(Over.GOALS, Over.BOOK, Over.SETTINGS, Over.HOW, Over.CREDITS, Over.WIPE)) { game.show(o); shot(o.name.lowercase(), .3f) }
            game.show(Over.NONE); wait(.1f); game.ui.tap("게임 시작"); wait(5f, true); game.show(Over.PAUSE); shot("pause", .3f); game.show(Over.NONE)
            val run = game.board!!.run; var t = 0f; while (game.over != Over.LEARN && !run.lost && t < 120f) { wait(.25f, true); t += .25f }; shot("learn", .8f)
if (run.phase == Phase.WON) run.next(); game.show(Over.NONE); t = 0f; while (!run.lost && t < 200f) { if (run.phase == Phase.AIM) run.flick(run.world.stones.first(), 0f, -17f); if (run.phase == Phase.WON) run.next(); run.step(.05f); t += .05f }; wait(3.5f); shot("lost", .8f); game.ui.tap("끝내기"); shot("result", 1.6f); println("$n pages"); buffer.dispose(); Gdx.app.exit()
        }
    }, config)
}
