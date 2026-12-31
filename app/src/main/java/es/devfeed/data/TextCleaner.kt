package es.devfeed.data

private val entity = Regex("&(#x[0-9a-fA-F]+|#[0-9]+|[a-zA-Z]+);")
private val named = mapOf(
    "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ",
    "hellip" to "…", "mdash" to "—", "ndash" to "–",
    "lsquo" to "‘", "rsquo" to "’", "ldquo" to "“", "rdquo" to "”"
)

private fun decodeEntities(text: String) = entity.replace(text) { match ->
    val name = match.groupValues[1]
    val code = when {
        name.startsWith("#x") -> name.drop(2).toIntOrNull(16)
        name.startsWith("#") -> name.drop(1).toIntOrNull()
        else -> return@replace named[name] ?: match.value
    }
    if (code != null && Character.isValidCodePoint(code)) String(Character.toChars(code)) else match.value
}

/** Quita las etiquetas HTML, decodifica las entidades y conserva los párrafos. */
fun cleanMarkup(html: String): String = html
    .replace(Regex("<!--.*?-->|<(script|style)\\b.*?</\\1>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), "")
    .replace(Regex("</?(p|div|br|h[1-6]|ul|ol|li|blockquote|pre)\\b[^>]*>", RegexOption.IGNORE_CASE), "\n\n")
    .replace(Regex("</?[a-zA-Z][^>]*>"), "")
    .let(::decodeEntities)
    .split(Regex("\\n\\s*\\n"))
    .map { it.replace(Regex("\\s+"), " ").trim() }
    .filter { it.isNotEmpty() }
    .joinToString("\n\n")
