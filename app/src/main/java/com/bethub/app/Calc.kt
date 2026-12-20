package com.bethub.app

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

enum class Strategy(val label: String) {
    FLAT("Flat"), FIXED("Fixed %"), KELLY("Quarter Kelly"),
    MARTINGALE("Martingale"), DALEMBERT("D'Alembert"), FIBONACCI("Fibonacci")
}

data class SimResult(val name: String, val avgFinal: Double, val ruinPct: Double, val profitPct: Double)

object Calc {
    private val fact: DoubleArray = DoubleArray(13).also { f ->
        f[0] = 1.0
        for (i in 1..12) f[i] = f[i - 1] * i
    }

    private fun poisson(k: Int, lambda: Double): Double = exp(-lambda) * lambda.pow(k) / fact[k]

    /** Chance (0..1) that the picked result (0 home, 1 draw, 2 away) is the final result. */
    fun chance(pick: Int, homeGoals: Int, awayGoals: Int, minute: Int): Double {
        val rem = max(0, 90 - minute) / 90.0
        val lh = 1.45 * rem
        val la = 1.15 * rem
        var p = 0.0
        for (i in 0..10) {
            for (j in 0..10) {
                val pr = poisson(i, lh) * poisson(j, la)
                val h = homeGoals + i
                val a = awayGoals + j
                val r = if (h > a) 0 else if (h == a) 1 else 2
                if (r == pick) p += pr
            }
        }
        return min(1.0, max(0.0, p))
    }

    fun pickText(pick: Int, home: String, away: String): String =
        when (pick) { 0 -> "$home win"; 1 -> "Draw"; else -> "$away win" }

    /** Quarter Kelly capped at 3% of bankroll. Returns (edge %, stake). */
    fun suggest(bankroll: Double, odds: Double, chance: Double): Pair<Double, Double> {
        if (odds <= 1 || bankroll <= 0) return Pair(0.0, 0.0)
        val edge = chance * odds - 1
        if (edge <= 0) return Pair(edge * 100, 0.0)
        val k = edge / (odds - 1)
        return Pair(edge * 100, bankroll * min(k * 0.25, 0.03))
    }

    fun simulate(s: Strategy, bankroll: Double, odds: Double, p: Double, bets: Int = 100, runs: Int = 400): SimResult {
        var total = 0.0
        var ruined = 0
        var profitable = 0
        val unit = bankroll * 0.01
        repeat(runs) {
            var b = bankroll
            var mult = 1.0
            var dal = 1.0
            var fibA = 1.0
            var fibB = 1.0
            for (n in 0 until bets) {
                if (b < unit) break
                var stake = when (s) {
                    Strategy.FLAT -> unit * 2
                    Strategy.FIXED -> b * 0.02
                    Strategy.KELLY -> {
                        val k = (p * odds - 1) / (odds - 1)
                        if (k > 0) b * min(k * 0.25, 0.03) else 0.0
                    }
                    Strategy.MARTINGALE -> unit * mult
                    Strategy.DALEMBERT -> unit * dal
                    Strategy.FIBONACCI -> unit * fibA
                }
                stake = min(stake, b)
                if (stake <= 0) continue
                if (Random.nextDouble() < p) {
                    b += stake * (odds - 1)
                    mult = 1.0; dal = max(1.0, dal - 1); fibA = 1.0; fibB = 1.0
                } else {
                    b -= stake
                    mult *= 2; dal += 1
                    val nx = fibA + fibB
                    fibA = fibB
                    fibB = nx
                }
            }
            total += b
            if (b < unit) ruined++
            if (b > bankroll) profitable++
        }
        return SimResult(s.label, total / runs, ruined * 100.0 / runs, profitable * 100.0 / runs)
    }
}
