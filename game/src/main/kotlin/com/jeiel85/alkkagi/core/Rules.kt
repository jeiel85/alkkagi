package com.jeiel85.alkkagi.core

/** What is learned between two desks. */
enum class Trick(val most: Int) {
    /** The stone is heavier. */ HEAVY(3), /** It slides farther. */ OIL(2), /** It is larger. */ BIG(2), /** It can be flicked harder. */ THUMB(3), /** It comes back from the edge. */ BAND(2), /** Doubles fly beside it. */ TWIN(2),
    /** Its first hit bursts. */ BLAST(3), /** Things hand on more than they got. */ DOMINO(3), /** What falls strikes what is nearest. */ SPARK(2), /** The first flick on a desk is free. */ AGAIN(1), /** The fist strikes harder and sooner. */ FIST(3), /** Fallen stones climb back. */ CLIMB(2),
    /** Things begin later. */ FREEZE(2), /** More coins. */ COIN(2)
}

/** The numbers of the game. */
object Rules {
    /** Stones of a run at its beginning, and on the desk at once. */
    const val STONES = 4; const val LAID = 3
    /** Desks in a place; the last has the boss. */
    const val DESKS = 5
    /** Stones that an ad brings. */
    const val MORE = 3
    /** How many things there may be on a desk. */
    const val CROWD = 11
    /** The hardest flick, before anything makes it harder. */
    const val POWER = 17.5f

    fun place(desk: Int) = Place.entries[(desk - 1) / DESKS % Place.entries.size]
    fun lap(desk: Int) = (desk - 1) / (DESKS * Place.entries.size)
    fun boss(desk: Int) = desk % DESKS == 0
    /** How many things a desk has at first (beside a boss). */
    fun count(desk: Int): Int { val t = (desk - 1) % DESKS; val p = (desk - 1) / DESKS; return (if (boss(desk)) 2 + p else 3 + t + p + if (p > 1) 1 else 0).coerceAtMost(if (boss(desk)) 6 else Rules.CROWD - 1) }
    /** How much harder things run at a stone, the farther one has come. */
    fun fury(desk: Int) = (.72f + .05f * desk).coerceAtMost(2.2f)
    /** How much heavier things are there. */
    fun heft(desk: Int) = 1 + .05f * (desk - 1) + .006f * (desk - 1) * (desk - 1)
    /** Hits that fill the gauge of the fist. */
    fun full(fist: Int, gear: Int) = 24 - 3 * fist - 2 * gear
    fun coins(desks: Int, score: Int, purse: Int, coin: Int) = ((desks * 5 + score / 45) * (1 + .2f * purse) * (1 + .25f * coin)).toInt()
}
