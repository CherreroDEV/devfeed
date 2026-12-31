package es.devfeed.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextCleanerTest {
    @Test
    fun removesHtmlAndDecodesEntities() {
        assertEquals("Uno & dos\n\nIt's 3 < 5", cleanMarkup("<p>Uno &amp; <b>dos</b></p><p>It&#x27;s 3 &lt; 5</p>"))
        assertEquals("&lt;", cleanMarkup("&amp;lt;"))
    }

    @Test
    fun removesMarkdownStructure() {
        val markdown = """
            ---
            title: Oculto
            ---

            # Título

            Un texto **fuerte**, *suave* y [un enlace](https://example.com/a_(b)).
            Sigue en la misma línea.

            ![Portada](https://example.com/a.png)

            ```kotlin
            val oculto = 1
            ```

            | a | b |
            |---|---|

            {% embed https://example.com %}

            > Una cita

            - Primero
            - Segundo
        """.trimIndent()
        assertEquals(
            "Un texto fuerte, suave y un enlace. Sigue en la misma línea.\n\nUna cita\n\n• Primero\n\n• Segundo",
            cleanMarkdown(markdown)
        )
    }

    @Test
    fun keepsInlineCodeAndOperators() {
        assertEquals("Usa List<String> y __init__ con snake_case_name", cleanMarkdown("Usa `List<String>` y `__init__` con snake_case_name"))
        assertEquals("2 * 3 * 4 y a < b", cleanMarkdown("2 * 3 * 4 y a < b"))
    }

    @Test
    fun dropsUnclosedCodeBlock() {
        assertEquals("Antes", cleanMarkdown("Antes\n\n```\nsin cerrar"))
    }

    @Test
    fun excerptStopsAtWholeWords() {
        assertEquals("uno\n\ndos", excerpt("uno\n\ndos\n\ntres", enough = 6))
        val long = excerpt("palabra ".repeat(300))
        assertTrue(long.length <= 901 && long.endsWith("palabra…"))
    }
}
