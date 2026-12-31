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

/** Convierte Markdown de Dev.to en párrafos de texto plano, sin títulos, código, tablas ni imágenes. */
fun cleanMarkdown(markdown: String): String {
    val text = markdown.replace("\r\n", "\n")
        .replace(Regex("\\A\\s*---\\n.*?\\n---[ \\t]*(\\n|\\z)", RegexOption.DOT_MATCHES_ALL), "")
        // Bloques de código, también si falta la marca de cierre.
        .replace(Regex("^[ \\t]*(```|~~~).*?(^[ \\t]*\\1[`~]*[ \\t]*$|\\z)", setOf(RegexOption.MULTILINE, RegexOption.DOT_MATCHES_ALL)), "\n")
        // El código en línea se protege para no confundir List<String> con una etiqueta ni __init__ con negrita.
        .replace(Regex("(`+)(.+?)\\1")) { match ->
            match.groupValues[2].trim().map { if (it.isLetterOrDigit() || it.isWhitespace()) "$it" else "&#${it.code};" }.joinToString("")
        }
        .replace(Regex("\\{%.*?%\\}", RegexOption.DOT_MATCHES_ALL), "")
        .replace(Regex("!\\[[^\\]]*\\](\\((?:[^()]|\\([^()]*\\))*\\)|\\[[^\\]]*\\])"), "")
        .replace(Regex("\\[([^\\]]+)\\](\\((?:[^()]|\\([^()]*\\))*\\)|\\[[^\\]]*\\])"), "$1")
        .replace(Regex("^.+\\n[ \\t]*(=+|-{2,})[ \\t]*$", RegexOption.MULTILINE), "")
        .replace(Regex("^[ \\t]*(#{1,6}[ \\t].*|\\|.*|([-*_][ \\t]*){3,}|\\[[^\\]]+\\]:.*)$", RegexOption.MULTILINE), "\n")
        .replace(Regex("<h([1-6])\\b.*?</h\\1>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), "\n\n")
        .replace(Regex("^[ \\t]*(>[ \\t]?)+", RegexOption.MULTILINE), "")
        .replace(Regex("^[ \\t]*([-*+]|\\d+[.)])[ \\t]+", RegexOption.MULTILINE), "\n• ")
        .replace(Regex("(\\*\\*|__|~~)(?=\\S)(.+?)(?<=\\S)\\1"), "$2")
        .replace(Regex("(?<![\\w*])([*_])(?=\\S)(.+?)(?<=\\S)\\1(?![\\w*])"), "$2")
        .replace(Regex("\\\\([\\\\`*_{}\\[\\]()#+.!>~|-])"), "$1")
    return cleanMarkup(text)
}

/** Reúne los primeros párrafos hasta tener texto suficiente y corta en una palabra completa. */
fun excerpt(text: String, enough: Int = 600, limit: Int = 900): String {
    val result = StringBuilder()
    for (paragraph in text.split("\n\n")) {
        if (result.length >= enough) break
        if (result.isNotEmpty()) result.append("\n\n")
        result.append(paragraph)
    }
    if (result.length <= limit) return result.toString()
    return result.substring(0, limit).substringBeforeLast(' ').trimEnd(',', ';', ':', '.', ' ', '\n') + "…"
}
