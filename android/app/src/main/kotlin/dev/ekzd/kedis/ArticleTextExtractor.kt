package dev.ekzd.kedis

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import org.jsoup.select.NodeTraversor
import org.jsoup.select.NodeVisitor

/** Extracts readable plain text from local ZIM article records without executing HTML. */
internal object ArticleTextExtractor {
    private const val NON_CONTENT_SELECTOR =
        "head, script, style, noscript, template, svg, iframe, object, embed, canvas, audio, video, link, meta"

    private val PARAGRAPH_TAGS = setOf(
        "p", "h1", "h2", "h3", "h4", "h5", "h6",
        "blockquote", "pre", "table", "ul", "ol", "dl", "section", "article", "hr",
    )

    private val LINE_TAGS = setOf("div", "li", "tr", "dt", "dd", "figcaption")
    private val CELL_TAGS = setOf("td", "th")

    fun extract(raw: String, mimetype: String): String {
        if (!mimetype.startsWith("text/html")) {
            return raw
        }
        val document = Jsoup.parse(raw)
        document.select(NON_CONTENT_SELECTOR).remove()
        val root: Element = document.body() ?: document
        return renderPlainText(root)
    }

    private fun renderPlainText(root: Element): String {
        val builder = StringBuilder()
        NodeTraversor.traverse(
            object : NodeVisitor {
                override fun head(node: Node, depth: Int) {
                    when (node) {
                        is TextNode -> {
                            val text = node.text()
                            if (text.isNotEmpty()) {
                                if (text == " " && (builder.isEmpty() || builder.last().isWhitespace())) {
                                    return
                                }
                                builder.append(text)
                            }
                        }
                        is Element -> {
                            val tag = node.normalName()
                            if (tag == "br") {
                                builder.append('\n')
                            } else if ((tag in PARAGRAPH_TAGS || tag in LINE_TAGS) &&
                                builder.isNotEmpty() && builder.last() != '\n'
                            ) {
                                builder.append('\n')
                            }
                        }
                    }
                }

                override fun tail(node: Node, depth: Int) {
                    if (node !is Element) return
                    val tag = node.normalName()
                    when {
                        tag in PARAGRAPH_TAGS -> appendBreak(builder, "\n\n")
                        tag in LINE_TAGS -> appendBreak(builder, "\n")
                        tag in CELL_TAGS && builder.isNotEmpty() && !builder.last().isWhitespace() ->
                            builder.append(' ')
                    }
                }
            },
            root,
        )
        return normalizeLines(builder.toString())
    }

    private fun appendBreak(builder: StringBuilder, breakText: String) {
        if (builder.isEmpty()) return
        if (breakText == "\n\n") {
            when {
                builder.endsWith("\n\n") -> return
                builder.endsWith("\n") -> builder.append('\n')
                else -> builder.append("\n\n")
            }
        } else if (!builder.endsWith("\n")) {
            builder.append('\n')
        }
    }

    private fun normalizeLines(text: String): String {
        val lines = text.split('\n').map { line ->
            line.replace(Regex("[ \\t\\f\\r]+"), " ").trim()
        }
        val out = StringBuilder()
        var blankRun = 0
        for (line in lines) {
            if (line.isEmpty()) {
                if (out.isNotEmpty() && blankRun == 0) {
                    out.append("\n\n")
                    blankRun = 1
                }
            } else {
                if (out.isNotEmpty() && !out.endsWith("\n")) {
                    out.append('\n')
                }
                out.append(line)
                blankRun = 0
            }
        }
        return out.toString().trim()
    }
}
