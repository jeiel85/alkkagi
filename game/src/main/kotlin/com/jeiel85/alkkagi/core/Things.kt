package com.jeiel85.alkkagi.core

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** Where the desk stands. Each has its own things and its own owner of the place (the boss). */
enum class Place { SCHOOL, KITCHEN, TOOLS, GRANNY }

/** What a thing does when its turn has come. */
enum class Way { /** Runs at the nearest stone. */ CHARGE, /** Drives every stone away from itself. */ RING, /** Pulls every stone to itself. */ PULL, /** Calls two small ones. */ CALL }

/**
 * A thing on a desk: its radius, how heavy it is (a stone is 1), how much the desk holds it (a stone is 1), how fast it is when it reaches the stone it runs at, every how many turns, what it is worth.
 */
enum class Kind(val place: Place, val r: Float, val mass: Float, val hold: Float, val push: Float, val every: Int, val worth: Int, val way: Way = Way.CHARGE, val boss: Boolean = false) {
    ERASER(Place.SCHOOL, .62f, .90f, 1.25f, 9.5f, 3, 10), BUTTON(Place.SCHOOL, .46f, .50f, .90f, 8f, 2, 8), CAP(Place.SCHOOL, .56f, .55f, .55f, 9f, 2, 10), SHARPENER(Place.SCHOOL, .68f, 1.9f, 1.4f, 9f, 3, 16), CLOCK(Place.SCHOOL, 1.35f, 3.4f, 1.3f, 7f, 2, 80, Way.RING, true),
    /** Falls apart into cloves when it is hit hard. */ GARLIC(Place.KITCHEN, .58f, .90f, 1.1f, 9f, 3, 12), CLOVE(Place.KITCHEN, .34f, .30f, .9f, 7.5f, 2, 5), /** Hardly held by anything. */ ICE(Place.KITCHEN, .58f, .75f, .16f, 6f, 2, 12), TOMATO(Place.KITCHEN, .48f, .60f, .45f, 8f, 2, 10), LID(Place.KITCHEN, .92f, 1.7f, 1f, 10f, 3, 20), KETTLE(Place.KITCHEN, 1.40f, 3.6f, 1.2f, 7f, 2, 90, Way.CHARGE, true),
    NUT(Place.TOOLS, .52f, 1.7f, 1.15f, 9.5f, 3, 14), /** Throws back whatever touches it. */ SPRING(Place.TOOLS, .52f, .60f, 1f, 10f, 2, 14), MAGNET(Place.TOOLS, .66f, 1.5f, 1.4f, 0f, 2, 18, Way.PULL), /** Bursts when it is hit hard. */ BATTERY(Place.TOOLS, .52f, 1f, 1f, 9f, 3, 16), LOCK(Place.TOOLS, 1.35f, 4.2f, 1.3f, 9f, 3, 100, Way.CALL, true),
    COIN(Place.GRANNY, .52f, .75f, .60f, 10.5f, 2, 12), PEBBLE(Place.GRANNY, .34f, .32f, .8f, 9f, 1, 7), /** Sticky: a stone that touches it stays where it is. */ YAKGWA(Place.GRANNY, .80f, 1.7f, 1.8f, 8f, 3, 22), THIMBLE(Place.GRANNY, .46f, .55f, .7f, 11.5f, 2, 14), IRON(Place.GRANNY, 1.45f, 4.6f, 1.1f, 7f, 2, 120, Way.CHARGE, true)
}

/** The board on which everything lies: rounded rectangles and discs put together, with holes, and things that never move. Ten wide, thirteen high; y up, the stones begin below. */
class Desk(private val slabs: List<FloatArray>, private val holes: List<FloatArray> = emptyList(), val blocks: List<FloatArray> = emptyList()) {
    /** How far inside the desk a place is (below 0: beside it or over a hole). A slab: x, y of its middle, half its width, half its height, how round its corners. */
    fun inside(x: Float, y: Float): Float {
        var d = -99f
        for (s in slabs) { val qx = kotlin.math.abs(x - s[0]) - s[2] + s[4]; val qy = kotlin.math.abs(y - s[1]) - s[3] + s[4]; d = max(d, s[4] - hypot(max(qx, 0f), max(qy, 0f)) - min(max(qx, qy), 0f)) }
        for (h in holes) d = min(d, hypot(x - h[0], y - h[1]) - h[2])
        return d
    }
    /** The shapes, for whoever draws them. */
    val parts get() = slabs; val pits get() = holes

    companion object {
        const val W = 10f; const val H = 13f
        private fun full(round: Float) = floatArrayOf(5f, 6.5f, 4.7f, 6.2f, round)
        /** The desks of the four places, three to each. */
        val all: Map<Place, List<Desk>> = mapOf(
            Place.SCHOOL to listOf(Desk(listOf(full(.5f))), Desk(listOf(full(.5f)), listOf(floatArrayOf(5f, 8.6f, 1.0f))), Desk(listOf(full(.5f)), blocks = listOf(floatArrayOf(2.3f, 6.6f, .75f), floatArrayOf(7.7f, 6.6f, .75f)))),
            Place.KITCHEN to listOf(Desk(listOf(full(4.6f))), Desk(listOf(full(4.6f)), blocks = listOf(floatArrayOf(5f, 7.2f, 1.0f))), Desk(listOf(floatArrayOf(5f, 9.1f, 3.6f, 3.6f, 3.6f), floatArrayOf(5f, 3.6f, 3.3f, 3.3f, 3.3f), floatArrayOf(5f, 6.4f, 1.7f, 2.2f, .4f)))),
            Place.TOOLS to listOf(Desk(listOf(full(.15f)), blocks = listOf(floatArrayOf(5f, 5.6f, .6f))), Desk(listOf(full(.15f)), listOf(floatArrayOf(1.7f, 7.3f, .95f), floatArrayOf(8.3f, 7.3f, .95f))), Desk(listOf(floatArrayOf(5f, 10f, 4.7f, 2.7f, .15f), floatArrayOf(5f, 3f, 4.7f, 2.7f, .15f), floatArrayOf(2.4f, 6.5f, 1.3f, 2f, .15f), floatArrayOf(7.6f, 6.5f, 1.3f, 2f, .15f)))),
            Place.GRANNY to listOf(Desk(listOf(full(1.6f))), Desk(listOf(full(1.6f)), listOf(floatArrayOf(5f, 6.4f, .9f))), Desk(listOf(floatArrayOf(5f, 6.5f, 3.4f, 6.2f, 1.2f), floatArrayOf(5f, 9.3f, 4.7f, 2.6f, 1.2f)))))
    }
}
