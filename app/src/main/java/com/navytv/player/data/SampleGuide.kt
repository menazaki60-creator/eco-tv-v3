package com.navytv.player.data

import com.navytv.player.BuildConfig
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Debug-only in-memory XMLTV sample covering 24 shipped channels from free.m3u across a 12-hour
 * window centred on `nowMs`. Never written to disk and never used in release builds.
 */
object SampleGuide {

    private data class Slot(
        val title: String,
        val desc: String,
        val category: String,
        val durationMin: Int,
        val year: String? = null
    )

    private data class SampleChannel(
        val id: String,
        val displayName: String,
        val offsetMin: Int,
        val slots: List<Slot>
    )

    private const val HALF_WINDOW_MS = 6L * 3600_000L
    private const val THIRTY_MIN_MS = 30L * 60_000L

    fun build(nowMs: Long = System.currentTimeMillis()): Guide {
        if (!BuildConfig.DEBUG) return Guide(emptyList(), emptyMap(), emptyMap(), emptyMap())
        val xml = generateXml(nowMs)
        return XmltvParser.parse(xml.byteInputStream(Charsets.UTF_8), nowMs)
    }

    internal fun generateXml(nowMs: Long): String {
        val fmt = SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val baseStartMs = (nowMs - HALF_WINDOW_MS) - ((nowMs - HALF_WINDOW_MS) % THIRTY_MIN_MS)
        val endLimitMs = nowMs + HALF_WINDOW_MS + THIRTY_MIN_MS

        val sb = StringBuilder(32_768)
        sb.append("""<?xml version="1.0" encoding="UTF-8"?>""").append('\n')
        sb.append("<tv>\n")

        for (ch in CHANNELS) {
            val id = esc(ch.id)
            val name = esc(ch.displayName)
            sb.append("  <channel id=\"").append(id).append("\">")
            sb.append("<display-name>").append(name).append("</display-name>")
            sb.append("</channel>\n")
        }

        for (ch in CHANNELS) {
            val id = esc(ch.id)
            var cursor = baseStartMs - ch.offsetMin * 60_000L
            var idx = 0
            while (cursor < endLimitMs) {
                val slot = ch.slots[idx % ch.slots.size]
                val stop = cursor + slot.durationMin * 60_000L
                if (stop > baseStartMs) {
                    sb.append("  <programme start=\"").append(fmt.format(cursor))
                        .append("\" stop=\"").append(fmt.format(stop))
                        .append("\" channel=\"").append(id).append("\">\n")
                    sb.append("    <title lang=\"ar\">").append(esc(slot.title)).append("</title>\n")
                    sb.append("    <desc lang=\"ar\">").append(esc(slot.desc)).append("</desc>\n")
                    sb.append("    <category lang=\"ar\">").append(esc(slot.category)).append("</category>\n")
                    if (slot.year != null) {
                        sb.append("    <date>").append(esc(slot.year)).append("</date>\n")
                    }
                    sb.append("  </programme>\n")
                }
                cursor = stop
                idx++
            }
        }

        sb.append("</tv>\n")
        return sb.toString()
    }

    private fun esc(s: String): String = buildString(s.length) {
        for (c in s) {
            when (c) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(c)
            }
        }
    }

    private val LEBANON_NEWS_SLOTS = listOf(
        Slot("صباح جديد", "جولة صباحية في أبرز الأخبار المحلية والطقس وحوارات المجتمع.", "أخبار", 60, "2026"),
        Slot("مباشر من بيروت", "متابعة ميدانية لآخر التطورات السياسية والاقتصادية في لبنان والمنطقة.", "أخبار", 90),
        Slot("حديث الناس", "نقاش مفتوح مع ضيوف ومختصين حول ملفات الحياة اليومية والخدمات.", "حوار", 60),
        Slot("النشرة المسائية", "تقرير شامل عن أهم أحداث اليوم مع مراسلين من عدة مدن.", "أخبار", 60, "2026"),
        Slot("مساحة حرة", "قراءة تحليلية لملفات الأسبوع بمشاركة كتاب وإعلاميين.", "برامج", 90)
    )

    private val LEBANON_ENT_SLOTS = listOf(
        Slot("نهارك سعيد", "فقرات خفيفة تجمع الموسيقى والطبخ وآخر أخبار الفن.", "ترفيه", 60),
        Slot("حكايات المدينة", "دراما اجتماعية تتابع قصص عائلتين في أحياء بيروت القديمة.", "دراما", 60, "2025"),
        Slot("سهرة موسيقية", "باقة من الأغاني العربية الكلاسيكية والمعاصرة مع لقاءات سريعة.", "موسيقى", 90),
        Slot("المسابقة الكبرى", "جولات تفاعلية وأسئلة ثقافية سريعة بمشاركة متسابقين من عدة مناطق.", "ترفيه", 60, "2026"),
        Slot("نشرة أخبار المساء", "ملخص لأهم الأخبار المحلية والعربية والعالمية.", "أخبار", 30)
    )

    private val MUSIC_SLOTS = listOf(
        Slot("أغاني الصباح", "مختارات عربية هادئة لبداية يوم مليء بالطاقة.", "موسيقى", 60),
        Slot("توب 20", "العد التنازلي لأكثر الأغاني استماعاً هذا الأسبوع.", "موسيقى", 60, "2026"),
        Slot("كلاسيكيات الطرب", "أعمال خالدة من أرشيف الغناء العربي الأصيل.", "موسيقى", 90),
        Slot("كواليس الكليب", "لقاءات قصيرة مع الفنانين والمخرجين حول أحدث الإصدارات.", "ترفيه", 30),
        Slot("سهرة نغم", "حفلات مسجلة ومقاطع حية من أبرز المهرجانات العربية.", "موسيقى", 90, "2025")
    )

    private val EGYPT_GENERAL_SLOTS = listOf(
        Slot("مصر هذا الصباح", "عناوين الصحف وأحوال الطرق وحوارات خدمية يومية.", "أخبار", 60),
        Slot("مساء الخير يا قاهرة", "حوار اجتماعي وفني مع نجوم الدراما والسينما.", "ترفيه", 90, "2026"),
        Slot("مسلسل: ظل المدينة", "تدور الأحداث حول مهندس يعود إلى الحي القديم ليكتشف أسرار عائلته.", "دراما", 60, "2025"),
        Slot("مواجهة صريحة", "تحليل هادئ لأبرز القضايا الاقتصادية والرياضية المطروحة.", "حوار", 60),
        Slot("فيلم السهرة: رحلة النيل", "قصة درامية مشوقة تجري أحداثها بين القاهرة وأسوان.", "أفلام", 90, "2024")
    )

    private val EGYPT_DRAMA_SLOTS = listOf(
        Slot("ليالي النيل", "دراما اجتماعية ترصد تحولات أسرة مصرية عبر ثلاثة أجيال.", "دراما", 60, "2025"),
        Slot("الطريق إلى الإسكندرية", "رحلة صعود شاب طموح في عالم التجارة البحرية.", "دراما", 60, "2024"),
        Slot("باب الذكريات", "حكايات متشابكة تجمع الصداقة والطموح في حي شعبي عريق.", "دراما", 90, "2026"),
        Slot("حلم على الورق", "قصة كاتبة شابة تحاول نشر روايتها الأولى وسط تحديات كثيرة.", "دراما", 60, "2023"),
        Slot("كواليس الدراما", "جولة داخل مواقع التصوير ولقاءات مع أبطال الأعمال الجديدة.", "ترفيه", 30)
    )

    private val COOKING_SLOTS = listOf(
        Slot("مطبخ الصباح", "وصفات فطور سريعة وصحية بمكونات متوفرة في كل بيت.", "طبخ", 30),
        Slot("سفرة العائلة", "أطباق رئيسية شرقية وغربية مع خطوات تحضير مبسطة.", "طبخ", 60, "2026"),
        Slot("حلويات البيت", "طرق عمل الحلويات العربية والمخبوزات المنزلية بسهولة.", "طبخ", 60),
        Slot("نكهات من العالم", "رحلة مع أطباق تقليدية من البحر المتوسط وآسيا.", "طبخ", 60, "2025"),
        Slot("تحدي الشيف", "منافسة سريعة لتحضير وجبة متكاملة خلال ثلاثين دقيقة.", "ترفيه", 30)
    )

    private val NEWS_SLOTS = listOf(
        Slot("الأخبار على رأس الساعة", "تغطية إخبارية مباشرة لآخر التطورات العربية والدولية.", "أخبار", 30, "2026"),
        Slot("العالم الآن", "متابعة متواصلة مع شبكة مراسلين وتحليلات ميدانية عاجلة.", "أخبار", 60),
        Slot("اقتصاد وأسواق", "أداء الأسواق المالية وأسعار الطاقة والتكنولوجيا والعملات.", "اقتصاد", 60, "2026"),
        Slot("ملف اليوم", "قراءة معمقة في أبرز حدث سياسي مع خبراء ومحللين.", "أخبار", 90),
        Slot("نشرة الرياضة", "نتائج البطولات الكبرى وأخبار الانتقالات والملاعب.", "رياضة", 30)
    )

    private val DOC_SLOTS = listOf(
        Slot("حكاية مكان", "رحلة بصرية في مدن تاريخية ومعمارها الأصيل عبر العصور.", "وثائقي", 60, "2025"),
        Slot("وجهات برية", "مشاهد نادرة للحياة الفطرية وتوازن الأنظمة البيئية.", "وثائقي", 60, "2024"),
        Slot("رواد العلم", "قصص علماء ومبتكرين غيّرت اكتشافاتهم تفاصيل حياتنا.", "وثائقي", 90, "2026"),
        Slot("على خطى المسافرين", "استكشاف طرق التجارة القديمة وتأثيرها في الثقافات المحلية.", "وثائقي", 60),
        Slot("عدسة قصيرة", "أفلام وثائقية قصيرة من مخرجين مستقلين حول العالم.", "وثائقي", 30)
    )

    private val KIDS_SLOTS = listOf(
        Slot("مغامرات النجوم", "فريق صغير يستكشف الكواكب ويتعلم العمل الجماعي.", "أطفال", 30, "2025"),
        Slot("عالم الأصدقاء", "قصص كوميدية ممتعة تدور في المدرسة والحديقة.", "أطفال", 30),
        Slot("المخترع الصغير", "تجارب علمية آمنة ومبتكرة تقدَّم بأسلوب مرح.", "تعليمي", 30, "2026"),
        Slot("فيلم العائلة", "مغامرة رسوم متحركة مشوقة عن الشجاعة والصداقة.", "أفلام", 90, "2024"),
        Slot("نادي الرسوم", "حلقات متتابعة من أشهر شخصيات الكرتون المحبوبة.", "أطفال", 60)
    )

    private val SPORTS_SLOTS = listOf(
        Slot("استوديو المباريات", "تحليل تكتيكي وتشكيلات الفرق قبل صافرة البداية.", "رياضة", 60, "2026"),
        Slot("مباراة اليوم", "تغطية مباشرة لأبرز مواجهات الدوري مع تعليق عربي.", "رياضة", 90, "2026"),
        Slot("ملخص الجولة", "جميع الأهداف وأهم اللقطات التحكيمية من ملاعب الأسبوع.", "رياضة", 60),
        Slot("عالم الكرة", "أخبار الأندية الأوروبية والعربية وحوارات مع النجوم.", "رياضة", 60),
        Slot("أرشيف النهائيات", "إعادة لأشهر المباريات الكلاسيكية التي صنعت التاريخ.", "رياضة", 90, "2023")
    )

    /** 24 exact tvg-id / name entries from app/src/main/assets/free.m3u. */
    private val CHANNELS = listOf(
        // Lebanon (leaving siblings unmapped so "لا يوجد دليل لهذه القناة" appears too)
        SampleChannel("AlJadeed.lb", "Al Jadeed", 0, LEBANON_NEWS_SLOTS),
        SampleChannel("LBCInternational.lb", "LBC International", 15, LEBANON_ENT_SLOTS),
        SampleChannel("FutureTV.lb", "Future TV", 30, LEBANON_NEWS_SLOTS),
        SampleChannel("AghaniAghaniTV.lb", "Aghani Aghani TV", 10, MUSIC_SLOTS),
        SampleChannel("AlManar.lb", "Al-Manar", 20, NEWS_SLOTS),

        // Egypt
        SampleChannel("AlKaheraWalNas.eg", "Al Kahera Wal Nas", 0, EGYPT_GENERAL_SLOTS),
        SampleChannel("AlKaheraWalNas2.eg", "Al Kahera Wal Nas 2", 30, EGYPT_DRAMA_SLOTS),
        SampleChannel("CBCDrama.eg", "CBC Drama", 15, EGYPT_DRAMA_SLOTS),
        SampleChannel("CBCSofra.eg", "CBC Sofra", 0, COOKING_SLOTS),
        SampleChannel("DMC.eg", "DMC", 20, EGYPT_GENERAL_SLOTS),
        SampleChannel("DMCDrama.eg", "DMC Drama", 40, EGYPT_DRAMA_SLOTS),
        SampleChannel("Mazzika.eg", "Mazzika", 10, MUSIC_SLOTS),

        // News
        SampleChannel("AlQaheraNews.eg", "Al Qahera News", 0, NEWS_SLOTS),
        SampleChannel("ExtraNews.eg", "Extra News", 15, NEWS_SLOTS),
        SampleChannel("Alarabiya.ae", "Alarabiya", 0, NEWS_SLOTS),
        SampleChannel("AlHadath.sa", "Al Hadath", 30, NEWS_SLOTS),
        SampleChannel("AlJazeera2.qa", "Al Jazeera 2", 10, NEWS_SLOTS),
        SampleChannel("AlJazeeraDocumentary.qa", "Al Jazeera Documentary", 25, DOC_SLOTS),
        SampleChannel("AsharqNews.sa", "Asharq News", 20, NEWS_SLOTS),
        SampleChannel("CNBCArabiya.ae", "CNBC Arabiya", 5, NEWS_SLOTS),

        // UAE / Entertainment / Kids / Sports
        SampleChannel("AjmanTV.ae", "Ajman TV", 15, LEBANON_ENT_SLOTS),
        SampleChannel("CartoonNetworkArabic.ae", "Cartoon Network Arabic", 0, KIDS_SLOTS),
        SampleChannel("Fatafeat.ae", "Fatafeat", 30, COOKING_SLOTS),
        SampleChannel("beINSports1.qa", "beIN Sports 1", 0, SPORTS_SLOTS)
    )
}
