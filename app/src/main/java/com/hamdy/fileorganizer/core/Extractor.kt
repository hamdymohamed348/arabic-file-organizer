package com.hamdy.fileorganizer.core

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.util.zip.ZipInputStream

/** What the text-first reading pipeline pulled out of one file. */
data class ExtractedDoc(
    val text: String = "",
    /** PDF metadata title / DOCX core title — the file's own headline candidate. */
    val title: String? = null,
    /** PDF metadata author / DOCX core creator — a distinctive-mark source. */
    val author: String? = null,
    /** True when extraction itself threw (corrupt/unsupported file). */
    val failed: Boolean = false
)

/**
 * Text-first extraction (v2 core idea): read the text a file already carries
 * before ever looking at pixels.
 *
 *  - PDF: the embedded text layer via PDFBox + document-information title/author.
 *  - DOCX/XLSX: plain zip + XML parsing, no heavy dependency. DOCX keeps its
 *    structure: Title-styled paragraphs are emitted as "# …" and Heading-styled
 *    ones as "## …" (the zone markers the classifier weights). XLSX sheets are
 *    rendered as markdown table rows.
 *
 * Images are NOT handled here — they have no text layer by definition and go
 * straight to OCR in [Processor].
 */
object Extractor {

    private const val MAX_TEXT_CHARS = 100_000

    fun extract(context: Context, uri: Uri, displayName: String, mimeType: String?): ExtractedDoc {
        val ext = displayName.substringAfterLast('.', "").lowercase()
        return try {
            val raw = when {
                ext == "pdf" || mimeType == "application/pdf" -> extractPdf(context, uri)
                ext == "docx" || mimeType ==
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document" ->
                    extractDocx(context, uri)
                ext == "xlsx" || mimeType ==
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" ->
                    ExtractedDoc(text = extractXlsx(context, uri))
                else -> ExtractedDoc("")
            }
            raw.copy(text = raw.text.take(MAX_TEXT_CHARS))
        } catch (e: Exception) {
            ExtractedDoc(failed = true)
        }
    }

    private fun extractPdf(context: Context, uri: Uri): ExtractedDoc {
        context.contentResolver.openInputStream(uri)?.use { input ->
            PDDocument.load(input).use { doc ->
                val text = try {
                    PDFTextStripper().getText(doc) ?: ""
                } catch (e: Exception) {
                    ""
                }
                val info = try { doc.documentInformation } catch (e: Exception) { null }
                val title = info?.title?.trim()?.takeIf { it.isNotBlank() }
                val author = info?.author?.trim()?.takeIf { it.isNotBlank() }
                return ExtractedDoc(text = text, title = title, author = author)
            }
        }
        return ExtractedDoc(failed = true)
    }

    private fun extractDocx(context: Context, uri: Uri): ExtractedDoc {
        var author: String? = null
        var title: String? = null
        var body = ""
        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    when (entry.name) {
                        "word/document.xml" ->
                            body = docxToText(zip.readBytes().toString(Charsets.UTF_8))
                        "docProps/core.xml" -> {
                            val xml = zip.readBytes().toString(Charsets.UTF_8)
                            author = Regex("""<dc:creator>([^<]+)</dc:creator>""").find(xml)
                                ?.groupValues?.get(1)?.trim()?.takeIf { it.isNotBlank() }
                            title = Regex("""<dc:title>([^<]+)</dc:title>""").find(xml)
                                ?.groupValues?.get(1)?.trim()?.takeIf { it.isNotBlank() }
                        }
                    }
                    entry = zip.nextEntry
                }
            }
        }
        return ExtractedDoc(text = body, title = title, author = author)
    }

    /**
     * DOCX → text WITH structure preserved: a Title-styled paragraph becomes
     * "# …", Heading-styled paragraphs "## …", table cells join with " | ".
     */
    private fun docxToText(xml: String): String {
        val prepared = xml
            .replace(Regex("""</w:tr>"""), "\n")
            .replace(Regex("""</w:tc>"""), " | ")
        val paraRegex = Regex("""<w:p\b[^>]*>(.*?)</w:p>""", RegexOption.DOT_MATCHES_ALL)
        val paras = paraRegex.findAll(prepared).toList()
        if (paras.isEmpty()) {
            return prepared
                .replace(Regex("""</w:p>"""), "\n")
                .replace(Regex("""<[^>]+>"""), "")
                .xmlUnescape()
        }
        val sb = StringBuilder()
        for (para in paras) {
            val inner = para.groupValues[1]
            val style = Regex("""<w:pStyle[^>]*w:val="([^"]+)"""").find(inner)
                ?.groupValues?.get(1) ?: ""
            val text = inner.replace(Regex("""<[^>]+>"""), "").xmlUnescape().trim()
            if (text.isBlank()) continue
            val prefix = when {
                style.equals("Title", ignoreCase = true) -> "# "
                style.startsWith("Heading", ignoreCase = true) -> "## "
                else -> ""
            }
            sb.append(prefix).append(text).append('\n')
        }
        return sb.toString()
    }

    /** XLSX without POI: shared strings + worksheet XML as markdown tables. */
    private fun extractXlsx(context: Context, uri: Uri): String {
        var sharedStrings: List<String> = emptyList()
        val sheets = mutableListOf<Pair<String, String>>()
        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    when {
                        entry.name == "xl/sharedStrings.xml" -> {
                            val xml = zip.readBytes().toString(Charsets.UTF_8)
                            sharedStrings = Regex("""<si>(.*?)</si>""", RegexOption.DOT_MATCHES_ALL)
                                .findAll(xml)
                                .map { si ->
                                    Regex("""<t[^>]*>([^<]*)</t>""").findAll(si.groupValues[1])
                                        .joinToString("") { it.groupValues[1] }
                                        .xmlUnescape()
                                }
                                .toList()
                        }
                        entry.name.matches(Regex("""xl/worksheets/sheet\d+\.xml""")) ->
                            sheets.add(entry.name to zip.readBytes().toString(Charsets.UTF_8))
                    }
                    entry = zip.nextEntry
                }
            }
        }
        if (sheets.isEmpty()) return ""
        val out = StringBuilder()
        for ((index, pair) in sheets.withIndex()) {
            if (index > 0) out.append("\n")
            out.append(sheetToMarkdown(pair.second, sharedStrings))
            if (out.length > MAX_TEXT_CHARS) break
        }
        return out.toString()
    }

    private fun sheetToMarkdown(xml: String, sharedStrings: List<String>): String {
        val sb = StringBuilder()
        var rows = 0
        for (rowMatch in Regex("""<row[^>]*>(.*?)</row>""", RegexOption.DOT_MATCHES_ALL).findAll(xml)) {
            if (rows++ >= 1000) break
            val cells = mutableListOf<String>()
            for (cell in Regex("""<c[^>]*?(?:\s+t="(\w+)")?[^>]*>(.*?)</c>""", RegexOption.DOT_MATCHES_ALL)
                .findAll(rowMatch.groupValues[1])) {
                val type = cell.groupValues[1]
                val inner = cell.groupValues[2]
                val value = when (type) {
                    "s" -> {
                        val idx = Regex("""<v>([^<]*)</v>""").find(inner)?.groupValues?.get(1)?.toIntOrNull()
                        idx?.let { sharedStrings.getOrNull(it) } ?: ""
                    }
                    "inlineStr" -> Regex("""<t[^>]*>([^<]*)</t>""").findAll(inner)
                        .joinToString("") { it.groupValues[1] }.xmlUnescape()
                    else -> Regex("""<v>([^<]*)</v>""").find(inner)?.groupValues?.get(1)?.xmlUnescape() ?: ""
                }
                cells.add(value.replace("|", "/").trim())
            }
            while (cells.isNotEmpty() && cells.last().isEmpty()) cells.removeAt(cells.lastIndex)
            if (cells.isEmpty()) continue
            sb.append("| ").append(cells.joinToString(" | ")).append(" |\n")
        }
        return sb.toString()
    }

    private fun String.xmlUnescape(): String = this
        .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
        .replace("&quot;", "\"").replace("&apos;", "'")
}
