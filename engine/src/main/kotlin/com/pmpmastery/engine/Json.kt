package com.pmpmastery.engine

/** A small JSON reader and writer, so the engine has no dependencies and runs the same on Android and in tests. */
object Json {
    fun parse(s: String): Any? = Reader(s).run { val v = value(); skip(); if (i != s.length) fail("Unexpected text"); v }

    private class Reader(val s: String) {
        var i = 0
        fun fail(m: String): Nothing = throw IllegalArgumentException("$m at character ${i + 1}")
        fun skip() { while (i < s.length && (s[i].isWhitespace() || s[i] == '\uFEFF')) i++ }
        fun value(): Any? {
            skip(); if (i >= s.length) fail("Unexpected end")
            return when (s[i]) {
                '{' -> { i++; val m = LinkedHashMap<String, Any?>(); skip()
                    if (peek('}')) return m
                    while (true) { skip(); if (i >= s.length || s[i] != '"') fail("Expected a name"); val k = str(); skip(); expect(':'); m[k] = value(); skip(); if (peek('}')) return m; expect(',') } }
                '[' -> { i++; val l = ArrayList<Any?>(); skip()
                    if (peek(']')) return l
                    while (true) { l.add(value()); skip(); if (peek(']')) return l; expect(',') } }
                '"' -> str()
                't' -> word("true", true); 'f' -> word("false", false); 'n' -> word("null", null)
                else -> { val st = i; while (i < s.length && s[i] in "+-0123456789.eE") i++
                    s.substring(st, i).toDoubleOrNull() ?: fail("Unexpected character") }
            }
        }
        fun peek(c: Char): Boolean = if (i < s.length && s[i] == c) { i++; true } else false
        fun expect(c: Char) { if (!peek(c)) fail("Expected '$c'") }
        fun word(w: String, v: Any?): Any? { if (!s.startsWith(w, i)) fail("Unexpected character"); i += w.length; return v }
        fun str(): String {
            i++; val b = StringBuilder()
            while (true) {
                if (i >= s.length) fail("Unclosed text")
                val c = s[i++]
                if (c == '"') return b.toString()
                if (c != '\\') { b.append(c); continue }
                if (i >= s.length) fail("Unclosed text")
                when (val e = s[i++]) {
                    'n' -> b.append('\n'); 't' -> b.append('\t'); 'r' -> b.append('\r'); 'b' -> b.append('\b'); 'f' -> b.append('\u000C')
                    'u' -> { if (i + 4 > s.length) fail("Bad escape"); b.append((s.substring(i, i + 4).toIntOrNull(16) ?: fail("Bad escape")).toChar()); i += 4 }
                    else -> b.append(e)
                }
            }
        }
    }

    fun write(v: Any?): String = StringBuilder().also { put(it, v) }.toString()
    private fun put(b: StringBuilder, v: Any?) {
        when (v) {
            null -> b.append("null")
            is String -> { b.append('"'); for (c in v) when { c == '"' -> b.append("\\\""); c == '\\' -> b.append("\\\\"); c == '\n' -> b.append("\\n"); c == '\t' -> b.append("\\t"); c == '\r' -> b.append("\\r"); c < ' ' -> b.append(String.format("\\u%04x", c.code)); else -> b.append(c) }; b.append('"') }
            is Double -> if (v == Math.rint(v) && Math.abs(v) < 1e15) b.append(v.toLong()) else b.append(v)
            is Number, is Boolean -> b.append(v)
            is Map<*, *> -> { b.append('{'); var f = true; for ((k, x) in v) { if (!f) b.append(','); f = false; put(b, k.toString()); b.append(':'); put(b, x) }; b.append('}') }
            is Iterable<*> -> { b.append('['); var f = true; for (x in v) { if (!f) b.append(','); f = false; put(b, x) }; b.append(']') }
            else -> put(b, v.toString())
        }
    }
}

@Suppress("UNCHECKED_CAST") fun Any?.obj(): Map<String, Any?> = this as? Map<String, Any?> ?: emptyMap()
fun Any?.arr(): List<Any?> = this as? List<Any?> ?: emptyList()
fun Map<String, Any?>.s(k: String): String = when (val v = this[k]) { null -> ""; is Double -> if (v == Math.rint(v)) v.toLong().toString() else v.toString(); else -> v.toString() }
fun Map<String, Any?>.n(k: String): Double? = (this[k] as? Double) ?: (this[k] as? String)?.trim()?.toDoubleOrNull()
