package com.example.data.remote

import android.util.Xml
import androidx.core.text.HtmlCompat
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipInputStream

object BookTextParser {

    private val boilerplateMarkers = listOf(
        "the book pages were scanned and converted to epub format automatically",
        "this process relies on optical character recognition",
        "the internet archive was founded in 1996",
        "internet archive is working to improve the scanning process",
        "universal access to all knowledge",
        "digitized by google",
        "generated on",
        "public domain, google-digitized"
    )

    private val strayPageNumberLineRegex = Regex(
        """^\s*(?:\[\s*\d{1,4}\s*\]|\(\s*\d{1,4}\s*\)|[-—–]\s*\d{1,4}\s*[-—–]|page\s+\d{1,4}|\d{1,4})\s*$""",
        RegexOption.IGNORE_CASE
    )

    private val epubPageBreakRegex = Regex(
        """<(span|a|div)[^>]*(epub:type\s*=\s*["']pagebreak["']|role\s*=\s*["']doc-pagebreak["']|class\s*=\s*["'][^"']*(?:page-?num|pagebreak|folio)[^"']*["'])[^>]*>.*?</\1>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val epubEmptyPageBreakRegex = Regex(
        """<(span|a)[^>]*(epub:type\s*=\s*["']pagebreak["']|role\s*=\s*["']doc-pagebreak["'])[^>]*/>""",
        RegexOption.IGNORE_CASE
    )

    fun cleanPlainText(rawText: String): String {
        val normalized = rawText
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace(Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F]"), "")

        val lines = normalized.lines()
        val builder = StringBuilder()
        val paragraphBuffer = StringBuilder()

        fun flushParagraph() {
            val text = paragraphBuffer.toString().trim()
            if (text.isNotEmpty() && !isBoilerplateOrPageNumber(text)) {
                if (builder.isNotEmpty()) builder.append("\n\n")
                builder.append(text)
            }
            paragraphBuffer.clear()
        }

        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                flushParagraph()
            } else if (strayPageNumberLineRegex.matches(trimmed)) {
                // Skip standalone scanned page numbers like "10", "100", "Page 12", "- 45 -"
                continue
            } else {
                if (paragraphBuffer.isNotEmpty()) {
                    val prev = paragraphBuffer.toString()
                    if (prev.endsWith("-") && !prev.endsWith("--")) {
                        paragraphBuffer.deleteCharAt(paragraphBuffer.length - 1)
                        paragraphBuffer.append(trimmed)
                    } else {
                        paragraphBuffer.append(' ').append(trimmed)
                    }
                } else {
                    paragraphBuffer.append(trimmed)
                }
            }
        }
        flushParagraph()

        return stripArchiveBoilerplate(builder.toString())
            .ifBlank { "No readable text could be extracted from this edition." }
    }

    fun extractEpubText(inputStream: InputStream): String {
        val entries = linkedMapOf<String, ByteArray>()
        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val cleanName = entry.name.replace('\\', '/')
                    val lower = cleanName.lowercase()
                    if (lower.endsWith(".opf") ||
                        lower.endsWith("container.xml") ||
                        lower.endsWith(".xhtml") ||
                        lower.endsWith(".html") ||
                        lower.endsWith(".htm")
                    ) {
                        entries[cleanName] = zip.readBytes()
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val orderedPaths = resolveEpubSpinePaths(entries)
            .ifEmpty {
                entries.keys
                    .filter { path ->
                        val lower = path.lowercase()
                        (lower.endsWith(".xhtml") || lower.endsWith(".html") || lower.endsWith(".htm")) &&
                            !lower.endsWith("toc.xhtml") &&
                            !lower.endsWith("toc.html") &&
                            !lower.endsWith("nav.xhtml") &&
                            !lower.contains("boilerplate")
                    }
                    .sortedWith(::naturalComparePaths)
            }

        val sections = mutableListOf<String>()
        for (path in orderedPaths) {
            val lower = path.lowercase()
            if (lower.contains("boilerplate") || lower.endsWith("nav.xhtml") || lower.endsWith("toc.xhtml")) {
                continue
            }
            val bytes = entries[path] ?: continue
            val rawHtml = String(bytes, StandardCharsets.UTF_8)
                .replace(epubPageBreakRegex, " ")
                .replace(epubEmptyPageBreakRegex, " ")

            val plain = HtmlCompat.fromHtml(rawHtml, HtmlCompat.FROM_HTML_MODE_COMPACT)
                .toString()
                .replace(Regex("\n{3,}"), "\n\n")
                .trim()

            val cleaned = stripArchiveBoilerplate(plain)
            if (cleaned.length > 30) {
                sections.add(cleaned)
            }
        }

        return if (sections.isEmpty()) {
            "No readable chapters found inside this EPUB archive."
        } else {
            sections.joinToString("\n\n\n")
        }
    }

    fun stripArchiveBoilerplate(text: String): String {
        if (text.isBlank()) return text
        val paragraphs = text.split(Regex("\n{2,}"))
        val kept = paragraphs.mapNotNull { rawPara ->
            val trimmed = rawPara.trim()
            if (trimmed.isEmpty()) return@mapNotNull null
            if (isBoilerplateOrPageNumber(trimmed)) return@mapNotNull null

            val filteredLines = trimmed.lines()
                .map { it.trim() }
                .filter { line -> line.isNotEmpty() && !strayPageNumberLineRegex.matches(line) }
                .joinToString("\n")

            filteredLines.takeIf { it.isNotBlank() && !isBoilerplateOrPageNumber(it) }
        }
        return kept.joinToString("\n\n")
    }

    private fun isBoilerplateOrPageNumber(paragraph: String): Boolean {
        val lower = paragraph.lowercase()
        if (strayPageNumberLineRegex.matches(paragraph)) return true
        return boilerplateMarkers.any { marker -> lower.contains(marker) }
    }

    private fun resolveEpubSpinePaths(entries: Map<String, ByteArray>): List<String> {
        val opfPath = findOpfPath(entries) ?: return emptyList()
        val opfBytes = entries[opfPath] ?: return emptyList()
        val opfDir = opfPath.substringBeforeLast('/', missingDelimiterValue = "")

        val manifestById = mutableMapOf<String, String>()
        val spineIds = mutableListOf<String>()

        runCatching {
            val parser = Xml.newPullParser().apply {
                setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                setInput(ByteArrayInputStream(opfBytes), "UTF-8")
            }
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    when (parser.name.lowercase()) {
                        "item" -> {
                            val id = parser.getAttributeValue(null, "id")
                            val href = parser.getAttributeValue(null, "href")
                            val mediaType = parser.getAttributeValue(null, "media-type").orEmpty()
                            if (!id.isNullOrBlank() && !href.isNullOrBlank() &&
                                (mediaType.contains("html") || href.endsWith(".xhtml", true) || href.endsWith(".html", true))
                            ) {
                                val resolved = if (opfDir.isEmpty()) href else "$opfDir/$href"
                                manifestById[id] = resolved
                            }
                        }
                        "itemref" -> {
                            val idref = parser.getAttributeValue(null, "idref")
                            if (!idref.isNullOrBlank()) {
                                spineIds.add(idref)
                            }
                        }
                    }
                }
                event = parser.next()
            }
        }

        val entryLookup = entries.keys.associateBy { it.lowercase() }
        return spineIds.mapNotNull { id ->
            val rawPath = manifestById[id] ?: return@mapNotNull null
            val normalized = normalizeZipPath(rawPath)
            entries.keys.firstOrNull { it == normalized } ?: entryLookup[normalized.lowercase()]
        }
    }

    private fun findOpfPath(entries: Map<String, ByteArray>): String? {
        val containerEntry = entries.entries.firstOrNull {
            it.key.equals("META-INF/container.xml", ignoreCase = true)
        }
        if (containerEntry != null) {
            runCatching {
                val parser = Xml.newPullParser().apply {
                    setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                    setInput(ByteArrayInputStream(containerEntry.value), "UTF-8")
                }
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG && parser.name.equals("rootfile", ignoreCase = true)) {
                        val fullPath = parser.getAttributeValue(null, "full-path")
                        if (!fullPath.isNullOrBlank()) return fullPath
                    }
                    event = parser.next()
                }
            }
        }
        return entries.keys.firstOrNull { it.endsWith(".opf", ignoreCase = true) }
    }

    private fun normalizeZipPath(path: String): String {
        val parts = mutableListOf<String>()
        for (segment in path.split('/')) {
            when (segment) {
                "", "." -> Unit
                ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.lastIndex)
                else -> parts.add(segment)
            }
        }
        return parts.joinToString("/")
    }

    private fun naturalComparePaths(a: String, b: String): Int {
        val tokenRegex = Regex("""(\d+|\D+)""")
        val tokensA = tokenRegex.findAll(a).map { it.value }.toList()
        val tokensB = tokenRegex.findAll(b).map { it.value }.toList()
        val count = minOf(tokensA.size, tokensB.size)
        for (i in 0 until count) {
            val ta = tokensA[i]
            val tb = tokensB[i]
            val na = ta.toLongOrNull()
            val nb = tb.toLongOrNull()
            val cmp = if (na != null && nb != null) na.compareTo(nb) else ta.compareTo(tb, ignoreCase = true)
            if (cmp != 0) return cmp
        }
        return tokensA.size.compareTo(tokensB.size)
    }

    fun paginate(fullText: String, targetCharsPerPage: Int = 1850): List<String> {
        if (fullText.isBlank()) return listOf("")
        val paragraphs = fullText.split("\n\n")
        val pages = mutableListOf<String>()
        val currentPage = StringBuilder()

        for (para in paragraphs) {
            val cleanPara = para.trim()
            if (cleanPara.isEmpty()) continue

            if (cleanPara.length > targetCharsPerPage * 1.4) {
                if (currentPage.isNotEmpty()) {
                    pages.add(currentPage.toString().trim())
                    currentPage.clear()
                }
                var start = 0
                while (start < cleanPara.length) {
                    var end = (start + targetCharsPerPage).coerceAtMost(cleanPara.length)
                    if (end < cleanPara.length) {
                        val lastSpace = cleanPara.lastIndexOf(' ', end)
                        if (lastSpace > start + targetCharsPerPage / 2) {
                            end = lastSpace
                        }
                    }
                    pages.add(cleanPara.substring(start, end).trim())
                    start = end
                }
                continue
            }

            if (currentPage.isNotEmpty() && currentPage.length + cleanPara.length + 2 > targetCharsPerPage) {
                pages.add(currentPage.toString().trim())
                currentPage.clear()
            }
            if (currentPage.isNotEmpty()) currentPage.append("\n\n")
            currentPage.append(cleanPara)
        }

        if (currentPage.isNotEmpty()) {
            pages.add(currentPage.toString().trim())
        }
        return pages.ifEmpty { listOf(fullText) }
    }
}
