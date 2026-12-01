package com.omer.pdf.engine

object PageRangeParser {
    /**
     * Parses 1-based page ranges like "1-3, 5, 8-10" (supports Arabic-Indic digits too!)
     * into 0-based page indices.
     */
    fun parse(spec: String, pageCount: Int): List<Int> {
        val normalized = normalizeDigits(spec).trim()
        if (normalized.isEmpty()) return (0 until pageCount).toList()

        val result = mutableListOf<Int>()
        for (part in normalized.split(',', '،', ';')) {
            val token = part.trim()
            if (token.isEmpty()) continue
            val dashIdx = token.indexOf('-')
            if (dashIdx < 0) {
                val p = token.toIntOrNull() ?: throw IllegalArgumentException("Invalid page: $token")
                require(p in 1..pageCount) { "Page $p out of range (1..$pageCount)" }
                result.add(p - 1)
            } else {
                val a = token.substring(0, dashIdx).trim().toIntOrNull()
                    ?: throw IllegalArgumentException("Invalid range: $token")
                val b = token.substring(dashIdx + 1).trim().toIntOrNull()
                    ?: throw IllegalArgumentException("Invalid range: $token")
                require(a in 1..pageCount && b in 1..pageCount) { "Range $token out of bounds (1..$pageCount)" }
                if (a <= b) {
                    for (p in a..b) result.add(p - 1)
                } else {
                    for (p in a downTo b) result.add(p - 1)
                }
            }
        }
        require(result.isNotEmpty()) { "Empty page selection" }
        return result
    }

    fun parseGroups(spec: String, pageCount: Int): List<List<Int>> {
        val normalized = normalizeDigits(spec).trim()
        if (normalized.isEmpty()) return listOf((0 until pageCount).toList())
        return normalized.split(',', '،', ';')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { parse(it, pageCount) }
    }

    private fun normalizeDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }
}
