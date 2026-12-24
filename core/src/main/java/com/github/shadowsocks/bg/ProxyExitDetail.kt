package com.github.shadowsocks.bg

/**
 * Picks the useful part of what a proxy process printed before it stopped, for the error the app gets. The app sends only
 * about 100 characters of that error, so the reason has to come first and be short: time stamps and module names are
 * dropped. The proxy reads a config that holds the server password, so quoted text, password and key values and host
 * names are removed: the result is logged and sent to analytics. Pure.
 */
internal object ProxyExitDetail {
    const val MAX = 160

    private val colour = Regex("\u001B\\[[0-9;]*m")
    private val panic = Regex("""panicked at (?:\S*/)?([^/\s:]+):(\d+)(?::\d+)?:?\s*(.*)""")
    private val failure = Regex("""(?i)\b(error|fatal|failed|abort)""")
    private val stamp = Regex("""^\[?\d{4}-\d\d-\d\d[T ]\d\d:\d\d:\d\d(?:\.\d+)?(?:Z|[+\-]\d\d:?\d\d)?]?\s*""")
    private val module = Regex("""^(\[?(?:TRACE|DEBUG|INFO|WARN|ERROR)]?)\s*(?:\[[\w:]+]|[A-Za-z_]\w*(?:::\w+)+:?)\s*""")
    private val secret = Regex("""(?i)\b((?:password|passwd|pwd|secret|token|psk|key|auth)["']?\s*[=:]\s*)(?!["<])('[^']*'?|[^\s,}\]]+)""")
    // Any double-quoted text: a parse error quotes the value it did not like. An unclosed quote runs to the end.
    private val quoted = Regex(""""(?:[^"\\]|\\.)*(?:"|$)""")
    private val host = Regex("""\b(?:[A-Za-z0-9\-]+\.)+[A-Za-z]{2,}\b(?::\d+)?""")
    // Names that look like a host but are files. `.so` and `.rs` are also country domains, so only a library name passes.
    private val file = Regex("""(?:[\w\-]+\.)+(?:json|conf|toml|acl)|lib[\w\-]+\.so""")

    private fun hide(text: String): String {
        var out = quoted.replace(text, "<hidden>")
        out = secret.replace(out) { "${it.groupValues[1]}<hidden>" }
        return host.replace(out) { if (file.matches(it.value)) it.value else "<host>" }
    }

    /** Null when the process printed nothing useful. */
    fun from(lines: List<String>): String? {
        val clean = lines.map { module.replace(stamp.replace(colour.replace(it, "").trim(), ""), "$1 ") }
            .filter { it.isNotEmpty() && !it.startsWith("note: ") }
        if (clean.isEmpty()) return null
        val at = clean.indexOfFirst { panic.containsMatchIn(it) }
        if (at >= 0) {
            // A Rust panic: "... panicked at path/file.rs:12:5:" and the message on the same or the next line.
            val (name, line, rest) = panic.find(clean[at])!!.destructured
            return "panic $name:$line ${hide(rest.ifEmpty { clean.getOrElse(at + 1) { "" } })}".trim().take(MAX)
        }
        val from = clean.indexOfFirst { failure.containsMatchIn(it) }
        return hide((if (from >= 0) clean.drop(from).take(2) else clean.takeLast(2)).joinToString(" | ")).take(MAX)
    }
}
