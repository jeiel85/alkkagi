package com.jeiel85.alkkagi.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** What the game asks to hear. The screen knows only this, so that it can be drawn where nothing can sound (the previews). */
interface Sounds {
    /** A stone is let go. */
    fun flick()
    /** Two stones meet: from 0 (a touch) to 1 (as hard as can be). */
    fun tok(hard: Float)
    /** A stone leaves the board. */
    fun out()
    fun won()
    fun lost()
}

/** Stones on wood and a few notes, made here instead of shipped as files. */
class Sound(context: Context) : Sounds {
    var on = true
    private val pool = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
    ).build()
    private val dir = context.cacheDir
    @Volatile private var snap: Int? = null
    @Volatile private var click: Int? = null
    @Volatile private var thud: Int? = null
    @Volatile private var up: Int? = null
    @Volatile private var down: Int? = null

    init {
        // Making the waves takes a moment on a slow phone, so the game starts without waiting for them.
        thread(name = "sound", priority = Thread.MIN_PRIORITY) {
            snap = load("snap-v1", .12) { t -> (sin(2 * PI * 760 * t) * exp(-85 * t) + .4 * sin(2 * PI * 1900 * t) * exp(-140 * t)) * (t / .001).coerceAtMost(1.0) * .5 }
            // Stone on stone: bright and very short.
            click = load("click-v1", .16) { t -> (sin(2 * PI * 2150 * t) * exp(-75 * t) + .6 * sin(2 * PI * 3400 * t) * exp(-120 * t) + .35 * sin(2 * PI * 980 * t) * exp(-55 * t)) * (t / .0006).coerceAtMost(1.0) * .5 }
            // Off the board onto the cloth: low and soft.
            thud = load("thud-v1", .3) { t -> sin(2 * PI * (170 - 220 * t) * t) * exp(-17 * t) * (t / .003).coerceAtMost(1.0) * .7 }
            /** A soft struck note. */
            fun note(t: Double, at: Double, pitch: Double) = if (t < at) 0.0 else (t - at).let { d -> (sin(2 * PI * pitch * d) + .3 * sin(4 * PI * pitch * d)) * exp(-4.5 * d) * (d / .004).coerceAtMost(1.0) }
            up = load("up-v1", 1.6) { t -> (note(t, 0.0, 523.3) + note(t, .16, 659.3) + note(t, .32, 784.0)) * .26 }
            down = load("down-v1", 1.4) { t -> (note(t, 0.0, 440.0) + note(t, .22, 349.2)) * .26 }
        }
    }

    override fun flick() = play(snap, .5f)
    override fun tok(hard: Float) = play(click, .12f + .78f * hard.coerceIn(0f, 1f))
    override fun out() = play(thud, .55f)
    override fun won() = play(up, .55f)
    override fun lost() = play(down, .5f)
    fun release() = pool.release()

    private fun play(id: Int?, volume: Float) { if (on && id != null) pool.play(id, volume, volume, 1, 0, 1f) }

    private fun load(name: String, seconds: Double, wave: (Double) -> Double): Int? = try {
        val file = File(dir, "$name.wav"); val n = (RATE * seconds).toInt()
        // Written once and kept; a half-written file from a killed app never gets the final name.
        if (!file.exists()) {
            val part = File.createTempFile(name, ".part", dir)
            DataOutputStream(part.outputStream().buffered()).use { o ->
                fun le(v: Int, bytes: Int) = repeat(bytes) { o.write(v shr (8 * it)) }
                o.writeBytes("RIFF"); le(36 + n * 2, 4); o.writeBytes("WAVEfmt "); le(16, 4); le(1, 2); le(1, 2); le(RATE, 4); le(RATE * 2, 4); le(2, 2); le(16, 2); o.writeBytes("data"); le(n * 2, 4)
                for (i in 0 until n) le((wave(i / RATE.toDouble()).coerceIn(-1.0, 1.0) * ((n - i) / 1500.0).coerceAtMost(1.0) * 32000).toInt(), 2)
            }
            if (!part.renameTo(file)) throw IOException("cannot rename $part")
        }
        pool.load(file.path, 1)
    } catch (e: IOException) { Log.w("Alkkagi", "no sound: $name could not be written", e); null }

    private companion object { const val RATE = 22050 }
}
