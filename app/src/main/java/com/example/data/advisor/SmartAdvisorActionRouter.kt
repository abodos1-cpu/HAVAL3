package com.example.data.advisor

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.example.data.phone.HeadUnitCallBridge
import com.example.data.phone.cleanDialablePhoneNumber
import com.example.data.phone.formatWhatsAppPhoneDigits
import java.net.URLEncoder
import java.util.Locale

data class ResolvedContactTarget(
    val displayName: String,
    val phoneNumber: String
)

data class PendingAdvisorCallConfirmation(
    val displayName: String,
    val phoneNumber: String,
    val originalQuery: String
)

/**
 * Resolves contacts and launches safe external Android intents (Google Navigation / Geo search,
 * confirmed calling via HeadUnitCallBridge / ACTION_DIAL, WhatsApp with prefilled Arabic text,
 * and web search) as well as offline deterministic command matching when there is no internet.
 */
object SmartAdvisorActionRouter {

    /**
     * Launches turn-by-turn navigation or nearby place search (e.g. nearest gas station, tire shop,
     * workshop) using google.navigation / geo URIs, falling back to the user's preferred nav launcher.
     */
    fun launchExternalNavigation(
        context: Context,
        query: String,
        latitude: Double?,
        longitude: Double?,
        onFallbackOpenPreferred: (String?) -> Unit
    ): Boolean {
        val safeQuery = query.trim().take(120)
        if (safeQuery.isBlank()) {
            onFallbackOpenPreferred(null)
            return true
        }
        val encoded = runCatching { URLEncoder.encode(safeQuery, "UTF-8") }.getOrDefault(safeQuery)
        val isNearbySearch = safeQuery.contains("أقرب") ||
            safeQuery.contains("محطة") ||
            safeQuery.contains("بنشر") ||
            safeQuery.contains("ورشة") ||
            safeQuery.contains("مطعم") ||
            safeQuery.contains("استراحة") ||
            safeQuery.contains("مسجد") ||
            safeQuery.contains("مستشفى") ||
            safeQuery.contains("صيدلية")

        val uris = buildList {
            if (isNearbySearch) {
                if (latitude != null && longitude != null && latitude.isFinite() && longitude.isFinite()) {
                    add(Uri.parse("geo:$latitude,$longitude?q=$encoded"))
                } else {
                    add(Uri.parse("geo:0,0?q=$encoded"))
                }
                add(Uri.parse("google.navigation:q=$encoded"))
            } else {
                add(Uri.parse("google.navigation:q=$encoded"))
                if (latitude != null && longitude != null && latitude.isFinite() && longitude.isFinite()) {
                    add(Uri.parse("geo:$latitude,$longitude?q=$encoded"))
                } else {
                    add(Uri.parse("geo:0,0?q=$encoded"))
                }
            }
        }

        for (uri in uris) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    setPackage("com.google.android.apps.maps")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                    return true
                }
            } catch (_: Exception) {
            }
            try {
                val genericIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (genericIntent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(genericIntent)
                    return true
                }
            } catch (_: Exception) {
            }
        }

        onFallbackOpenPreferred(safeQuery)
        return true
    }

    /**
     * Searches Android Contacts (when READ_CONTACTS is already granted) by display name or digits.
     * Never throws or crashes if permission is denied.
     */
    fun findMatchingContact(
        context: Context,
        contactNameQuery: String,
        rawPhoneNumber: String = ""
    ): ResolvedContactTarget? {
        val directClean = cleanDialablePhoneNumber(rawPhoneNumber)
        if (directClean.length >= 4) {
            val label = contactNameQuery.trim().ifBlank { directClean }
            return ResolvedContactTarget(displayName = label, phoneNumber = directClean)
        }

        val query = contactNameQuery.trim()
        if (query.isBlank()) return null

        val digitsFromQuery = cleanDialablePhoneNumber(query)
        if (digitsFromQuery.length >= 7) {
            return ResolvedContactTarget(displayName = digitsFromQuery, phoneNumber = digitsFromQuery)
        }

        val hasContactsPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasContactsPerm) return null

        val normalizedQuery = normalizeArabicForSearch(query)
        return runCatching {
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            var bestMatch: ResolvedContactTarget? = null
            var bestScore = -1
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                if (nameIdx < 0 || numIdx < 0) return@use
                var scanned = 0
                while (cursor.moveToNext() && scanned < 2_500) {
                    scanned++
                    val name = cursor.getString(nameIdx)?.trim().orEmpty()
                    val num = cleanDialablePhoneNumber(cursor.getString(numIdx).orEmpty())
                    if (name.isBlank() || num.length < 3) continue
                    val normName = normalizeArabicForSearch(name)
                    val score = when {
                        normName == normalizedQuery -> 100
                        normName.startsWith(normalizedQuery) -> 80
                        normName.contains(normalizedQuery) -> 60
                        normalizedQuery.length >= 3 && normalizedQuery.split(" ").all { token ->
                            token.isNotBlank() && normName.contains(token)
                        } -> 50
                        else -> -1
                    }
                    if (score > bestScore) {
                        bestScore = score
                        bestMatch = ResolvedContactTarget(displayName = name, phoneNumber = num)
                        if (score == 100) break
                    }
                }
            }
            bestMatch
        }.getOrNull()
    }

    /**
     * Places a call safely AFTER user confirms in the quick confirmation bar.
     * Uses ACTION_DIAL / HeadUnitCallBridge so it works reliably on both car head units and phones.
     */
    fun placeConfirmedCall(
        context: Context,
        phoneNumber: String,
        preferredPhoneAppPackage: String = ""
    ): Boolean {
        val cleaned = cleanDialablePhoneNumber(phoneNumber)
        if (cleaned.isBlank()) return false

        if (preferredPhoneAppPackage.isNotBlank()) {
            val env = HeadUnitCallBridge.detectCallingEnvironment(context)
            val app = HeadUnitCallBridge.findAppByPackage(context, preferredPhoneAppPackage, env.hasSimOrTelecomAccount)
            if (app != null && HeadUnitCallBridge.launchInstalledBtPhoneApp(context, app, cleaned)) {
                return true
            }
        }

        val hasCallPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
        if (hasCallPerm) {
            try {
                val callIntent = Intent(Intent.ACTION_CALL, Uri.parse("tel:${Uri.encode(cleaned)}")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (callIntent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(callIntent)
                    return true
                }
            } catch (_: Exception) {
            }
        }

        return try {
            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(cleaned)}")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(dialIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Opens WhatsApp with a pre-filled Arabic message (and phone number when resolved).
     */
    fun launchWhatsAppMessage(
        context: Context,
        phoneNumber: String,
        messageText: String
    ): Boolean {
        val waDigits = formatWhatsAppPhoneDigits(phoneNumber)
        val encodedText = runCatching { URLEncoder.encode(messageText.trim(), "UTF-8") }.getOrDefault("")
        val whatsAppPkg = HeadUnitCallBridge.detectCallingEnvironment(context).whatsAppPackage

        val candidateUris = buildList {
            if (waDigits.isNotBlank() && encodedText.isNotBlank()) {
                add(Uri.parse("https://wa.me/$waDigits?text=$encodedText"))
                add(Uri.parse("whatsapp://send?phone=$waDigits&text=$encodedText"))
            } else if (waDigits.isNotBlank()) {
                add(Uri.parse("https://wa.me/$waDigits"))
                add(Uri.parse("whatsapp://send?phone=$waDigits"))
            } else if (encodedText.isNotBlank()) {
                add(Uri.parse("whatsapp://send?text=$encodedText"))
                add(Uri.parse("https://api.whatsapp.com/send?text=$encodedText"))
            }
        }

        for (uri in candidateUris) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    if (!whatsAppPkg.isNullOrBlank()) setPackage(whatsAppPkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                    return true
                }
            } catch (_: Exception) {
            }
        }

        // Generic share fallback targeting WhatsApp if installed
        if (messageText.isNotBlank()) {
            try {
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, messageText.trim())
                    if (!whatsAppPkg.isNullOrBlank()) setPackage(whatsAppPkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (sendIntent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(sendIntent)
                    return true
                }
            } catch (_: Exception) {
            }
        }
        return false
    }

    /**
     * Opens a Google web search in the system browser for an explicit external search query.
     */
    fun launchWebSearch(context: Context, query: String): Boolean {
        val clean = query.trim().take(160)
        if (clean.isBlank()) return false
        val encoded = runCatching { URLEncoder.encode(clean, "UTF-8") }.getOrDefault(clean)
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$encoded")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Sub-100ms local Arabic command matcher executed BEFORE calling cloud AI so essential
     * cockpit navigation, Quran radio controls, themes, and live telemetry/prayer/weather
     * queries respond instantly both online and offline.
     */
    fun matchLocalFastPathCommand(rawUtterance: String): Pair<AdvisorActionType, Map<String, String>>? {
        val norm = normalizeArabicForSearch(rawUtterance)
        if (norm.isBlank()) return null

        val hasStopVerb = norm.contains("وقف") || norm.contains("ايقاف") ||
            norm.contains("قفل") || norm.contains("اغلق") || norm.contains("سكر") ||
            norm.contains("طفي") || norm.contains("اطفي") || norm.contains("اسكت") ||
            norm.contains("اكتم")
        val hasOpenVerb = norm.contains("افتح") || norm.contains("شاشه") ||
            norm.contains("صفحه") || norm.contains("روح") || norm.contains("انتقل") ||
            norm.contains("وديني") || norm.contains("رجعني") || norm.contains("ارجع")
        val hasThemeWord = norm.contains("ثيم") || norm.contains("خلفيه") ||
            norm.contains("منظر") || norm.contains("الوان")

        return when {
            // 1. Off-Road / البر close & open
            (hasStopVerb || norm.contains("اطلع") || norm.contains("خروج")) &&
                (norm.contains("البر") || norm.contains("اوف رود") || norm.contains("اوفرود") || norm.contains("4x4") || norm.contains("تطعيس")) ->
                AdvisorActionType.CLOSE_OFFROAD to emptyMap()

            norm.contains("وضع البر") || norm.contains("شغل البر") || norm.contains("افتح البر") ||
                norm.contains("شاشه البر") || norm.contains("اوف رود") || norm.contains("اوفرود") ||
                norm.contains("تطعيس") ->
                AdvisorActionType.OPEN_OFFROAD to emptyMap()

            // 2. Mini map toggle (must come before generic maps open)
            norm.contains("خريطه مصغره") || norm.contains("الخريطه المصغره") || norm.contains("الميني ماب") ->
                AdvisorActionType.TOGGLE_MINI_MAP to emptyMap()

            // 3. Quran radio stop / play / open screen
            hasStopVerb && (norm.contains("قران") || norm.contains("القران") || norm.contains("اذاعه") || norm.contains("الاذاعه")) ->
                AdvisorActionType.STOP_QURAN to emptyMap()

            (norm.contains("شغل") || norm.contains("اسمع") || norm.contains("بث") || norm.contains("اذاعه")) &&
                (norm.contains("قران") || norm.contains("القران")) ->
                AdvisorActionType.PLAY_QURAN to emptyMap()

            hasOpenVerb && (norm.contains("قران") || norm.contains("القران") || norm.contains("الصوتيات")) ->
                AdvisorActionType.OPEN_QURAN to emptyMap()

            norm == "قران" || norm == "القران" || norm.contains("اذاعه القران") ->
                AdvisorActionType.PLAY_QURAN to emptyMap()

            // 4. Specific theme switching (الرياض / الصحراء / العلا / ليلي)
            hasThemeWord && (norm.contains("الرياض") || norm.contains("رياض")) ->
                AdvisorActionType.CHANGE_THEME to mapOf("sceneId" to "riyadh_towers", "themeKey" to "riyadh")

            hasThemeWord && (norm.contains("الصحراء") || norm.contains("صحراء") || norm.contains("نفود") || norm.contains("رمال") || norm.contains("البر")) ->
                AdvisorActionType.CHANGE_THEME to mapOf("sceneId" to "desert", "themeKey" to "desert")

            hasThemeWord && (norm.contains("العلا") || norm.contains("للعلا") || norm.contains("الفيل")) ->
                AdvisorActionType.CHANGE_THEME to mapOf("sceneId" to "alula_elephant_rock", "themeKey" to "alula")

            hasThemeWord && (norm.contains("ليلي") || norm.contains("الليل") || norm.contains("داكن") || norm.contains("اسود")) ->
                AdvisorActionType.CHANGE_THEME to mapOf("sceneId" to "obsidian_sky", "themeKey" to "night")

            // 5. Home screen navigation
            norm.contains("الرئيسيه") || norm.contains("الشاشه الرئيسيه") ||
                norm.contains("الواجهه الرئيسيه") || norm.contains("الصفحه الرئيسيه") ->
                AdvisorActionType.OPEN_HOME to emptyMap()

            // 6. OBD scan & Athkar
            norm.contains("فحص") && (norm.contains("obd") || norm.contains("اعطال") || norm.contains("كمبيوتر") || norm.contains("او بي دي")) ->
                AdvisorActionType.RUN_OBD_SCAN to emptyMap()

            norm.contains("اذكار") || norm.contains("دعاء السفر") || norm.contains("دعاء الركوب") ->
                AdvisorActionType.PLAY_ATHKAR to emptyMap()

            // 7. Day/Night toggle
            norm.contains("الوضع الليلي") || norm.contains("الوضع النهاري") ||
                (norm.contains("ليلي") && norm.contains("نهاري")) ->
                AdvisorActionType.TOGGLE_DAY_NIGHT to emptyMap()

            // 8. Live Vehicle Telemetry readouts (engine temp, gearbox temp, tires, battery, summary)
            (norm.contains("حراره") || norm.contains("درجه")) &&
                (norm.contains("محرك") || norm.contains("مكينه") || norm.contains("ماكينه") || norm.contains("رديتر")) &&
                (norm.contains("قير") || norm.contains("جير")) ->
                AdvisorActionType.READ_TELEMETRY to mapOf("metric" to "all")

            (norm.contains("حراره") || norm.contains("درجه")) &&
                (norm.contains("محرك") || norm.contains("مكينه") || norm.contains("ماكينه") || norm.contains("رديتر")) ->
                AdvisorActionType.READ_TELEMETRY to mapOf("metric" to "engine_temp")

            (norm.contains("حراره") || norm.contains("درجه")) &&
                (norm.contains("قير") || norm.contains("جير") || norm.contains("فتيس")) ->
                AdvisorActionType.READ_TELEMETRY to mapOf("metric" to "gearbox_temp")

            (norm.contains("ضغط") || norm.contains("هواء") || norm.contains("كم") || norm.contains("اقرا") || norm.contains("حاله") || norm.contains("شيك")) &&
                (norm.contains("كفر") || norm.contains("اطار")) ->
                AdvisorActionType.READ_TELEMETRY to mapOf("metric" to "tires")

            (norm.contains("بطاريه") || norm.contains("فولت")) &&
                (norm.contains("كم") || norm.contains("جهد") || norm.contains("حاله") || norm.contains("اقرا") || norm.contains("شيك") || norm.contains("كيف")) ->
                AdvisorActionType.READ_TELEMETRY to mapOf("metric" to "battery")

            norm.contains("حاله السياره") || norm.contains("كيف السياره") || norm.contains("اخبار السياره") ||
                norm.contains("قراءات السياره") || norm.contains("شيك علي السياره") ||
                norm.contains("حراره السياره") || norm.contains("وضع السياره") ->
                AdvisorActionType.READ_TELEMETRY to mapOf("metric" to "all")

            // 9. Next prayer time readout
            norm.contains("وقت الصلاه") || norm.contains("متي الصلاه") || norm.contains("متي الاذان") ||
                norm.contains("الصلاه القادمه") || norm.contains("الصلاه الجايه") ||
                norm.contains("كم باقي علي الصلاه") || norm.contains("كم باقي علي الاذان") ||
                norm.contains("متي الفجر") || norm.contains("متي الظهر") ||
                norm.contains("متي العصر") || norm.contains("متي المغرب") || norm.contains("متي العشاء") ->
                AdvisorActionType.READ_PRAYER_TIME to emptyMap()

            // 10. Weather readout
            norm.contains("حاله الطقس") || norm.contains("وش الجو") || norm.contains("كيف الجو") ||
                norm.contains("كم الحراره برا") || norm.contains("درجه الحراره برا") ||
                norm.contains("توقعات الطقس") || norm == "الطقس" || norm == "الجو" ||
                (norm.contains("اقرا") && (norm.contains("الطقس") || norm.contains("الجو"))) ->
                AdvisorActionType.READ_WEATHER to emptyMap()

            // 11. Maintenance & Customization screens
            norm.contains("الصيانه") || norm.contains("تذكير الصيانه") ||
                (norm.contains("الزيت") && hasOpenVerb) ->
                AdvisorActionType.OPEN_MAINTENANCE to emptyMap()

            norm.contains("التخصيص") || norm.contains("الاعدادات") || norm.contains("الثيمات") ->
                AdvisorActionType.OPEN_CUSTOMIZATION to emptyMap()

            // 12. Maps screen & Navigation queries
            norm.contains("اقرب محطه") || norm.contains("محطه بنزين") ->
                AdvisorActionType.NAVIGATE_MAPS to mapOf("query" to "أقرب محطة بنزين")

            norm.contains("اقرب بنشر") || norm.contains("بنشر") ->
                AdvisorActionType.NAVIGATE_MAPS to mapOf("query" to "أقرب بنشر كفرات")

            norm.contains("اقرب ورشه") || norm.contains("ورشه") ->
                AdvisorActionType.NAVIGATE_MAPS to mapOf("query" to "أقرب ورشة سيارات")

            (hasOpenVerb && (norm.contains("خريطه") || norm.contains("خرائط") || norm.contains("ملاحه"))) ||
                norm == "الخرائط" || norm == "الخريطه" || norm == "الملاحه" ->
                AdvisorActionType.NAVIGATE_MAPS to emptyMap()

            norm.startsWith("ودني ") || norm.startsWith("وجهني ") || norm.startsWith("طريق ") -> {
                val dest = rawUtterance.trim().substringAfter(" ").trim()
                if (dest.isNotBlank()) AdvisorActionType.NAVIGATE_MAPS to mapOf("query" to dest) else null
            }

            // 13. Phone Call & WhatsApp
            norm.startsWith("اتصل علي ") || norm.startsWith("اتصل ب") || norm.startsWith("كلم ") -> {
                val target = rawUtterance.trim()
                    .removePrefix("اتصل على")
                    .removePrefix("اتصل علي")
                    .removePrefix("اتصل بـ")
                    .removePrefix("اتصل ب")
                    .removePrefix("كلم")
                    .trim()
                if (target.isNotBlank()) AdvisorActionType.CALL_CONTACT to mapOf("contactName" to target) else null
            }

            norm.contains("واتساب") || norm.contains("واتس") -> {
                val cleaned = rawUtterance.trim()
                    .replace(Regex("^(?:ارسل|أرسل|ابعث|راسل)?\\s*(?:رسالة|رساله)?\\s*(?:واتساب|واتس)\\s*(?:إلى|الى|لـ|ل)?\\s*"), "")
                    .trim()
                AdvisorActionType.SEND_WHATSAPP to mapOf("messageText" to cleaned)
            }

            else -> null
        }
    }

    /**
     * Backward-compatible alias used when offline or for immediate hands-free cockpit controls.
     */
    fun matchOfflineQuickCommand(rawUtterance: String): Pair<AdvisorActionType, Map<String, String>>? =
        matchLocalFastPathCommand(rawUtterance)

    internal fun normalizeArabicForSearch(input: String): String {
        return input.lowercase(Locale.ROOT)
            .replace(Regex("[\\u064B-\\u065F\\u0670]"), "")
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ة', 'ه')
            .replace('ى', 'ي')
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
