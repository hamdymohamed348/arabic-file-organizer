package com.hamdy.fileorganizer.core

import android.content.Context
import android.net.Uri
import com.hamdy.fileorganizer.classify.Categories
import com.hamdy.fileorganizer.classify.Classifier
import com.hamdy.fileorganizer.classify.FilenameSuggester
import java.util.Locale

/** Where a proposal's evidence came from — shown as the card's badge. */
enum class ReadSource(val label: String) {
    TEXT("نص الملف"),
    OCR("قراية صورة"),
    REVIEW("يحتاج مراجعة")
}

/** One file's organisation proposal, ready for the review screen. */
data class Proposal(
    val uriString: String,
    val originalName: String,
    val mimeType: String?,
    val extension: String,
    val source: ReadSource,
    val level1: String,
    val level2: String,
    /** Proposed new file name WITHOUT its extension (the extension is kept separately). */
    val newBaseName: String,
    /** One-line explanation of the classification, for the card. */
    val reason: String,
    val confidence: Int
)

/**
 * The v2 reading pipeline for one file, in the spec's order:
 *
 *  1. PDF/DOCX/XLSX: read the embedded text layer first (+ metadata title).
 *  2. Only if that text is missing/too short/garbled: OCR — rendered PDF
 *     pages, or the image itself for image files.
 *  3. Confidence gate: if usable text is STILL too little, the proposal is
 *     «يحتاج مراجعة» with NO guessed classification.
 *  4. Otherwise classify on the full text: level 1 by evidence scoring,
 *     level 2 from the file's own headline (metadata title first, then the
 *     classifier's headline/subtopic), name = headline phrase + distinctive
 *     mark (author/source/date) via the shared [FilenameSuggester].
 */
object Processor {

    private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "bmp", "gif")

    fun process(context: Context, uri: Uri, displayName: String, mimeType: String?): Proposal {
        val ext = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val isImage = ext in IMAGE_EXTENSIONS || (mimeType?.startsWith("image/") == true)
        val isPdf = ext == "pdf" || mimeType == "application/pdf"

        var title: String? = null
        var author: String? = null
        var text = ""
        var source = ReadSource.TEXT

        if (isImage) {
            text = TextNorm.normalize(Ocr.recognizeImage(context, uri))
            source = ReadSource.OCR
        } else {
            val extracted = Extractor.extract(context, uri, displayName, mimeType)
            title = extracted.title?.let { TextNorm.normalize(it) }
            author = extracted.author
            text = TextNorm.normalize(extracted.text)
            if (!TextNorm.isUsable(text)) {
                // Text layer missing/thin/garbled — fall back to pixels.
                val ocrText = when {
                    isPdf -> TextNorm.normalize(Ocr.recognizePdfPages(context, uri))
                    else -> ""
                }
                if (TextNorm.letterCount(ocrText) > TextNorm.letterCount(text)) {
                    text = ocrText
                    source = ReadSource.OCR
                }
            }
        }

        // ---- Confidence gate: never guess from too little evidence. ----
        if (!TextNorm.isUsable(text)) {
            return Proposal(
                uriString = uri.toString(),
                originalName = displayName,
                mimeType = mimeType,
                extension = ext,
                source = ReadSource.REVIEW,
                level1 = Categories.NEEDS_REVIEW,
                level2 = "",
                newBaseName = displayName.substringBeforeLast('.', displayName),
                reason = "النص المقروء قليل جدًا — محتاج مراجعة يدوية",
                confidence = 0
            )
        }

        val c = Classifier.classify(text, displayName, author)

        if (c.category == Categories.NEEDS_REVIEW) {
            // The classifier itself would not commit: keep the file in the
            // review bucket, but still offer its headline as the name.
            val topic = title?.takeIf { it.split(Regex("""\s+""")).size >= 2 } ?: c.topicPhrase
            val suggested = FilenameSuggester.suggest(
                displayName, topic, c.category, c.date, c.amount, c.entity
            )
            return Proposal(
                uriString = uri.toString(),
                originalName = displayName,
                mimeType = mimeType,
                extension = ext,
                source = ReadSource.REVIEW,
                level1 = Categories.NEEDS_REVIEW,
                level2 = "",
                newBaseName = suggested.substringBeforeLast('.', suggested),
                reason = c.reason,
                confidence = c.confidence
            )
        }

        // ---- Level 2: the file's OWN headline first (spec order). ----
        val level2 = conciseTitle(title)
            ?: c.subtopic
            ?: SubtopicFromPhrase.of(c.topicPhrase, c.category)
            ?: ""

        // ---- Proposed name: headline phrase + distinctive mark. ----
        val topic = title?.takeIf { it.split(Regex("""\s+""")).size >= 2 } ?: c.topicPhrase
        val suggested = FilenameSuggester.suggest(
            displayName, topic, c.category, c.date, c.amount, c.entity
        )

        return Proposal(
            uriString = uri.toString(),
            originalName = displayName,
            mimeType = mimeType,
            extension = ext,
            source = source,
            level1 = c.category,
            level2 = level2,
            newBaseName = suggested.substringBeforeLast('.', suggested),
            reason = c.reason,
            confidence = c.confidence
        )
    }

    /**
     * Shortens a metadata title into a folder-ready level-2 name:
     * prefers the Arabic part of a bilingual title, caps at 4 words, drops a
     * trailing connector («في/من/على…»), strips filename-hostile characters.
     */
    fun conciseTitle(rawTitle: String?): String? {
        if (rawTitle.isNullOrBlank()) return null
        var words = rawTitle
            .replace(Regex("""[\\/:*?"<>|()\[\]{}]+"""), " ")
            .split(Regex("""\s+"""))
            .map { it.trim(' ', '-', '–', ':', '؛', ';', '.', ',') }
            .filter { it.isNotBlank() }
        if (words.isEmpty()) return null
        // Bilingual title («Avian Mycoplasmosis ميكروب المايكوبلازما…»): when an
        // Arabic part exists, drop the leading Latin-only tokens.
        val firstArabic = words.indexOfFirst { w -> w.any { it in '؀'..'ۿ' } }
        if (firstArabic > 0) words = words.drop(firstArabic)
        if (words.size > 4) words = words.take(4)
        val trailing = setOf("في", "من", "على", "إلى", "عن", "و", "أو", "the", "of", "a", "an")
        while (words.size > 1 && words.last().lowercase(Locale.ROOT) in trailing) {
            words = words.dropLast(1)
        }
        val name = words.joinToString(" ").trim()
        return name.takeIf { it.length >= 2 }
    }
}

/** Last-resort level-2 suggestion: the classifier's topic phrase, shortened. */
object SubtopicFromPhrase {
    fun of(topicPhrase: String, category: String): String? {
        var words = topicPhrase
            .replace(Regex("""[\\/:*?"<>|]+"""), " ")
            .split(Regex("""\s+"""))
            .filter { it.isNotBlank() }
        if (words.size > 4) words = words.take(4)
        if (words.isEmpty()) return null
        val name = words.joinToString(" ").trim()
        return name.takeIf { it.isNotBlank() && it != category }
    }
}
