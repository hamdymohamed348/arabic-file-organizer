package com.hamdy.fileorganizer.classify

import java.util.Locale
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The app's categories. [ALL] feeds the review-screen category picker. */
object Categories {
    const val FINANCE = "مالية وفواتير"
    const val CONTRACTS = "عقود واتفاقيات"
    const val STUDY = "دراسة ومحاضرات"
    const val WORK = "شغل ومشاريع"
    const val POULTRY = "دواجن"
    const val ID_OFFICIAL = "هوية ومستندات رسمية"
    const val TRAVEL = "سفر وحجوزات"
    const val HEALTH = "صحة"
    const val PERSONAL = "شخصي وأخرى"
    const val NEEDS_REVIEW = "يحتاج مراجعة"

    val ALL = listOf(
        FINANCE, CONTRACTS, STUDY, WORK, POULTRY, ID_OFFICIAL, TRAVEL, HEALTH, PERSONAL
    )
}

/**
 * One signal rule, expressed purely as data: a category, the hierarchical path
 * it implies (first segment is the destination folder), a descriptive topic
 * phrase used for naming, and weighted phrases/keywords. A full multi-word
 * phrase always outweighs a single keyword. Adding or tuning a category means
 * editing this catalog — never adding logic branches.
 */
data class SignalRule(
    val category: String,
    val hierarchy: List<String>,
    val topicPhrase: String,
    val phrases: List<Pair<String, Int>> = emptyList(),
    val keywords: List<Pair<String, Int>> = emptyList(),
    /**
     * v0.4: the level-2 subfolder name (Hamdy's words) this rule implies when
     * it wins — e.g. the ventilation rule files under «تهوية». Null means the
     * subtopic must come from the document's own headline instead.
     */
    val subtopic: String? = null
)

/** The data catalog behind the local classifier (v0.2: categories as data). */
object CategoryCatalog {

    val RULES: List<SignalRule> = listOf(
        // ---------------- Poultry (standalone «دواجن», per Hamdy's decision) ----------------
        // Sub-rules adapted from AI Studio's LocalRulesClassifier (5 poultry
        // rules + weighted-phrase scoring), re-routed to the standalone folder.
        SignalRule(
            category = Categories.POULTRY,
            hierarchy = listOf(Categories.POULTRY, "التهوية والتبريد"),
            topicPhrase = "التهوية في عنابر الدواجن",
            phrases = listOf(
                "تهوية العنابر" to 6, "تهوية نفقية" to 6, "تبريد الدواجن" to 5,
                "tunnel ventilation" to 6, "تهوية التسمين" to 5, "cooling pad" to 5,
                "خلية تبريد" to 4, "خلايا التبريد" to 4, "سرعة الهواء" to 4, "ضغط سالب" to 4
            ),
            keywords = listOf(
                "تهوية" to 2, "تبريد" to 1, "شفاط" to 3, "شفاطات" to 3, "عنابر" to 3,
                "عنبر" to 2, "مراوح" to 1, "ventilation" to 3
            ),
            subtopic = "تهوية"
        ),
        SignalRule(
            category = Categories.POULTRY,
            hierarchy = listOf(Categories.POULTRY, "التغذية والأعلاف"),
            topicPhrase = "تغذية وأعلاف الدواجن",
            phrases = listOf(
                "استهلاك العلف في الدواجن" to 6, "تركيبات علفية" to 5, "تحويل غذائي" to 5,
                "بروتين الدواجن" to 5, "تغذية الدواجن" to 5, "أعلاف الدواجن" to 5,
                "دواجن التسمين" to 4, "سلالات التسمين" to 4, "معامل التحويل" to 4,
                "feed conversion" to 5
            ),
            keywords = listOf(
                "علف" to 2, "أعلاف" to 3, "تغذية" to 1, "استهلاك العلف" to 3, "بروتين" to 1,
                "ذرة" to 1, "صويا" to 1, "fcr" to 3, "عليقة" to 3, "بادئ" to 2,
                "نامي" to 1, "ناهي" to 1
            ),
            subtopic = "التغذية والأعلاف"
        ),
        SignalRule(
            category = Categories.POULTRY,
            hierarchy = listOf(Categories.POULTRY, "التحصينات والأدوية"),
            topicPhrase = "تحصينات وأمراض الدواجن",
            phrases = listOf(
                "جدول تحصينات الدواجن" to 6, "أمراض التسمين" to 5, "التحصين المائي" to 5,
                "gumboro" to 5, "برنامج التحصينات" to 5, "التحصينات لدورة" to 5
            ),
            keywords = listOf(
                "تحصين" to 3, "تحصينات" to 3, "لقاح" to 3, "نيوكاسل" to 4, "جامبورو" to 4,
                "مضاد حيوي" to 2, "فيروس" to 1, "بكتيريا" to 1, "مناعة" to 1, "جرعة" to 1,
                "أمراض" to 2, "مرض" to 1, "عدوى" to 2, "وباء" to 2
            ),
            // Hamdy's word for this branch is «أمراض دواجن» (v0.4 spec).
            subtopic = "أمراض دواجن"
        ),
        SignalRule(
            category = Categories.POULTRY,
            hierarchy = listOf(Categories.POULTRY, "الأوزان ومعدلات النمو"),
            topicPhrase = "أوزان ونمو دواجن التسمين",
            phrases = listOf(
                "أوزان الدواجن" to 5, "معدل نمو التسمين" to 5, "جدول أوزان الكتاكيت" to 5,
                "متابعة الوزن اليومي" to 5, "معدل النفوق" to 4, "مؤشر الكفاءة" to 4,
                "دورة تسمين" to 4, "متوسط الوزن" to 3
            ),
            keywords = listOf(
                "أوزان" to 2, "وزن" to 1, "معدل النمو" to 3, "عمر الطائر" to 3,
                "نفوق" to 3, "جرام" to 1, "eip" to 2
            ),
            subtopic = "الأوزان ومعدلات النمو"
        ),
        // v0.4 NEW rule: poultry lab work — samples, lab results, feed/water
        // analysis. Signals are poultry-context on purpose, so a human medical
        // lab report (الفئة «صحة») is never stolen by this rule.
        SignalRule(
            category = Categories.POULTRY,
            hierarchy = listOf(Categories.POULTRY, "تحليل"),
            topicPhrase = "تحاليل وعينات دواجن",
            phrases = listOf(
                "تحليل عينات" to 5, "عينات الدواجن" to 5, "معمل الدواجن" to 5,
                "تحليل العلف" to 5, "تحليل عينة" to 4, "تحليل مياه الشرب" to 4,
                "نتائج عينات" to 4, "فحص العينات" to 4
            ),
            keywords = listOf(
                "عينات" to 3, "عينة" to 2, "سالمونيلا" to 3, "مايكوبلازما" to 3,
                "مسحات" to 3, "تشريح" to 2, "نافق" to 2, "معايرة" to 2
            ),
            subtopic = "تحليل"
        ),
        SignalRule(
            category = Categories.POULTRY,
            hierarchy = listOf(Categories.POULTRY),
            topicPhrase = "ملف دواجن ومزارع تسمين",
            phrases = listOf(
                "مزارع الدواجن" to 5, "تربية الدواجن" to 5, "إنتاج الدواجن" to 5,
                "مزرعة دواجن" to 5, "عنابر الدواجن" to 5
            ),
            keywords = listOf(
                "دواجن" to 4, "دجاج" to 2, "كتاكيت" to 3, "كتكوت" to 3, "فراخ" to 2,
                "بياض" to 3, "تسمين" to 3, "أمهات" to 1, "تفريخ" to 3,
                "poultry" to 4, "broiler" to 3, "layer" to 2, "عنابر" to 2, "تهوية" to 1, "أعلاف" to 2
            )
        ),

        // ---------------- Finance & invoices ----------------
        SignalRule(
            category = Categories.FINANCE,
            hierarchy = listOf(Categories.FINANCE),
            topicPhrase = "فواتير ومستحقات مالية",
            phrases = listOf(
                "رقم الحساب" to 4, "account number" to 4, "due date" to 4,
                "فاتورة كهرباء" to 5, "فاتورة ضريبية" to 5, "إجمالي الفاتورة" to 5,
                "tax invoice" to 5
            ),
            keywords = listOf(
                "فاتورة" to 5, "invoice" to 5, "إجمالي" to 3, "الاجمالي" to 3, "total" to 2,
                "مستحق" to 3, "كهرباء" to 2, "electricity" to 2, "مياه" to 1, "غاز" to 1,
                "اتصالات" to 2, "ضريبة" to 3, "tax" to 2, "رصيد" to 2, "balance" to 2,
                "دفع" to 1, "payment" to 2, "بنك" to 2, "bank" to 2, "تحويل" to 2,
                "receipt" to 3, "إيصال" to 3
            )
        ),

        // ---------------- Contracts ----------------
        SignalRule(
            category = Categories.CONTRACTS,
            hierarchy = listOf(Categories.CONTRACTS),
            topicPhrase = "عقود واتفاقيات رسمية",
            phrases = listOf(
                "الطرف الأول" to 4, "الطرف الثاني" to 4, "first party" to 4, "second party" to 4,
                "شروط وأحكام" to 4, "terms and conditions" to 4, "مدة العقد" to 4,
                "عقد اتفاق" to 5, "عقد عمل" to 4, "عقد إيجار" to 4, "بنود العقد" to 4
            ),
            keywords = listOf(
                "عقد" to 5, "contract" to 5, "agreement" to 5, "اتفاقية" to 4,
                "بنود" to 3, "إيجار" to 3, "rent" to 2, "توقيع" to 2, "signature" to 2,
                "فسخ" to 3, "termination" to 3, "مؤجر" to 3, "مستأجر" to 3, "التزامات" to 2
            )
        ),

        // ---------------- Study ----------------
        SignalRule(
            category = Categories.STUDY,
            hierarchy = listOf(Categories.STUDY),
            topicPhrase = "دراسة ومحاضرات وبحوث",
            phrases = listOf(
                "ورقة بحثية" to 5, "رسالة ماجستير" to 5, "خطة بحث" to 4,
                "academic research" to 4, "نتيجة التحليل" to 1
            ),
            keywords = listOf(
                "محاضرة" to 5, "lecture" to 5, "جامعة" to 3, "university" to 3,
                "امتحان" to 4, "exam" to 4, "مادة" to 2, "فصل" to 2, "chapter" to 3,
                "طالب" to 2, "student" to 2, "ملخص" to 3, "summary" to 2,
                "واجب" to 2, "assignment" to 3, "بحث" to 2, "كلية" to 3, "faculty" to 3,
                "دكتور" to 1, "professor" to 2, "منهج" to 3, "curriculum" to 3,
                "مراجع" to 2, "abstract" to 2, "methodology" to 2, "references" to 2
            )
        ),

        // ---------------- Work & projects ----------------
        SignalRule(
            category = Categories.WORK,
            hierarchy = listOf(Categories.WORK),
            topicPhrase = "شغل ومشاريع وأعمال",
            phrases = listOf(
                "عرض سعر" to 5, "خطة عمل" to 4, "business plan" to 4, "سيرة ذاتية" to 4,
                "دراسة جدوى" to 5, "دراسة جدوى اقتصادية" to 6, "العائد على الاستثمار" to 4,
                "تكاليف المشروع" to 4
            ),
            keywords = listOf(
                "quotation" to 5, "quote" to 2, "مشروع" to 3, "project" to 3,
                "اجتماع" to 3, "meeting" to 3, "تقرير" to 2, "report" to 2,
                "عميل" to 2, "client" to 2, "شركة" to 1, "company" to 1,
                "موظف" to 2, "employee" to 2, "راتب" to 3, "salary" to 3,
                "cv" to 3, "resume" to 4, "استثمار" to 2, "ميزانية" to 2, "إيرادات" to 2
            )
        ),

        // ---------------- ID & official ----------------
        SignalRule(
            category = Categories.ID_OFFICIAL,
            hierarchy = listOf(Categories.ID_OFFICIAL),
            topicPhrase = "هوية ومستندات رسمية",
            phrases = listOf(
                "بطاقة الرقم القومي" to 6, "الرقم القومي" to 5, "national id" to 5,
                "جواز سفر" to 5, "شهادة ميلاد" to 5, "birth certificate" to 5,
                "وزارة الداخلية" to 4, "بطاقة شخصية" to 4
            ),
            keywords = listOf(
                "passport" to 5, "رخصة" to 4, "license" to 3, "هوية" to 3,
                "identity" to 3, "شهادة" to 1, "certificate" to 1
            )
        ),

        // ---------------- Travel ----------------
        SignalRule(
            category = Categories.TRAVEL,
            hierarchy = listOf(Categories.TRAVEL),
            topicPhrase = "سفر وحجوزات ورحلات",
            phrases = listOf(
                "ذهاب وعودة" to 4, "round trip" to 4, "صعود الطائرة" to 4, "boarding pass" to 4
            ),
            keywords = listOf(
                "حجز" to 3, "booking" to 4, "تذكرة" to 4, "ticket" to 4,
                "رحلة" to 4, "flight" to 4, "فندق" to 4, "hotel" to 4,
                "مطار" to 4, "airport" to 4, "طيران" to 4, "airline" to 4,
                "تأشيرة" to 4, "visa" to 4, "boarding" to 4
            )
        ),

        // ---------------- Health ----------------
        SignalRule(
            category = Categories.HEALTH,
            hierarchy = listOf(Categories.HEALTH),
            topicPhrase = "تقارير وفحوصات طبية",
            phrases = listOf(
                "نتيجة التحليل" to 5, "blood test" to 4, "تقرير طبي" to 5,
                "فحص مخبري" to 4, "medical report" to 4, "ضغط الدم" to 3
            ),
            keywords = listOf(
                "روشتة" to 5, "prescription" to 5, "تحليل" to 4, "تحاليل" to 4,
                "أشعة" to 4, "x-ray" to 4, "مستشفى" to 4, "hospital" to 4,
                "طبيب" to 2, "doctor" to 2, "دواء" to 3, "medicine" to 3,
                "معمل" to 3, "laboratory" to 3, "عيادة" to 3, "clinic" to 3,
                "مريض" to 2, "patient" to 2, "تشخيص" to 2, "فحص" to 2
            )
        ),

        // ---------------- Programming / tech (work-adjacent, kept in Work) ----------------
        SignalRule(
            category = Categories.WORK,
            hierarchy = listOf(Categories.WORK, "برمجة وتقنية"),
            topicPhrase = "برمجة وتطوير برمجيات",
            phrases = listOf(
                "jetpack compose" to 5, "python script" to 5, "import pandas" to 5,
                "android manifest" to 4, "build.gradle" to 4
            ),
            keywords = listOf(
                "python" to 3, "pandas" to 3, "numpy" to 3, "kotlin" to 3, "android" to 3,
                "compose" to 2, "gradle" to 2, "viewmodel" to 2, "dataframe" to 3,
                "script" to 1, "jupyter" to 3
            ),
            subtopic = "برمجة وتقنية"
        )
    )

    /** Default descriptive topic for a category (used when the user re-picks a category by hand). */
    fun defaultTopicFor(category: String): String =
        RULES.firstOrNull { it.category == category }?.topicPhrase ?: category

    /** Default hierarchy path for a category. */
    fun defaultPathFor(category: String): List<String> =
        RULES.firstOrNull { it.category == category }?.hierarchy ?: listOf(category)
}

data class Classification(
    val category: String,
    val categoryPath: String,     // hierarchy joined with " / " (first segment = folder)
    val hierarchy: List<String>,
    /**
     * v0.4 level 2: the subfolder name inside [category] — the file's own
     * headline topic (e.g. «تهوية» inside «دواجن»). Null when no confident
     * subtopic exists: the file then carries level 1 only and is flagged for
     * review — a branch is never invented.
     */
    val subtopic: String? = null,
    val topicPhrase: String,      // descriptive multi-word phrase used for naming
    val summary: String,          // one-line summary for file cards
    val confidence: Int,          // 0..100
    val reason: String,           // one-line explanation for the user
    val date: String?,            // yyyy-MM-dd
    val amount: String?,          // e.g. "850 جنيه"
    val entity: String?           // distinctive mark: company / engineer / author
)

/**
 * The classifier seam (v0.2 plan): the UI and scanner depend on this interface
 * only, so a future cloud classifier can plug in without touching them.
 * Today's only implementation is fully on-device.
 */
interface FileClassifier {
    fun classify(text: String, fileName: String, pdfAuthor: String? = null): Classification
}

/**
 * How a signal matches text (shared by scoring, coverage and title checks):
 * plain substring for Arabic/long signals, but short Latin signals
 * (cv, tax, fcr…) must appear as whole tokens — otherwise "zxcv" would
 * count as a CV and "syntax" as a tax document. Haystacks must already be
 * lowercased.
 */
internal object SignalMatching {

    private val boundaryCache = mutableMapOf<String, Regex>()

    fun isShortLatin(s: String): Boolean = s.length <= 4 && s.all {
        it in 'a'..'z' || it in '0'..'9' || it == ' ' || it == '.' || it == '-'
    }

    private fun boundaryRegex(s: String): Regex = boundaryCache.getOrPut(s) {
        Regex("""(?<![a-z0-9])${Regex.escape(s)}(?![a-z0-9])""")
    }

    fun matches(haystackLower: String, signal: String): Boolean {
        val s = signal.lowercase(Locale.ROOT)
        return if (!isShortLatin(s)) haystackLower.contains(s)
        else boundaryRegex(s).containsMatchIn(haystackLower)
    }

    /** All (non-overlapping with themselves) match ranges of [signal] in [haystackLower]. */
    fun ranges(haystackLower: String, signal: String): List<IntRange> {
        val s = signal.lowercase(Locale.ROOT)
        if (isShortLatin(s)) return boundaryRegex(s).findAll(haystackLower).map { it.range }.toList()
        val out = mutableListOf<IntRange>()
        var from = 0
        while (true) {
            val i = haystackLower.indexOf(s, from)
            if (i < 0) break
            out.add(i until i + s.length)
            from = i + s.length
        }
        return out
    }
}

/**
 * The document split into position zones (v0.3 classifier rebuild): evidence
 * in the title or a heading is worth more than the same word buried in the
 * body, and a markdown table row sits in between. Zones are exclusive — a
 * line counted as title is not counted again as body.
 *
 * Extractor conventions: "# " = document title (DOCX Title style),
 * "## " = heading (DOCX Heading styles), lines starting with "|" = tables
 * (XLSX markdown). For plain formats the first body line acts as the title.
 */
class Zones private constructor(
    /** (zone multiplier, lowercased zone text) in title/headings/tables/body order. */
    val weighted: List<Pair<Double, String>>,
    /** Lowercased segments used for coverage: title, headings, tables, body chunks. */
    val segments: List<String>
) {
    companion object {
        fun split(text: String, fileName: String): Zones {
            var explicitTitle = ""
            val headings = StringBuilder()
            val tables = StringBuilder()
            val bodyLines = mutableListOf<String>()
            for (raw in text.lineSequence()) {
                val line = raw.trim()
                when {
                    line.startsWith("# ") -> explicitTitle = line.removePrefix("# ").trim()
                    line.startsWith("## ") -> headings.append(line.removePrefix("## ")).append('\n')
                    line.startsWith("|") -> tables.append(line).append('\n')
                    else -> bodyLines.add(raw)
                }
            }
            var title = explicitTitle
            if (title.isBlank()) {
                val idx = bodyLines.indexOfFirst { it.isNotBlank() }
                if (idx >= 0) title = bodyLines.removeAt(idx).trim()
            }
            val titleL = title.lowercase(Locale.ROOT)
            val headingsL = headings.toString().lowercase(Locale.ROOT)
            val tablesL = tables.toString().lowercase(Locale.ROOT)
            val body = (bodyLines.joinToString("\n") + "\n" + fileName).lowercase(Locale.ROOT)
            val weighted = listOf(3.0 to titleL, 3.0 to headingsL, 1.5 to tablesL, 1.0 to body)
            val segments = mutableListOf<String>()
            if (titleL.isNotBlank()) segments.add(titleL)
            if (headingsL.isNotBlank()) segments.add(headingsL)
            if (tablesL.isNotBlank()) segments.add(tablesL)
            if (body.isNotBlank()) segments.addAll(body.chunked(600))
            return Zones(weighted, segments)
        }
    }
}

/**
 * Scores one rule against the zones with the v0.3 evidence model:
 * every signal contributes weight × log2(1 + position-weighted occurrences),
 * so repetition counts (with diminishing returns) instead of mere presence.
 * Matched ranges are consumed longest-signal-first, so a full phrase and
 * its component words are never double-counted (diagnosis case 2).
 */
class RuleScorer(private val zones: Zones) {

    data class Result(
        val score: Double,
        /** (signal, contribution) sorted by contribution, strongest first. */
        val hits: List<Pair<String, Double>>,
        /** Number of distinct signals of the rule that matched anywhere. */
        val distinct: Int
    )

    fun score(rule: SignalRule): Result {
        val consumed = zones.weighted.map { mutableListOf<IntRange>() }
        val signals = (rule.phrases.map { it to true } + rule.keywords.map { it to false })
            .sortedWith(
                compareByDescending<Pair<Pair<String, Int>, Boolean>> { it.first.first.length }
                    .thenByDescending { it.second }
            )
        var total = 0.0
        val hits = mutableListOf<Pair<String, Double>>()
        var distinct = 0
        for ((signalPair, _) in signals) {
            val (signal, weight) = signalPair
            var weightedOcc = 0.0
            zones.weighted.forEachIndexed { zi, (mult, zoneText) ->
                if (zoneText.isEmpty()) return@forEachIndexed
                val fresh = SignalMatching.ranges(zoneText, signal).filter { r ->
                    consumed[zi].none { c -> r.first <= c.last && c.first <= r.last }
                }
                if (fresh.isNotEmpty()) {
                    consumed[zi].addAll(fresh)
                    weightedOcc += mult * fresh.size
                }
            }
            if (weightedOcc > 0) {
                val contribution = weight * (ln(1.0 + weightedOcc) / ln(2.0))
                total += contribution
                hits.add(signal to contribution)
                distinct++
            }
        }
        return Result(total, hits.sortedByDescending { it.second }, distinct)
    }

    /** Fraction of document segments where the rule has at least one signal. */
    fun coverage(rule: SignalRule): Double {
        if (zones.segments.isEmpty()) return 0.0
        val signals = rule.phrases.map { it.first } + rule.keywords.map { it.first }
        val hit = zones.segments.count { seg -> signals.any { SignalMatching.matches(seg, it) } }
        return hit.toDouble() / zones.segments.size
    }
}

/**
 * Layer 1 classifier (v0.3 rebuild): evidence-based rules over the
 * [CategoryCatalog] data — frequency + coverage scoring, position weights,
 * no double-counting, and a winner-margin gate that sends close calls to
 * «يحتاج مراجعة» instead of guessing (see the v0.3 diagnosis document).
 * Every decision still carries the matched signals so the user can see
 * *why* a file got its category.
 */
object LocalRulesClassifier : FileClassifier {

    /** Below this much weighted evidence there is no category worth naming. */
    private const val MIN_EVIDENCE = 4.0

    /** Evidence level at which a clear absolute lead (≥ 3) settles a call on its own. */
    private const val STRONG_EVIDENCE = 25.0

    private val AMOUNT_PATTERN =
        Regex("""(\d[\d,]*\.?\d*)\s*(جنيه|جنية|ريال|دولار|يورو|EGP|LE|USD|SAR|\$)""")

    override fun classify(text: String, fileName: String, pdfAuthor: String?): Classification {
        val zones = Zones.split(text, fileName)
        val scorer = RuleScorer(zones)

        var bestRule: SignalRule? = null
        var bestResult: RuleScorer.Result? = null
        val categoryBest = mutableMapOf<String, Double>()
        for (rule in CategoryCatalog.RULES) {
            val r = scorer.score(rule)
            if (r.score > (categoryBest[rule.category] ?: 0.0)) {
                categoryBest[rule.category] = r.score
            }
            if (bestResult == null || r.score > bestResult.score) {
                bestResult = r
                bestRule = rule
            }
        }

        val date = extractDate(text)
        val amount = extractAmount(text)
        val mark = DistinctiveMark.extract(text, pdfAuthor)
        val bestScore = bestResult?.score ?: 0.0

        val rule = bestRule
        val result = bestResult
        if (rule == null || result == null || bestScore < MIN_EVIDENCE) {
            return reviewClassification(
                text, date, amount, mark, confidence = 20,
                reason = "لم يتم العثور على إشارات واضحة في المحتوى"
            )
        }

        val secondEntry = categoryBest.entries
            .filter { it.key != rule.category }
            .maxByOrNull { it.value }
        val secondScore = secondEntry?.value ?: 0.0
        val gap = bestScore - secondScore
        val marginRatio = if (bestScore > 0) gap / bestScore else 0.0
        val coverage = scorer.coverage(rule)
        // Confidence is derived from margin + coverage + evidence breadth,
        // not from the raw point total alone (diagnosis design point 4).
        val confidence = (10 +
            55 * min(1.0, bestScore / STRONG_EVIDENCE) +
            15 * marginRatio +
            10 * min(1.0, result.distinct / 5.0) +
            10 * coverage).roundToInt().coerceIn(5, 97)

        // Winner-margin gate: a close call is not a decision. The relative
        // gate (gap < 25% of best) applies while evidence is moderate; once
        // evidence is overwhelming an absolute lead of 3+ settles it — this
        // calibration is what the golden chick-supply contract requires: its
        // text is genuinely full of poultry vocabulary, yet its contract
        // structure phrases (الطرف الأول/الثاني، بنود العقد) are decisive.
        val requiredGap = if (bestScore < STRONG_EVIDENCE) max(3.0, 0.25 * bestScore) else 3.0
        if (gap < requiredGap) {
            return reviewClassification(
                text, date, amount, mark, confidence = confidence,
                reason = "إشارات متقاربة بين «${rule.category}» و«${secondEntry?.key}» — يحتاج مراجعة"
            )
        }
        if (confidence < 50) {
            return reviewClassification(
                text, date, amount, mark, confidence = confidence,
                reason = "إشارات ضعيفة أو متضاربة (الأقرب: ${rule.category}) — يحتاج مراجعة"
            )
        }

        val topic = TopicPhrase.extract(text, rule)
        val hitsText = result.hits.take(3).joinToString("، ") { it.first }
        return Classification(
            category = rule.category,
            categoryPath = rule.hierarchy.joinToString(" / "),
            hierarchy = rule.hierarchy,
            subtopic = Subtopics.resolve(text, rule),
            topicPhrase = topic,
            summary = "ملف عن $topic" + (mark?.let { " — $it" } ?: ""),
            confidence = confidence,
            reason = "صُنّف «${rule.category}» لوجود: $hitsText",
            date = date, amount = amount, entity = mark
        )
    }

    private fun reviewClassification(
        text: String,
        date: String?,
        amount: String?,
        mark: String?,
        confidence: Int,
        reason: String
    ): Classification {
        val topic = TopicPhrase.titleOnly(text) ?: Categories.NEEDS_REVIEW
        return Classification(
            category = Categories.NEEDS_REVIEW,
            categoryPath = Categories.NEEDS_REVIEW,
            hierarchy = listOf(Categories.NEEDS_REVIEW),
            topicPhrase = topic,
            summary = "لم تُعرف فئة واضحة من المحتوى — يحتاج مراجعة يدوية",
            confidence = confidence,
            reason = reason,
            date = date, amount = amount, entity = mark
        )
    }

    /** First date in the document (naming), now via the full date extractor. */
    fun extractDate(text: String): String? = DocumentDates.firstDate(text)

    fun extractAmount(text: String): String? {
        val m = AMOUNT_PATTERN.find(text) ?: return null
        return "${m.groupValues[1]} ${m.groupValues[2]}"
    }
}

/** Backwards-compatible facade used by the scanner and view model. */
object Classifier {
    fun classify(text: String, fileName: String, pdfAuthor: String? = null): Classification =
        LocalRulesClassifier.classify(text, fileName, pdfAuthor)

    fun extractDate(text: String): String? = LocalRulesClassifier.extractDate(text)
    fun extractDates(text: String): List<FoundDate> = DocumentDates.extractAll(text)
    fun extractAmount(text: String): String? = LocalRulesClassifier.extractAmount(text)
    fun extractEntity(text: String): String? = DistinctiveMark.extract(text, null)
}

/**
 * Builds the topic phrase used for naming (v0.3): the document's OWN words
 * win — an explicit heading related to the winning category first, then a
 * genuine first-line title related to it — and only then the rule's curated
 * phrase. A title is accepted only if it relates to the winning category's
 * vocabulary, so a generic opener («مقدمة عامة عن الملف») or an unrelated
 * first line can no longer hijack the name (diagnosis cases 4–5).
 */
object TopicPhrase {

    private val GENERIC_TITLES = setOf(
        "تقرير", "مستند", "ملف", "عام", "جديد", "الرئيسية", "صفحة", "document",
        "untitled", "new", "file", "report", "page", "دليل"
    )
    private val TRAILING_CONNECTORS = setOf("في", "من", "على", "إلى", "عن", "و", "أو", "the", "of", "a", "an")
    /** Structural openers are body headings, never the document title. */
    private val STRUCTURAL_FIRST_WORDS = setOf("الفصل", "الباب", "المقدمة", "مقدمة")

    private val LETTERHEAD_START =
        Regex("""^(شركة|مؤسسة|جامعة|بنك|مستشفى|وزارة|هيئة|معمل|فندق)\s""")

    fun extract(text: String, rule: SignalRule): String {
        headingTitle(text, rule)?.let { return it }
        firstLineTitle(text, rule)?.let { return it }
        return rule.topicPhrase
    }

    /**
     * The document's OWN headline (v0.4): an explicit heading or a genuine
     * first-line title related to [rule] — never the rule's canned phrase.
     * Null when the document offers no usable headline of its own.
     */
    fun headline(text: String, rule: SignalRule): String? =
        headingTitle(text, rule) ?: firstLineTitle(text, rule)

    /** Title acceptance without a winning rule (review files): hygiene only. */
    fun titleOnly(text: String): String? = firstLineTitle(text, null)

    /** Backwards-compatible alias (v0.2 name). */
    fun titleFromText(text: String): String? = titleOnly(text)

    /** An explicit heading line (## …) near the top that relates to the winner. */
    private fun headingTitle(text: String, rule: SignalRule): String? {
        for (raw in text.lineSequence().take(10)) {
            val line = raw.trim()
            if (!line.startsWith("## ")) continue
            val candidate = cleanCandidate(line.removePrefix("## ")) ?: continue
            if (relates(candidate, rule)) return candidate
        }
        return null
    }

    /**
     * One of the first two content lines (letterhead lines skipped), if it is
     * a clean 2–6 word title — and, when [rule] is given, related to it.
     */
    private fun firstLineTitle(text: String, rule: SignalRule?): String? {
        var considered = 0
        for (raw in text.lineSequence()) {
            if (considered >= 2) break
            val line = raw.trim().trim('#', '-', '*', '•', ' ', '\t')
            if (line.length < 4) continue
            // A letterhead line (company/institution name) is the distinctive
            // mark, not the title — skip it without spending a candidate slot.
            if (LETTERHEAD_START.containsMatchIn(line)) continue
            considered++
            val candidate = cleanCandidate(line) ?: continue
            if (rule != null && !relates(candidate, rule)) continue
            return candidate
        }
        return null
    }

    /** Cleans one raw line into a title candidate, or rejects it (null). */
    private fun cleanCandidate(rawLine: String): String? {
        var line = rawLine.trim()
        // Table/list lines (2+ commas) are data, not titles.
        if (line.count { it == ',' || it == '،' } >= 2) return null
        // Parenthesised glosses are body-heading decoration, not a title.
        if (line.contains('(') || line.contains(')') || line.contains('（') || line.contains('）')) return null
        if (line.endsWith(':') || line.endsWith('：')) return null
        // Only the first sentence of the line can be the title.
        line = line.split('.', '。').first().trim()
        // An Arabic comma splits the title into parts — it must not discard
        // the whole title (diagnosis case 5); treat it as a word separator.
        line = line.replace('،', ' ').replace(',', ' ')
        if (line.count { it.isDigit() } > 2) return null
        var words = line.split(Regex("""\s+"""))
            .map { it.trim(':', '؛', ';', '-', '–') }
            .filter { it.isNotBlank() }
        if (words.size !in 2..6) return null
        if (words.first() in STRUCTURAL_FIRST_WORDS) return null
        val lowered = words.map { it.lowercase(Locale.ROOT) }
        if (lowered.all { it in GENERIC_TITLES }) return null
        if (lowered.first() in GENERIC_TITLES && words.size <= 3) return null
        while (words.size > 2 && words.last().lowercase(Locale.ROOT) in TRAILING_CONNECTORS) {
            words = words.dropLast(1)
        }
        if (words.size > 5) words = words.take(5)
        if (words.size < 2) return null
        return words.joinToString(" ")
    }

    /** Does this title share vocabulary with the winning rule's signals? */
    private fun relates(candidate: String, rule: SignalRule): Boolean {
        val candLower = candidate.lowercase(Locale.ROOT)
        val signals = rule.phrases.map { it.first } + rule.keywords.map { it.first }
        if (signals.any { SignalMatching.matches(candLower, it) }) return true
        val signalWords = signals
            .flatMap { it.lowercase(Locale.ROOT).split(Regex("""\s+""")) }
            .map { stripWord(it) }
            .filter { it.length >= 3 }
            .toSet()
        return candLower.split(Regex("""\s+"""))
            .map { stripWord(it) }
            .any { it.length >= 3 && it in signalWords }
    }

    /** Strips Arabic clitic prefixes (وال/ال/و) and edge punctuation for comparison. */
    private fun stripWord(w: String): String {
        var s = w.trim { !it.isLetterOrDigit() }
        s = when {
            s.startsWith("وال") -> s.drop(3)
            s.startsWith("ال") -> s.drop(2)
            s.startsWith("و") -> s.drop(1)
            else -> s
        }
        return s
    }
}

/**
 * Level 2 of the v0.4 two-level model: the subfolder a file lands in inside
 * its level-1 category folder. Resolution order:
 *  1. The winning rule's own normalised subtopic (Hamdy's words for poultry:
 *     تهوية / أمراض دواجن / تحليل / التغذية والأعلاف / الأوزان ومعدلات النمو).
 *  2. The document's own headline, shortened to a concise folder name —
 *     level 2 is named from the file's headline, per Hamdy's clarification.
 *  3. Null — no confident subtopic: level 1 only, flagged for review.
 */
object Subtopics {

    private const val MAX_WORDS = 4

    fun resolve(text: String, rule: SignalRule): String? {
        rule.subtopic?.let { return it }
        val headline = TopicPhrase.headline(text, rule) ?: return null
        return concise(headline, rule.category)
    }

    /** Shortens a headline phrase into a folder-ready name, or rejects it. */
    fun concise(phrase: String, category: String): String? {
        var words = phrase.trim()
            .replace(Regex("""[\\/:*?"<>|]+"""), " ")
            .split(Regex("""\s+"""))
            .filter { it.isNotBlank() }
        if (words.size > MAX_WORDS) words = words.take(MAX_WORDS)
        if (words.isEmpty()) return null
        val name = words.joinToString(" ").trim()
        // A "subtopic" that just repeats the level-1 folder adds nothing.
        if (name == category) return null
        return name
    }
}

/**
 * The distinctive mark for a file name (naming-fix spec, in priority order):
 * company/institution → engineer/author credits (مهندس / إعداد / تأليف / إشراف)
 * → PDF metadata author. Only marks actually found in the document are used;
 * nothing is invented.
 */
object DistinctiveMark {

    private val COMPANY_PATTERN =
        Regex("""(شركة|مؤسسة)\s+([\p{L}\d]{2,}(?:\s+[\p{L}\d]{2,}){0,2})""")
    private val INSTITUTION_PATTERN =
        Regex("""(جامعة|بنك|مستشفى|وزارة|هيئة|معمل|فندق)\s+([\p{L}\d]{2,}(?:\s+[\p{L}\d]{2,}){0,2})""")
    private val NAME = """([\p{L}]{2,}(?:\s+[\p{L}]{2,}){1,2})"""
    private val ENGINEER_PATTERN =
        Regex("""(?:المهندس|مهندس|م\.)\s+$NAME""")
    private val CREDIT_PATTERN =
        Regex("""(?:إعداد|تأليف|إشراف)\s*:?\s*(?:المهندس\s+|م\.\s*)?$NAME""")
    private val CREDIT_ENGINEER_PATTERN =
        Regex("""(?:إعداد|تأليف|إشراف)\s*:?\s*(?:المهندس\s+|م\.\s*)$NAME""")

    fun extract(text: String, pdfAuthor: String?): String? {
        COMPANY_PATTERN.find(text)?.let { return it.value.trim().take(40) }
        CREDIT_ENGINEER_PATTERN.find(text)?.let { return "م-" + it.groupValues[1].trim().replace(Regex("""\s+"""), "-") }
        ENGINEER_PATTERN.find(text)?.let { return "م-" + it.groupValues[1].trim().replace(Regex("""\s+"""), "-") }
        CREDIT_PATTERN.find(text)?.let { return it.groupValues[1].trim().take(40) }
        INSTITUTION_PATTERN.find(text)?.let { return it.value.trim().take(40) }
        val author = pdfAuthor?.trim()?.takeIf { it.length in 3..40 && it.any { c -> c.isLetter() } }
        return author
    }
}

/**
 * Builds the v0.2 rename pattern (naming-fix spec):
 *   التاريخ_عبارة-الموضوع_العلامة-المميزة_المبلغ.الامتداد
 * e.g. 2026-11_التهوية-في-عنابر-الدواجن_شركة-النور.pdf
 * The topic segment is guaranteed to be at least two words — a file name is
 * never a single bare word.
 */
object FilenameSuggester {

    fun suggest(
        originalName: String,
        topicPhrase: String,
        fallbackTopic: String,
        date: String?,
        amount: String?,
        mark: String?
    ): String {
        val ext = originalName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val datePart = date?.take(7) ?: "بدون-تاريخ" // yyyy-MM for chronological sorting
        var topic = topicPhrase.trim()
        if (topic.split(Regex("""\s+""")).filter { it.isNotBlank() }.size < 2) {
            topic = fallbackTopic.trim()
        }
        if (topic.split(Regex("""\s+""")).filter { it.isNotBlank() }.size < 2) {
            topic = "$topic ملفات"
        }
        val parts = mutableListOf(datePart, topic.replace(Regex("""\s+"""), "-"))
        mark?.trim()?.takeIf { it.isNotBlank() }?.let { parts.add(it.replace(Regex("""\s+"""), "-")) }
        amount?.trim()?.takeIf { it.isNotBlank() }?.let { parts.add(it.replace(Regex("""\s+"""), "-")) }
        val base = parts.joinToString("_")
            .replace(Regex("""[\\/:*?"<>|]+"""), "-")
            .replace(Regex("""-+"""), "-")
            .take(110)
        return if (ext.isNotEmpty()) "$base.$ext" else base
    }

    /** Convenience overload matching the classification result. */
    fun suggest(originalName: String, c: Classification): String =
        suggest(originalName, c.topicPhrase, c.category, c.date, c.amount, c.entity)
}
