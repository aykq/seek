package org.aykq.quicksearch.search

import kotlin.math.abs

object Fuzzy {

    const val MIN_QUERY_LENGTH = 3
    const val MIN_SCORE = 1
    const val MAX_SCORE = 10

    private const val ERROR_WEIGHT = 3
    private const val MAX_LENGTH_PENALTY = 2

    private class Rows {
        var twoBack = IntArray(0)
        var previous = IntArray(0)
        var current = IntArray(0)

        fun ensure(size: Int) {
            if (current.size >= size) return
            twoBack = IntArray(size)
            previous = IntArray(size)
            current = IntArray(size)
        }
    }

    private val rows = ThreadLocal.withInitial { Rows() }

    fun maxErrors(queryLength: Int): Int = when {
        queryLength < MIN_QUERY_LENGTH -> 0
        queryLength <= 4 -> 1
        queryLength <= 8 -> 2
        else -> 3
    }

    fun distance(a: String, b: String): Int = align(a, b, Int.MAX_VALUE / 2, prefixes = false)

    fun prefixDistance(query: String, candidate: String, limit: Int): Int =
        align(query, candidate, limit, prefixes = true)

    fun score(query: String, target: String, words: List<String>): Int? {
        val limit = maxErrors(query.length)
        if (limit == 0) return null
        var best = scoreCandidate(query, target, limit)
        for (index in words.indices) {
            val word = words[index]
            if (word.isEmpty() || word == target) continue
            val s = scoreCandidate(query, word, limit)
            if (s > best) best = s
        }
        return if (best >= MIN_SCORE) best else null
    }

    private fun scoreCandidate(query: String, candidate: String, limit: Int): Int {
        if (candidate.isEmpty()) return 0
        val errors = prefixDistance(query, candidate, limit)
        if (errors > limit) return 0
        val lengthPenalty = minOf(abs(candidate.length - query.length), MAX_LENGTH_PENALTY)
        return maxOf(MIN_SCORE, MAX_SCORE - ERROR_WEIGHT * errors - lengthPenalty)
    }

    private fun align(query: String, candidate: String, limit: Int, prefixes: Boolean): Int {
        val q = query.length
        val n = candidate.length
        val over = limit + 1
        if (n == 0) return if (q <= limit) q else over
        if (q - n > limit) return over
        if (!prefixes && n - q > limit) return over

        val lastRow = if (prefixes && n - q > limit) minOf(n, q + 1) else n

        val r = rows.get()!!
        r.ensure(q + 1)
        var twoBack = r.twoBack
        var previous = r.previous
        var current = r.current

        for (j in 0..q) previous[j] = j
        var best = if (prefixes && q <= 1) q else over
        var previousMin = 0

        for (i in 1..lastRow) {
            val c = candidate[i - 1]
            current[0] = i
            var rowMin = i
            for (j in 1..q) {
                val cost = if (c == query[j - 1]) 0 else 1
                var v = previous[j - 1] + cost
                val deletion = previous[j] + 1
                if (deletion < v) v = deletion
                val insertion = current[j - 1] + 1
                if (insertion < v) v = insertion
                if (i > 1 && j > 1 && c == query[j - 2] && candidate[i - 2] == query[j - 1]) {
                    val transposition = twoBack[j - 2] + 1
                    if (transposition < v) v = transposition
                }
                current[j] = v
                if (v < rowMin) rowMin = v
            }
            if (i == n || (prefixes && i >= q - 1 && i <= q + 1)) {
                if (current[q] < best) best = current[q]
            }
            // Stopping needs two rows over the limit, since a transposition reaches back two rows.
            if (rowMin > limit && previousMin > limit) break
            previousMin = rowMin
            val recycled = twoBack
            twoBack = previous
            previous = current
            current = recycled
        }
        return if (best <= limit) best else over
    }
}
