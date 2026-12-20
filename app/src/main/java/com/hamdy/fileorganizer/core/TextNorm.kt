package com.hamdy.fileorganizer.core

import java.text.Normalizer

/**
 * Normalises extracted text before classification (new in v2, driven by the
 * 2026-12-04 reading test on Hamdy's real files):
 *
 *  - Some of his PDFs store Arabic in *presentation forms* (U+FB50–U+FEFF —
 *    test file 14) and some stretch words with kashida/tatweel «ـ» (test
 *    file 59: «هشـــام»). Neither matches the classifier's normal-form
 *    keywords, so both are folded back to plain Arabic here.
 *  - NFKC converts presentation forms and ligatures to standard letters.
 *  - Tatweel (U+0640) is removed outright.
 *  - Runs of whitespace collapse to single spaces/newlines so headline
 *    extraction sees clean lines.
 */
object TextNorm {

    fun normalize(raw: String): String {
        if (raw.isEmpty()) return raw
        var s = Normalizer.normalize(raw, Normalizer.Form.NFKC)
        s = s.replace("ـ", "") // tatweel / kashida
        // Tidy lines: trim trailing spaces, collapse 3+ blank lines to one.
        val lines = s.lines().map { it.trim() }
        val out = StringBuilder()
        var blankRun = 0
        for (line in lines) {
            if (line.isEmpty()) {
                blankRun++
                if (blankRun <= 1) out.append('\n')
            } else {
                blankRun = 0
                out.append(line).append('\n')
            }
        }
        return out.toString().trim()
    }

    /** Number of real letters (Arabic/Latin/digits excluded) in [text]. */
    fun letterCount(text: String): Int = text.count { it.isLetter() }

    /**
     * Letters as a fraction of non-whitespace characters. Garbled extractions
     * (symbol soup from broken font encodings) score low here.
     */
    fun letterRatio(text: String): Double {
        val nonSpace = text.count { !it.isWhitespace() }
        if (nonSpace == 0) return 0.0
        return letterCount(text).toDouble() / nonSpace
    }

    /**
     * Is this text usable as classification evidence? The v2 confidence gate:
     * enough real letters and not symbol soup. Below this, the file goes to
     * OCR — and if OCR cannot do better, to «يحتاج مراجعة» with NO guess.
     */
    fun isUsable(text: String): Boolean =
        letterCount(text) >= MIN_LETTERS && letterRatio(text) >= MIN_RATIO

    const val MIN_LETTERS = 100
    const val MIN_RATIO = 0.45
}
