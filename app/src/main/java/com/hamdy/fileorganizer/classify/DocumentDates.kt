package com.hamdy.fileorganizer.classify

import java.time.LocalDate

/** Kinds of dates found inside documents (v0.3, Filex design #2). */
object DateTypes {
    const val DUE = "DUE"         // payment / obligation due date
    const val EXPIRY = "EXPIRY"   // validity end (card, licence, warranty…)
    const val RENEWAL = "RENEWAL" // contract / subscription renewal
    const val OTHER = "OTHER"     // a date with no clear role

    fun label(type: String): String = when (type) {
        DUE -> "استحقاق / سداد"
        EXPIRY -> "انتهاء / صلاحية"
        RENEWAL -> "تجديد"
        else -> "تاريخ مذكور"
    }
}

/** One date found in a document, with its role and the surrounding context. */
data class FoundDate(
    val iso: String,      // yyyy-MM-dd
    val type: String,     // DateTypes.*
    val context: String,  // ~90 chars around the date, for the UI / notification
    val index: Int        // char offset in the source text
)

/**
 * Extracts ALL dates from a document (v0.3) — not just the first — in three
 * formats: numeric (yyyy-MM-dd and dd/MM/yyyy) and Arabic month names
 * («15 ديسمبر 2026», «ديسمبر 2027»). Each date is typed by the words around
 * it (استحقاق/سداد ← DUE، صالح حتى/انتهاء ← EXPIRY، تجديد ← RENEWAL).
 * Hijri dates are intentionally out of scope for v0.3 (per the design doc).
 */
object DocumentDates {

    private val MONTHS: Map<String, Int> = linkedMapOf(
        "يناير" to 1, "فبراير" to 2, "مارس" to 3, "أبريل" to 4, "ابريل" to 4,
        "مايو" to 5, "يونيو" to 6, "يونيه" to 6, "يوليو" to 7, "يوليه" to 7,
        "أغسطس" to 8, "اغسطس" to 8, "سبتمبر" to 9, "أكتوبر" to 10, "اكتوبر" to 10,
        "نوفمبر" to 11, "ديسمبر" to 12
    )
    private val MONTH_ALT = MONTHS.keys.joinToString("|")

    private val NUMERIC_YMD = Regex("""(20\d{2})[-/.](\d{1,2})[-/.](\d{1,2})""")
    private val NUMERIC_DMY = Regex("""(\d{1,2})[-/.](\d{1,2})[-/.](20\d{2})""")
    private val ARABIC_DMY = Regex("""(\d{1,2})\s+($MONTH_ALT)\s+(20\d{2})""")
    private val ARABIC_MY = Regex("""($MONTH_ALT)\s+(20\d{2})""")

    private val DUE_CUES = listOf(
        "استحقاق", "السداد", "سداد", "الدفع قبل", "موعد الدفع", "آخر موعد", "مستحق"
    )
    private val EXPIRY_CUES = listOf(
        "صالح حتى", "صالحة حتى", "تاريخ الانتهاء", "الانتهاء", "ينتهي", "تنتهي", "صلاحية"
    )
    private val RENEWAL_CUES = listOf("تجديد", "التجديد", "يُجدَّد", "يجدد")

    fun extractAll(text: String, maxDates: Int = 5): List<FoundDate> {
        val found = mutableListOf<FoundDate>()

        fun add(index: Int, year: Int, month: Int, day: Int) {
            if (found.size >= maxDates * 2) return
            val date = try {
                LocalDate.of(year, month, day)
            } catch (e: Exception) {
                return // not a real calendar date (e.g. 31/02) — skip silently
            }
            val iso = date.toString()
            val start = (index - 40).coerceAtLeast(0)
            val end = (index + 60).coerceAtMost(text.length)
            val context = text.substring(start, end).replace(Regex("""\s+"""), " ").trim()
            // Typing uses the date's OWN line: a cue word on the next line
            // («موعد الاستحقاق…» under an issue date) must not retype this
            // date. If the date sits alone on a short line, its label is the
            // line above, so include that too.
            val lineStart = text.lastIndexOf('\n', index - 1) + 1
            val lineEnd = text.indexOf('\n', index).let { if (it < 0) text.length else it }
            var typeContext = text.substring(lineStart, lineEnd)
            if (typeContext.trim().length < 12 && lineStart > 0) {
                val prevStart = text.lastIndexOf('\n', lineStart - 2) + 1
                typeContext = text.substring(prevStart, lineStart) + typeContext
            }
            val type = typeOf(typeContext)
            if (found.any { it.iso == iso && it.type == type }) return
            found.add(FoundDate(iso, type, context.take(90), index))
        }

        for (m in NUMERIC_YMD.findAll(text)) {
            add(m.range.first, m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
        }
        for (m in NUMERIC_DMY.findAll(text)) {
            add(m.range.first, m.groupValues[3].toInt(), m.groupValues[2].toInt(), m.groupValues[1].toInt())
        }
        for (m in ARABIC_DMY.findAll(text)) {
            val month = MONTHS[m.groupValues[2]] ?: continue
            add(m.range.first, m.groupValues[3].toInt(), month, m.groupValues[1].toInt())
        }
        for (m in ARABIC_MY.findAll(text)) {
            // A month+year that is part of a day+month+year match was already added.
            if (found.any { kotlin.math.abs(it.index - m.range.first) < 12 }) continue
            val month = MONTHS[m.groupValues[1]] ?: continue
            add(m.range.first, m.groupValues[2].toInt(), month, 1)
        }
        return found.sortedBy { it.index }.take(maxDates)
    }

    private fun typeOf(context: String): String = when {
        DUE_CUES.any { context.contains(it) } -> DateTypes.DUE
        EXPIRY_CUES.any { context.contains(it) } -> DateTypes.EXPIRY
        RENEWAL_CUES.any { context.contains(it) } -> DateTypes.RENEWAL
        else -> DateTypes.OTHER
    }

    /** Earliest date in the document (used for the naming date segment). */
    fun firstDate(text: String): String? = extractAll(text).firstOrNull()?.iso
}
