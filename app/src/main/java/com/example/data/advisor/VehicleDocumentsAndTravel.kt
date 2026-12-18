package com.example.data.advisor

import java.util.Calendar
import java.util.Locale

enum class VehicleDocumentType(val id: String, val titleAr: String) {
    ISTIMARA("istimara", "الاستمارة (رخصة السير)"),
    INSURANCE("insurance", "تأمين المركبة"),
    FAHAS("fahas", "الفحص الدوري")
}

enum class DocumentExpiryStatus(val labelAr: String) {
    UNSET("غير محدد"),
    OK("سارية"),
    URGENT_30_DAYS("تنتهي قريباً"),
    EXPIRED("منتهية!")
}

data class VehicleDocumentSummary(
    val type: VehicleDocumentType,
    val expiryIsoDate: String,
    val daysRemaining: Long?,
    val status: DocumentExpiryStatus,
    val subtitleAr: String
)

object VehicleDocumentsEvaluator {
    private val ISO_DATE_REGEX = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$")

    /**
     * Validates YYYY-MM-DD Gregorian date string and returns epoch-day (days since 1970-01-01)
     * or null if invalid.
     */
    fun parseIsoDateToEpochDay(raw: String?): Long? {
        val clean = raw?.trim().orEmpty()
        val match = ISO_DATE_REGEX.matchEntire(clean) ?: return null
        val year = match.groupValues[1].toIntOrNull() ?: return null
        val month = match.groupValues[2].toIntOrNull() ?: return null
        val day = match.groupValues[3].toIntOrNull() ?: return null
        if (year !in 2020..2100 || month !in 1..12 || day !in 1..31) return null

        val cal = Calendar.getInstance().apply {
            isLenient = false
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return try {
            cal.timeInMillis / 86_400_000L
        } catch (_: Exception) {
            null
        }
    }

    fun formatIsoDateFromYmd(year: Int, month: Int, day: Int): String =
        String.format(Locale.US, "%04d-%02d-%02d", year.coerceIn(2020, 2100), month.coerceIn(1, 12), day.coerceIn(1, 31))

    fun todayEpochDay(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis / 86_400_000L
    }

    fun evaluateDocument(
        type: VehicleDocumentType,
        expiryIsoDate: String,
        todayEpochDay: Long = todayEpochDay()
    ): VehicleDocumentSummary {
        val targetDay = parseIsoDateToEpochDay(expiryIsoDate)
            ?: return VehicleDocumentSummary(
                type = type,
                expiryIsoDate = "",
                daysRemaining = null,
                status = DocumentExpiryStatus.UNSET,
                subtitleAr = "أضف تاريخ الانتهاء للتذكير قبل 30 يوماً"
            )
        val remaining = targetDay - todayEpochDay
        val status = when {
            remaining < 0L -> DocumentExpiryStatus.EXPIRED
            remaining <= 30L -> DocumentExpiryStatus.URGENT_30_DAYS
            else -> DocumentExpiryStatus.OK
        }
        val subtitle = when {
            remaining < 0L -> "منتهية منذ ${-remaining} يوم ($expiryIsoDate)"
            remaining == 0L -> "تنتهي اليوم! ($expiryIsoDate)"
            remaining <= 30L -> "متبقي $remaining يوم فقط ($expiryIsoDate)"
            else -> "متبقي $remaining يوم ($expiryIsoDate)"
        }
        return VehicleDocumentSummary(
            type = type,
            expiryIsoDate = expiryIsoDate.trim(),
            daysRemaining = remaining,
            status = status,
            subtitleAr = subtitle
        )
    }

    fun evaluateAll(
        istimaraIso: String,
        insuranceIso: String,
        fahasIso: String,
        todayEpochDay: Long = todayEpochDay()
    ): List<VehicleDocumentSummary> = listOf(
        evaluateDocument(VehicleDocumentType.ISTIMARA, istimaraIso, todayEpochDay),
        evaluateDocument(VehicleDocumentType.INSURANCE, insuranceIso, todayEpochDay),
        evaluateDocument(VehicleDocumentType.FAHAS, fahasIso, todayEpochDay)
    )

    fun buildUrgentAlertBannerText(summaries: List<VehicleDocumentSummary>): String? {
        val urgent = summaries.filter {
            it.status == DocumentExpiryStatus.EXPIRED || it.status == DocumentExpiryStatus.URGENT_30_DAYS
        }
        if (urgent.isEmpty()) return null
        return urgent.joinToString(" • ") { doc ->
            when {
                (doc.daysRemaining ?: 0L) < 0L -> "${doc.type.titleAr}: منتهية"
                doc.daysRemaining == 0L -> "${doc.type.titleAr}: تنتهي اليوم"
                else -> "${doc.type.titleAr}: متبقي ${doc.daysRemaining} يوم"
            }
        }
    }
}

/**
 * Pure continuous-driving tracker for highway travel rest reminders.
 * Accumulates active driving seconds (speed >= 10 km/h), resets after >= 10 minutes parked,
 * and signals once per configured rest interval (default 120 minutes).
 */
class TravelRestTracker {
    private var continuousDrivingSeconds: Long = 0L
    private var parkedSeconds: Long = 0L
    private var lastAlertBucket: Long = 0L

    fun onTick(
        speedKmh: Int,
        deltaSeconds: Long,
        enabled: Boolean,
        intervalMinutes: Int
    ): Boolean {
        if (!enabled || deltaSeconds <= 0L) return false
        val safeIntervalSec = intervalMinutes.coerceIn(30, 240) * 60L
        if (speedKmh >= 10) {
            parkedSeconds = 0L
            continuousDrivingSeconds += deltaSeconds
            val bucket = continuousDrivingSeconds / safeIntervalSec
            if (bucket >= 1L && bucket > lastAlertBucket) {
                lastAlertBucket = bucket
                return true
            }
        } else {
            parkedSeconds += deltaSeconds
            // Reset driving fatigue timer after a real 10-minute rest stop
            if (parkedSeconds >= 600L) {
                reset()
            }
        }
        return false
    }

    fun continuousDrivingMinutes(): Int = (continuousDrivingSeconds / 60L).toInt()

    fun reset() {
        continuousDrivingSeconds = 0L
        parkedSeconds = 0L
        lastAlertBucket = 0L
    }
}
