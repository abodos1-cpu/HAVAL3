package com.example.data.audio

import androidx.compose.runtime.Immutable
import com.example.data.advisor.AthkarKind
import com.example.data.advisor.SmartVehicleLibrary

/**
 * Curated human Arabic / Saudi male voice personas synthesized via Firebase AI Logic
 * (`gemini-3.1-flash-tts-preview`) for calm, reverent, crystal-clear Athkar recitation.
 */
enum class AthkarVoicePersona(
    val id: String,
    val geminiVoiceName: String,
    val titleAr: String,
    val subtitleAr: String,
    val badgeAr: String,
    val deliveryInstruction: String
) {
    SAUDI_SHEIKH_CHARON(
        id = "saudi_charon",
        geminiVoiceName = "Charon",
        titleAr = "الشيخ الوقور (سعودي هادئ وعميق)",
        subtitleAr = "صوت رجالي بشري هادئ وعميق بلسان عربي فصيح وخشوع متزن — موصى به للأذكار",
        badgeAr = "الأكثر هدوءاً ووقاراً",
        deliveryInstruction = "اقرأ الذكر الإسلامي التالي بصوت رجل سعودي بشري طبيعي هادئ وعميق وخاشع، " +
            "بلسان عربي فصيح ومخارج حروف صحيحة وتشكيل دقيق، بسرعة بطيئة متأنية مطمئنة كصوت المشايخ القراء، " +
            "دون أي مقدمات أو تعليق أو إضافات قبل أو بعد النص، واقرأه كاملاً من أول حرف إلى آخر حرف:"
    ),
    IMAM_DEEP_ALGENIB(
        id = "imam_algenib",
        geminiVoiceName = "Algenib",
        titleAr = "الإمام الخاشع (صوت غليظ دافئ)",
        subtitleAr = "نبرة رجالية غليظة وعميقة ووقورة تشبه أصوات أئمة المساجد بالسكينة والتأني",
        badgeAr = "صوت غليظ خاشع",
        deliveryInstruction = "اقرأ الذكر الإسلامي التالي بصوت رجل عربي سعودي غليظ وعميق ودافئ جداً، " +
            "بنبرة إمام مسجد خاشعة ومتأنية للغاية وواضحة المخارج بالتشكيل الكامل، بسرعة بطيئة مطمئنة، " +
            "دون إضافة أي كلمة قبل أو بعد النص:"
    ),
    SAUDI_CLEAR_ORUS(
        id = "saudi_orus",
        geminiVoiceName = "Orus",
        titleAr = "الصوت الرصين (واضح المخارج)",
        subtitleAr = "صوت رجالي سعودي رصين وثابت عالي الوضوح والنقاء داخل مقصورة السيارة أثناء القيادة",
        badgeAr = "أعلى وضوح بالقيادة",
        deliveryInstruction = "اقرأ الذكر الإسلامي التالي بصوت رجل سعودي رصين وثابت ومخارج حروف شديدة الوضوح والنقاء، " +
            "ببطء ووقار وتشكيل عربي فصيح سليم مئة بالمئة، دون أي كلام إضافي قبل أو بعد النص:"
    ),
    CALM_WARM_ENCELADUS(
        id = "calm_enceladus",
        geminiVoiceName = "Enceladus",
        titleAr = "الصوت المطمئن (هادئ متأنٍ)",
        subtitleAr = "صوت رجالي بشري لين ودافئ بطيء الإيقاع يبعث على السكينة والطمأنينة",
        badgeAr = "إيقاع بطيء مريح",
        deliveryInstruction = "اقرأ الذكر الإسلامي التالي بصوت رجل عربي دافئ وهادئ جداً وخاشع " +
            "بنبرة مطمئنة بطيئة ومرتّلة برفق مع التشكيل العربي الصحيح والمخارج السليمة، دون أي مقدمات:"
    ),
    ELOQUENT_ALNILAM(
        id = "eloquent_alnilam",
        geminiVoiceName = "Alnilam",
        titleAr = "القارئ الفصيح (جهوري متزن)",
        subtitleAr = "صوت رجالي جهوري متزن وعميق بلسان عربي فصيح مناسب لدعاء الركوب والسفر",
        badgeAr = "جهوري فصيح",
        deliveryInstruction = "اقرأ الذكر الإسلامي التالي بصوت رجل سعودي جهوري متزن وعميق بلسان عربي فصيح " +
            "ومخارج سليمة وإيقاع هادئ غير سريع مع التزام كامل بالتشكيل، دون أي إضافات:"
    );

    companion object {
        val DEFAULT: AthkarVoicePersona = SAUDI_SHEIKH_CHARON

        fun fromId(id: String?): AthkarVoicePersona =
            entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/**
 * Fully vowelled (مشكّلة بالكامل) Classical Arabic scripts so the neural voice pronounces
 * every single letter and harakah accurately from the very first syllable.
 */
object AthkarSpeechScripts {

    const val SCREEN_POWER_VOWELLED =
        "بِسْمِ اللَّهِ، تَوَكَّلْتُ عَلَى اللَّهِ."

    const val EXIT_HOME_VOWELLED =
        "بِسْمِ اللَّهِ، تَوَكَّلْتُ عَلَى اللَّهِ، وَلَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ."

    const val RIDING_VOWELLED =
        "سُبْحَانَ الَّذِي سَخَّرَ لَنَا هَٰذَا وَمَا كُنَّا لَهُ مُقْرِنِينَ، وَإِنَّا إِلَىٰ رَبِّنَا لَمُنْقَلِبُونَ."

    const val TRAVEL_VOWELLED =
        "اللَّهُمَّ إِنَّا نَسْأَلُكَ فِي سَفَرِنَا هَٰذَا الْبِرَّ وَالتَّقْوَىٰ، وَمِنَ الْعَمَلِ مَا تَرْضَىٰ، " +
            "اللَّهُمَّ هَوِّنْ عَلَيْنَا سَفَرِنَا هَٰذَا وَاطْوِ عَنَّا بُعْدَهُ."

    fun vowelledScriptFor(kind: AthkarKind): String = when (kind) {
        AthkarKind.SCREEN_POWER -> SCREEN_POWER_VOWELLED
        AthkarKind.EXIT_HOME -> EXIT_HOME_VOWELLED
        AthkarKind.RIDING -> RIDING_VOWELLED
        AthkarKind.TRAVEL -> TRAVEL_VOWELLED
    }

    fun inferKindFromText(rawText: String): AthkarKind? {
        val clean = rawText.trim()
        return when {
            clean == SmartVehicleLibrary.ATHKAR_EXIT_HOME_TEXT ||
                clean.contains("لا حول ولا قوة") ||
                clean.contains("وَلَا حَوْلَ") -> AthkarKind.EXIT_HOME

            clean == SmartVehicleLibrary.ATHKAR_SCREEN_POWER_TEXT ||
                (clean.contains("توكلت على الله") && clean.length < 36) -> AthkarKind.SCREEN_POWER

            clean.contains("سخر لنا") || clean.contains("سَخَّرَ لَنَا") -> AthkarKind.RIDING

            clean.contains("سفرنا") || clean.contains("سَفَرِنَا") -> AthkarKind.TRAVEL

            else -> null
        }
    }

    fun resolveVowelledText(rawText: String, kindHint: AthkarKind? = null): String {
        val kind = kindHint ?: inferKindFromText(rawText)
        return if (kind != null) vowelledScriptFor(kind) else rawText.trim()
    }
}

@Immutable
data class AthkarVoicePreviewState(
    val isDialogOpen: Boolean = false,
    val selectedSampleKind: AthkarKind = AthkarKind.EXIT_HOME,
    val previewingVoiceId: String? = null,
    val isLoadingAudio: Boolean = false,
    val isPlayingAudio: Boolean = false,
    val cachedVoiceIds: Set<String> = emptySet(),
    val isPrecachingAll: Boolean = false,
    val precacheStatusAr: String? = null,
    val errorMessageAr: String? = null
)
