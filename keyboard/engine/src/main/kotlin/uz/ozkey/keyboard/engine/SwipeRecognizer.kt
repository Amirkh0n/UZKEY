package uz.ozkey.keyboard.engine

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.ln

data class Point(val x: Float, val y: Float)

/**
 * Compares a finger trace with the ideal path of each word that starts and ends near it.
 * [words] are ordered by frequency; [keys] maps a letter to its key centre.
 */
object SwipeRecognizer {
    private const val SAMPLES = 32

    fun recognize(
        trace: List<Point>,
        keys: Map<Char, Point>,
        keyWidth: Float,
        words: List<String>,
        limit: Int = 3,
    ): List<String> {
        if (trace.size < 2 || keyWidth <= 0) return emptyList()
        val drawn = resample(trace)
        val reach = keyWidth * 1.2f
        fun near(c: Char, p: Point) = keys[c]?.let { distance(it, p) <= reach } == true
        val traced = length(trace)
        return words.asSequence().withIndex()
            .filter { (_, w) -> w.length > 1 && near(w.first(), trace.first()) && near(w.last(), trace.last()) }
            .mapNotNull { (rank, word) ->
                val path = word.map { keys[it] ?: return@mapNotNull null }
                if (abs(length(path) - traced) > keyWidth * 4) return@mapNotNull null
                val ideal = resample(path)
                val shape = drawn.indices.sumOf { distance(drawn[it], ideal[it]).toDouble() } / SAMPLES / keyWidth
                word to shape + ln(rank + 2.0) * 0.04
            }
            .sortedBy { it.second }
            .filter { it.second < 1.5 }
            .take(limit)
            .map { it.first }
            .toList()
    }

    private fun distance(a: Point, b: Point) = hypot(a.x - b.x, a.y - b.y)

    private fun length(path: List<Point>): Float {
        var total = 0f
        for (i in 1 until path.size) total += distance(path[i - 1], path[i])
        return total
    }

    /** Points spaced evenly along the polyline. */
    private fun resample(path: List<Point>): List<Point> {
        val step = length(path) / (SAMPLES - 1)
        if (step == 0f) return List(SAMPLES) { path.first() }
        val result = mutableListOf(path.first())
        var from = path.first()
        var walked = 0f
        var i = 1
        while (i < path.size && result.size < SAMPLES) {
            val to = path[i]
            val segment = distance(from, to)
            if (walked + segment >= step) {
                val t = (step - walked) / segment
                from = Point(from.x + (to.x - from.x) * t, from.y + (to.y - from.y) * t)
                result += from
                walked = 0f
            } else {
                walked += segment
                from = to
                i++
            }
        }
        while (result.size < SAMPLES) result += path.last()
        return result
    }
}
