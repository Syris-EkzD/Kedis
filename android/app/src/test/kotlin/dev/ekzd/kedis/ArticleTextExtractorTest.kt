package dev.ekzd.kedis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArticleTextExtractorTest {

    @Test
    fun stripsMediaWikiHeadScriptStyleAndNonContentElements() {
        val html = """
            <!doctype html>
            <html>
              <head>
                <title>Category:Ray Charles albums</title>
                <meta charset="utf-8">
                <script>
                  document.documentElement.classList.replace('client-nojs', 'client-js');
                  RLCONF = {"wgPageName":"Category:Ray_Charles_albums","wgBreakFrames":false};
                </script>
                <style>.mw-parser-output { color: red; }</style>
              </head>
              <body>
                <style data-mw-deduplicate="TemplateStyles:r1">.infobox { display: block; }</style>
                <h1>Ray Charles</h1>
                <script>window.RLQ = [];</script>
                <noscript>Enable JavaScript</noscript>
                <template><p>Hidden template text</p></template>
                <svg><text>SVG label</text></svg>
                <iframe src="about:blank">Fallback iframe</iframe>
                <!-- HTML comment should never appear -->
                <p>Ray Charles Robinson was an American singer, songwriter, and pianist.</p>
                <p>He pioneered soul music in the 1950s.</p>
              </body>
            </html>
        """.trimIndent()

        val text = ArticleTextExtractor.extract(html, "text/html; charset=utf-8")

        assertFalse(text.contains("RLCONF"))
        assertFalse(text.contains("client-nojs"))
        assertFalse(text.contains("mw-parser-output"))
        assertFalse(text.contains("infobox"))
        assertFalse(text.contains("RLQ"))
        assertFalse(text.contains("Enable JavaScript"))
        assertFalse(text.contains("Hidden template text"))
        assertFalse(text.contains("SVG label"))
        assertFalse(text.contains("Fallback iframe"))
        assertFalse(text.contains("HTML comment"))
        assertEquals(
            "Ray Charles\n\n" +
                "Ray Charles Robinson was an American singer, songwriter, and pianist.\n\n" +
                "He pioneered soul music in the 1950s.",
            text,
        )
    }

    @Test
    fun preservesUnicodeEntitiesAndLineBreaks() {
        val html = """
            <html><body>
              <p>Caf&eacute; &mdash; Tokyo (東京) &amp; S&atilde;o Paulo.</p>
              <p>Line one<br>Line two</p>
              <ul><li>First item</li><li>Second item</li></ul>
            </body></html>
        """.trimIndent()

        val text = ArticleTextExtractor.extract(html, "text/html")

        assertTrue(text.contains("Café — Tokyo (東京) & São Paulo."))
        assertTrue(text.contains("Line one\nLine two"))
        assertTrue(text.contains("First item\nSecond item"))
    }

    @Test
    fun preservesPlainTextRecordsWithoutHtmlParsing() {
        val plain = "Plain <script>literal</script> text\n\nSecond paragraph."
        val text = ArticleTextExtractor.extract(plain, "text/plain; charset=utf-8")
        assertEquals(plain, text)
    }

    @Test
    fun returnsEmptyStringForScriptOnlyHtml() {
        val html = "<html><head><script>var x = 1;</script><style>body{}</style></head><body></body></html>"
        assertEquals("", ArticleTextExtractor.extract(html, "text/html"))
    }
}
