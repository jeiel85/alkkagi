package com.jeiel85.alkkagi.core

/** What is bought with coins, for every run to come. */
enum class Gear(val most: Int, private val price: Int, private val dearer: Int) {
    /** Flicks harder. */ THUMB(3, 60, 60), /** One more stone. */ POUCH(2, 120, 160), /** The fist is ready sooner. */ FIST(3, 50, 50), /** Sees farther where things will go. */ EYE(3, 40, 40), /** More coins. */ PURSE(5, 60, 60);
    fun cost(level: Int) = price + dearer * level
}
/** What is flicked; each but the first knows a trick from the beginning. */
enum class Stone(val price: Int, val trick: Trick?) { GO(0, null), MARBLE(150, Trick.OIL), RIVER(240, Trick.HEAVY), WALNUT(360, Trick.BAND), BUTTON(500, Trick.SPARK), JADE(700, Trick.DOMINO) }

/** What is kept between runs. It is written as one line: `3;best score;farthest desk won;runs;coins;gear,…;stones (0 or 1),…;the one in use;how many of each thing fell,…`. */
class Save(line: String = "") {
    var best = 0; private set
    var desks = 0; private set
    var runs = 0; private set
    var coins = 0; private set
    val gear = IntArray(Gear.entries.size)
    private val stones = IntArray(Stone.entries.size) { if (it == 0) 1 else 0 }
    var stone = Stone.GO; private set
    val felled = IntArray(Kind.entries.size)

    init {
        val p = line.split(";")
        fun numbers(s: String, n: Int, most: (Int) -> Int) = s.split(",").map { it.toIntOrNull() ?: -1 }.takeIf { it.size == n && it.withIndex().all { (i, v) -> v in 0..most(i) } }
        if (p.size == 9 && p[0] == "3") {
            val whole = p.subList(1, 5).map { it.toIntOrNull() ?: -1 }; val g = numbers(p[5], gear.size) { Gear.entries[it].most }; val b = numbers(p[6], stones.size) { 1 }; val u = p[7].toIntOrNull() ?: -1; val m = numbers(p[8], felled.size) { Int.MAX_VALUE }
            // (All or nothing: a line that makes no sense is not half believed.)
            if (whole.all { it >= 0 } && g != null && b != null && m != null && b[0] == 1 && u in b.indices && b[u] == 1) { best = whole[0]; desks = whole[1]; runs = whole[2]; coins = whole[3]; g.forEachIndexed { i, v -> gear[i] = v }; b.forEachIndexed { i, v -> stones[i] = v }; m.forEachIndexed { i, v -> felled[i] = v }; stone = Stone.entries[u] }
        }
    }
    operator fun get(g: Gear) = gear[g.ordinal]
    fun has(s: Stone) = stones[s.ordinal] == 1
    val line get() = "3;$best;$desks;$runs;$coins;${gear.joinToString(",")};${stones.joinToString(",")};${stone.ordinal};${felled.joinToString(",")}"

    fun buy(g: Gear): Boolean { val l = this[g]; if (l >= g.most || coins < g.cost(l)) return false; coins -= g.cost(l); gear[g.ordinal]++; return true }
    fun buy(s: Stone): Boolean { if (has(s) || coins < s.price) return false; coins -= s.price; stones[s.ordinal] = 1; stone = s; return true }
    fun use(s: Stone) { if (has(s)) stone = s }
    fun earn(n: Int) { coins = (coins + n).coerceAtMost(9_999_999) }
    fun fell(k: Kind, n: Int) { felled[k.ordinal] = (felled[k.ordinal].toLong() + n).coerceAtMost(9_999_999).toInt() }
    /** A run is over. Says whether it brought more than any before. */
    fun note(score: Int, won: Int): Boolean { val more = runs > 0 && score > best; runs++; best = maxOf(best, score); desks = maxOf(desks, won); return more }
    fun wipe() { best = 0; desks = 0; runs = 0; coins = 0; gear.fill(0); stones.fill(0); stones[0] = 1; stone = Stone.GO; felled.fill(0) }
}
