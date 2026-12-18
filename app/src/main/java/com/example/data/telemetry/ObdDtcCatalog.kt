package com.example.data.telemetry

import java.util.Locale

enum class DtcSeverity(val labelAr: String) {
    CRITICAL("حرج — افحص فوراً"),
    WARNING("تنبيه — يُنصح بالفحص قريباً"),
    INFO("معلومة / كود عام")
}

data class ObdDtcEntry(
    val code: String,
    val titleAr: String,
    val descriptionAr: String,
    val drivingAdviceAr: String,
    val severity: DtcSeverity,
    val isPending: Boolean = false
)

sealed interface ObdDtcScanUiState {
    data object Idle : ObdDtcScanUiState
    data object Scanning : ObdDtcScanUiState
    data class Success(
        val storedCodes: List<ObdDtcEntry>,
        val pendingCodes: List<ObdDtcEntry>,
        val scannedAtMillis: Long
    ) : ObdDtcScanUiState {
        val allCodes: List<ObdDtcEntry> get() = storedCodes + pendingCodes
    }
    data class Error(val messageAr: String) : ObdDtcScanUiState
}

sealed interface ObdDtcClearUiState {
    data object Idle : ObdDtcClearUiState
    data object Clearing : ObdDtcClearUiState
    data class Success(val messageAr: String) : ObdDtcClearUiState
    data class Error(val messageAr: String) : ObdDtcClearUiState
}

sealed interface ObdDtcAiExplainUiState {
    data object Idle : ObdDtcAiExplainUiState
    data object Loading : ObdDtcAiExplainUiState
    data class Success(
        val code: String,
        val summaryAr: String,
        val likelyCausesAr: String,
        val actionStepsAr: String,
        val safeToDriveAr: String,
        val modelUsed: String
    ) : ObdDtcAiExplainUiState
    data class Error(val messageAr: String) : ObdDtcAiExplainUiState
}

object ObdDtcCatalog {
    private val VALID_DTC_REGEX = Regex("^[PCBU][0-3][0-9A-F]{3}$")

    fun normalizeDtcCode(raw: String): String =
        raw.trim().uppercase(Locale.US).replace(" ", "").take(6)

    fun isValidDtcCode(raw: String): Boolean =
        VALID_DTC_REGEX.matches(normalizeDtcCode(raw))

    /**
     * Decodes a standard 2-byte SAE J1979 OBD-II DTC pair (A, B) into a 5-char code (e.g. P0300, C0035, U0100).
     * Returns null for zero padding (00 00).
     */
    fun decodeDtcBytes(byteA: Int, byteB: Int): String? {
        val a = byteA and 0xFF
        val b = byteB and 0xFF
        if (a == 0 && b == 0) return null
        val systemChar = when ((a shr 6) and 0x03) {
            0 -> 'P'
            1 -> 'C'
            2 -> 'B'
            else -> 'U'
        }
        val secondDigit = (a shr 4) and 0x03
        val thirdHex = (a and 0x0F).toString(16).uppercase(Locale.US)
        val fourthFifthHex = String.format(Locale.US, "%02X", b)
        val code = "$systemChar$secondDigit$thirdHex$fourthFifthHex"
        return code.takeIf { isValidDtcCode(it) }
    }

    /**
     * Parses raw ELM327 Mode 03 (response header 43) or Mode 07 (response header 47) ASCII output
     * into a deduplicated list of standard 5-character OBD-II DTC codes.
     */
    fun parseElm327DtcResponse(rawResponse: String, isPending: Boolean = false): List<String> {
        val clean = rawResponse.uppercase(Locale.US)
        if (clean.contains("NO DATA") || clean.contains("UNABLE TO CONNECT") || clean.contains("ERROR")) {
            return emptyList()
        }
        val expectedHeader = if (isPending) 0x47 else 0x43
        val lines = clean
            .replace("\r", "\n")
            .split('\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("SEARCHING") && it != ">" }

        // Collect payload bytes from single-frame or ISO-TP multi-frame ELM327 output
        val payloadBytes = mutableListOf<Int>()
        var insideMultiFrame = false
        for (line in lines) {
            // Strip ISO-TP sequence prefix like "0:" or "1:"
            val stripped = line.replace(Regex("^[0-9A-F]:\\s*"), "")
            val lineBytes = parseElmHexBytes(stripped)
            if (lineBytes.isEmpty()) continue

            val headerIdx = lineBytes.indexOf(expectedHeader)
            if (headerIdx != -1) {
                insideMultiFrame = true
                // In CAN (11-bit/29-bit), byte immediately after 43/47 may be DTC count if odd remaining length
                val afterHeader = lineBytes.drop(headerIdx + 1)
                val trimmedPayload = if (afterHeader.size >= 3 && afterHeader.size % 2 == 1 && afterHeader.first() <= 16) {
                    afterHeader.drop(1)
                } else {
                    afterHeader
                }
                payloadBytes.addAll(trimmedPayload)
            } else if (insideMultiFrame) {
                payloadBytes.addAll(lineBytes)
            }
        }

        if (payloadBytes.size < 2) return emptyList()
        val result = LinkedHashSet<String>()
        var i = 0
        while (i + 1 < payloadBytes.size) {
            decodeDtcBytes(payloadBytes[i], payloadBytes[i + 1])?.let { result.add(it) }
            i += 2
        }
        return result.toList()
    }

    fun lookup(rawCode: String, isPending: Boolean = false): ObdDtcEntry {
        val code = normalizeDtcCode(rawCode)
        knownCatalog[code]?.let { base ->
            return base.copy(isPending = isPending)
        }
        val systemInfo = when (code.firstOrNull()) {
            'P' -> "منظومة المحرك أو القير (Powertrain)"
            'C' -> "منظومة الشاصي والفرامل ABS (Chassis)"
            'B' -> "منظومة الهيكل والتكييف والإيرباق (Body)"
            'U' -> "شبكة الاتصال بين الكمبيوترات CAN (Network)"
            else -> "نظام السيارة الإلكتروني"
        }
        return ObdDtcEntry(
            code = code,
            titleAr = "كود عطل في $systemInfo",
            descriptionAr = "كود خاص أو تفصيلي ($code). اضغط على «شرح بالمستشار الذكي» للحصول على التشخيص الدقيق المخصص لسيارتك.",
            drivingAdviceAr = "إن لم توجد رجة أو ارتفاع حرارة أو ضعف شديد بالعزم، يمكنك القيادة بحذر حتى الفحص المتخصص.",
            severity = if (code.startsWith("P0") || code.startsWith("C0")) DtcSeverity.WARNING else DtcSeverity.INFO,
            isPending = isPending
        )
    }

    private val knownCatalog: Map<String, ObdDtcEntry> = listOf(
        ObdDtcEntry(
            "P0300", "تقطيع عشوائي في عدة سلندرات (Misfire)",
            "عدم انتظام احتراق الوقود في أكثر من سلندر بسبب البواجي أو الكويلات أو البخاخات أو تهريب هواء.",
            "تجنب الدعس القوي والسرعة العالية؛ إذا ومضت لمبة المكينة أوقف السيارة لحماية دبة التلوث.",
            DtcSeverity.CRITICAL
        ),
        ObdDtcEntry(
            "P0301", "تقطيع في السلندر رقم 1",
            "ضعف شرارة أو حقن في السلندر الأول (بوجي، كويل، أو بخاخ).",
            "افحص البواجي والكويلات قريباً وتجنب الإجهاد العالي على المحرك.",
            DtcSeverity.CRITICAL
        ),
        ObdDtcEntry(
            "P0302", "تقطيع في السلندر رقم 2",
            "ضعف شرارة أو احتراق في السلندر الثاني (بوجي أو كويل).",
            "تجنب السرعة العالية وافحص كويل وبوجي السلندر الثاني.",
            DtcSeverity.CRITICAL
        ),
        ObdDtcEntry(
            "P0303", "تقطيع في السلندر رقم 3",
            "خلل احتراق في السلندر الثالث (بوجي، كويل، أو بخاخ).",
            "افحص كويل وبوجي السلندر الثالث لتجنب تلف المحفز.",
            DtcSeverity.CRITICAL
        ),
        ObdDtcEntry(
            "P0304", "تقطيع في السلندر رقم 4",
            "خلل احتراق في السلندر الرابع (بوجي، كويل، أو بخاخ).",
            "افحص كويل وبوجي السلندر الرابع وتجنب التحميل الشديد.",
            DtcSeverity.CRITICAL
        ),
        ObdDtcEntry(
            "P0305", "تقطيع في السلندر رقم 5",
            "خلل احتراق في السلندر الخامس (شائع في محركات V6/V8).",
            "افحص البوجي والكويل الخاص بالسلندر الخامس قريباً.",
            DtcSeverity.CRITICAL
        ),
        ObdDtcEntry(
            "P0306", "تقطيع في السلندر رقم 6",
            "خلل احتراق في السلندر السادس.",
            "افحص البوجي والكويل الخاص بالسلندر السادس قريباً.",
            DtcSeverity.CRITICAL
        ),
        ObdDtcEntry(
            "P0420", "انخفاض كفاءة دبة التلوث (ضفة 1)",
            "حساس الأكسجين الخلفي يرصد انخفاض كفاءة المحفز أو وجود تنسيم بالشكمان أو تلف حساس الشكمان.",
            "يمكنك القيادة بشكل طبيعي مؤقتاً مع فحص حساسات الأكسجين وتنسيم العادم قبل استبدال الدبة.",
            DtcSeverity.WARNING
        ),
        ObdDtcEntry(
            "P0430", "انخفاض كفاءة دبة التلوث (ضفة 2)",
            "ضعف كفاءة المحفز في الضفة الثانية أو خلل في حساس الأكسجين الخلفي.",
            "القيادة آمنة مؤقتاً؛ افحص حساسات الشكمان والتهريبات أولاً.",
            DtcSeverity.WARNING
        ),
        ObdDtcEntry(
            "P0171", "خليط الوقود فقير جداً (ضفة 1 - Lean)",
            "دخول هواء زائد غير مقاس (تهريب ليّ هواء/ثلاجة) أو اتساخ حساس الهواء MAF أو ضعف طرمبة البنزين.",
            "افحص ليات الهواء ونظّف حساس MAF وتأكد من ضغط الوقود.",
            DtcSeverity.WARNING
        ),
        ObdDtcEntry(
            "P0172", "خليط الوقود غني جداً (ضفة 1 - Rich)",
            "زيادة نسبة البنزين عن الهواء بسبب تسييل بخاخ أو خلل حساس الأكسجين أو اتساخ فلتر الهواء.",
            "قد تلاحظ زيادة بصرفية البنزين؛ افحص فلتر الهواء والبخاخات وحساس الأكسجين.",
            DtcSeverity.WARNING
        ),
        ObdDtcEntry(
            "P0174", "خليط الوقود فقير جداً (ضفة 2 - Lean)",
            "تهريب هواء في السحب أو اتساخ حساس MAF يؤثر على الضفة الثانية.",
            "افحص ليات الفاكيوم وحساس تدفق الهواء قريباً.",
            DtcSeverity.WARNING
        ),
        ObdDtcEntry(
            "P0101", "خلل قراءة حساس الهواء (MAF)",
            "اتساخ أو تلف حساس تدفق الهواء أو وجود تهريب في خرطوش القربة.",
            "تنظيف حساس MAF ببخاخ إلكترونيات مخصص وفحص خرطوش الهواء غالباً يحل المشكلة.",
            DtcSeverity.WARNING
        ),
        ObdDtcEntry(
            "P0106", "خلل قراءة حساس ضغط الثلاجة (MAP)",
            "تذبذب في قراءة حساس ضغط الهواء داخل الثلاجة أو تهريب فاكيوم.",
            "افحص حساس MAP وتوصيلاته وليات الهواء.",
            DtcSeverity.WARNING
        ),
        ObdDtcEntry(
            "P0113", "إشارة مرتفعة لحساس حرارة الهواء (IAT)",
            "انفصال فيش حساس حرارة هواء السحب أو تلف الحساس.",
            "تأكد من تثبيت فيش حساس الهواء الموجود على قربة الفلتر.",
            DtcSeverity.INFO
        ),
        ObdDtcEntry(
            "P0115", "خلل دائرة حساس حرارة المحرك (ECT)",
            "خلل في حساس حرارة ماء الرديتر أو أسلاكه مما يؤثر على تشغيل المراوح.",
            "راقب مؤشر الحرارة جيداً وافحص حساس الحرارة ومستوى سائل التبريد فوراً.",
            DtcSeverity.CRITICAL
        ),
        ObdDtcEntry(
            "P0128", "حرارة المحرك أقل من الطبيعي (بلف الحرارة)",
            "غالباً بلف الحرارة (الثيرموستات) عالق على وضع الفتح ولا يسمح للمحرك بالوصول لحرارته المثالية.",
            "آمن للقيادة القصيرة لكنه يزيد صرفية البنزين؛ استبدل بلف الحرارة قريباً.",
            DtcSeverity.WARNING
        ),
        ObdDtcEntry(
            "P0130", "خلل في حساس الأكسجين الأمامي (Bank 1 Sensor 1)",
            "بطء استجابة أو عطل في حساس الشكمان الأمامي أو توصيلاته.",
            "قد تزيد صرفية الوقود؛ يُنصح بفحص الحساس وتغييره إذا ثبت تلفه.",
            DtcSeverity.WARNING
        ),
        ObdDtcEntry(
            "P0135", "عطل سخان حساس الأكسجين (B1S1)",
            "تلف دائرة التسخين داخل حساس الأكسجين أو فيوز السخان.",
            "القيادة آمنة مؤقتاً؛ افحص فيوز الحساس أو استبدل الحساس.",
            DtcSeverity.WARNING
        ),
        ObdDtcEntry(
            "P0217", "ارتفاع شديد في حرارة المحرك!",
            "تجاوزت حرارة المحرك الحد الآمن مما يهدد رأس المكينة.",
            "توقف فوراً في مكان آمن وأطفئ المحرك ولا تفتح غطاء الرديتر وهو ساخن!",
            DtcSeverity.CRITICAL
        ),
        ObdDtcEntry(
            "P0218", "ارتفاع شديد في حرارة القير!",
            "زيت ناقل الحركة وصل لحرارة مرتفعة جداً بسبب التحميل أو ضعف التبريد.",
            "خفف السرعة وتوقف ليبرد القير مع ترك المحرك يعمل على P، وافحص زيت ومبرد القير.",
            DtcSeverity.CRITICAL
        ),
        ObdDtcEntry(
            "P0234", "زيادة ضغط التيربو عن الحد (Overboost)",
            "ضغط شاحن التيربو أعلى من المسموح (شائع في سيارات التيربو بسبب صمام الويستقيت أو حساس البوست).",
            "تجنب الدعس القوي حتى لا يدخل المحرك وضع الحماية وافحص بلف التيربو.",
            DtcSeverity.CRITICAL
        ),
        ObdDtcEntry(
            "P0299", "ضعف ضغط التيربو (Underboost)",
            "تنفيس في ليات التيربو أو الإنتركولر أو ضعف صمام التحويل (Diverter Valve).",
            "ستشعر بضعف في العزم؛ افحص ليات التيربو والقفزان قبل الشك في التيربو نفسه.",
            DtcSeverity.WARNING
        ),
        ObdDtcEntry(
            "P0335", "عطل حساس الكرنك (Crankshaft Position)",
            "انقطاع إشارة حساس عمود الكرنك مما قد يسبب انطفاء المحرك أو صعوبة التشغيل.",
            "عطل حساس جداً — قد تنطفئ السيارة فجأة؛ يُنصح بالإصلاح العاجل.",
            DtcSeverity.CRITICAL
        ),
        ObdDtcEntry(
            "P0340", "عطل حساس الكام شفت (Camshaft Position)",
            "خلل في قراءة حساس عمود الكامات أو توقيت الجنزير.",
            "افحص الحساس ومستوى زيت المحرك سريعاً لتجنب تأخر التشغيل أو ضعف العزم.",
            DtcSeverity.CRITICAL
        ),
        ObdDtcEntry(
            "P0401", "ضعف تدفق صمام EGR",
            "تراكم كربون داخل صمام تدوير غازات العادم EGR أو انسداد مجراه.",
            "آمن للقيادة القصيرة؛ تنظيف صمام EGR غالباً يحل الكود.",
            DtcSeverity.WARNING
        ),
        ObdDtcEntry(
            "P0442", "تسريب صغير في نظام أبخرة الوقود (EVAP)",
            "غالباً غطاء تانكي البنزين غير محكم الإغلاق أو تشقق بسيط في ليّ البخار.",
            "تأكد من إحكام إغلاق غطاء البنزين أولاً ثم امسح الكود وجرب.",
            DtcSeverity.INFO
        ),
        ObdDtcEntry(
            "P0455", "تسريب كبير في نظام أبخرة الوقود (EVAP)",
            "غطاء البنزين مفتوح/تالف أو تلف صمام التبخير (Purge Valve) أو علبة الفحم.",
            "افحص غطاء البنزين وصمام التبخير؛ لا يؤثر مباشرة على سلامة القيادة.",
            DtcSeverity.WARNING
        ),
        ObdDtcEntry(
            "P0456", "تسريب دقيق جداً في نظام أبخرة الوقود",
            "تسريب هواء خفيف في دائرة التبخير أو جلدة غطاء البنزين.",
            "افحص جلدة غطاء التانكي وصمام التبخير عند أقرب صيانة.",
            DtcSeverity.INFO
        ),
        ObdDtcEntry(
            "P0500", "عطل حساس سرعة المركبة (VSS)",
            "خلل في قراءة سرعة السيارة من حساس القير أو ABS.",
            "قد تتأثر تبديلات القير ومثبت السرعة؛ افحص الحساس قريباً.",
            DtcSeverity.WARNING
        ),
        ObdDtcEntry(
            "P0505", "خلل في نظام ثبات دوران المحرك (Idle)",
            "اتساخ بوابة الدعسة (الثروتل) أو تهريب هواء يسبب تذبذب الـ RPM عند الوقوف.",
            "تنظيف بوابة الثروتل وإعادة برمجتها يحل المشكلة في أغلب السيارات.",
            DtcSeverity.WARNING
        ),
        ObdDtcEntry(
            "P0562", "انخفاض جهد البطارية / الدينمو",
            "فولت البطارية أقل من الطبيعي بسبب ضعف البطارية أو تآكل الأصابع أو ضعف الدينمو.",
            "افحص أصابع البطارية وشحن الدينمو (الطبيعي 13.8–14.4V والمحرك يعمل).",
            DtcSeverity.CRITICAL
        ),
        ObdDtcEntry(
            "P0606", "خلل داخلي في معالج كمبيوتر المحرك (ECM)",
            "تذبذب كهربائي قوي أو ضعف تأريض (أرضي) أو خلل برمجي بالكمبيوتر.",
            "افحص البطارية والأرضي أولاً ثم راجع فني برمجة وكهرباء.",
            DtcSeverity.CRITICAL
        ),
        ObdDtcEntry(
            "P0700", "طلب إضاءة لمبة المكينة من كمبيوتر القير (TCU)",
            "يوجد كود عطل مسجل داخل كمبيوتر ناقل الحركة (القير) يجب قراءته بالتفصيل.",
            "تجنب القيادة العنيفة وافحص كمبيوتر القير ومستوى وحرارة زيت القير.",
            DtcSeverity.CRITICAL
        ),
        ObdDtcEntry(
            "P0715", "خلل حساس سرعة عمود القير (Input Speed)",
            "قد تلاحظ تأخر أو نتعة في تبديلات القير أو دخوله وضع الطوارئ.",
            "قد بحذر إلى مركز صيانة لفحص حساس القير وتوصيلاته.",
            DtcSeverity.CRITICAL
        ),
        ObdDtcEntry(
            "P0730", "عدم توافق نسبة التروس (انزلاق القير)",
            "نقص أو تلف زيت القير أو ضعف ضغط الفالف بودي والكلتشات.",
            "افحص مستوى وجودة زيت القير فوراً وتجنب التسارع القوي.",
            DtcSeverity.CRITICAL
        ),
        ObdDtcEntry(
            "P0741", "خلل قفل محول العزم (Torque Converter)",
            "تأخر تعشيق قفل الطنجرة مما قد يرفع حرارة القير على الطرق السريعة.",
            "افحص زيت القير وحساس السولينويد قريباً.",
            DtcSeverity.WARNING
        ),
        ObdDtcEntry(
            "P2119", "خلل في بوابة الدعسة الإلكترونية (Throttle)",
            "اتساخ شديد أو تعليق في بوابة الدعسة الإلكترونية.",
            "قد يضعف استجابة الدعسة؛ نظّف الثروتل وافحص الفيش.",
            DtcSeverity.CRITICAL
        ),
        ObdDtcEntry(
            "P2138", "تعارض إشارة حساس دواسة البنزين",
            "عدم تطابق قراءتي حساس دعسة البنزين مما يدخل السيارة وضع الحماية.",
            "أطفئ المحرك وأعد التشغيل بحذر، وافحص فيش دعسة البنزين.",
            DtcSeverity.CRITICAL
        ),
        ObdDtcEntry(
            "C0035", "خلل حساس سرعة الإطار الأمامي الأيسر (ABS)",
            "اتساخ أو تلف حساس ABS أو سلكه؛ قد تضيء لمبة ABS ومانع الانزلاق.",
            "الفرامل الأساسية تعمل لكن بدون مانع انغلاق ABS؛ قُد بحذر خاصة على الطرق المبللة.",
            DtcSeverity.WARNING
        ),
        ObdDtcEntry(
            "C0040", "خلل حساس سرعة الإطار الأمامي الأيمن (ABS)",
            "خلل في قراءة حساس ABS الأمامي الأيمن.",
            "قُد بحذر وافحص حساس وسلك ABS قريباً.",
            DtcSeverity.WARNING
        ),
        ObdDtcEntry(
            "U0100", "فقدان الاتصال مع كمبيوتر المحرك (CAN Bus)",
            "انقطاع مؤقت في شبكة CAN بسبب ضعف البطارية أو فيوز أو فيش مرتخي.",
            "افحص جهد البطارية والأصابع والفيوزات، وراجع فني كهرباء إذا تكرر.",
            DtcSeverity.CRITICAL
        ),
        ObdDtcEntry(
            "U0101", "فقدان الاتصال مع كمبيوتر القير (TCU)",
            "انقطاع تواصل بين كمبيوتر المحرك وكمبيوتر القير عبر شبكة CAN.",
            "تأكد من قوة البطارية وفيش كمبيوتر القير قبل القيادة لمسافات طويلة.",
            DtcSeverity.CRITICAL
        ),
        ObdDtcEntry(
            "U0121", "فقدان الاتصال مع وحدة ABS",
            "انقطاع إشارة وحدة مانع الانغلاق على شبكة CAN.",
            "افحص فيوزات ABS والبطارية وقُد بحذر.",
            DtcSeverity.WARNING
        )
    ).associateBy { it.code }
}
