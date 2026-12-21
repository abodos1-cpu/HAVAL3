package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Help
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.CockpitDestination
import com.example.ui.theme.CockpitCard
import com.example.ui.theme.CockpitCardElevated
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.CockpitSurface
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.LocalCockpitTextColors
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusCaution
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

enum class InteractiveTourStepId {
    COCKPIT_HOME,
    ROAD_HAZARD_RADAR,
    OFFROAD_4X4,
    APPS,
    NAVIGATION,
    MEDIA_QURAN,
    MAINTENANCE,
    VEHICLE_OBD,
    PHONE,
    SETTINGS
}

data class InteractiveTourGestureTip(
    val labelAr: String,
    val icon: ImageVector
)

data class InteractiveTourStep(
    val id: InteractiveTourStepId,
    val shortLabelAr: String,
    val titleAr: String,
    val summaryAr: String,
    val bulletsAr: List<String>,
    val destination: CockpitDestination,
    val opensOffRoadContext: Boolean = false,
    val icon: ImageVector,
    val spotlightHintAr: String,
    val gestureTips: List<InteractiveTourGestureTip> = emptyList()
)

object InteractiveTourCatalog {
    /** Do not auto-open the first-run guide if the vehicle is moving at or above 15 km/h. */
    const val AUTO_LAUNCH_MAX_SAFE_SPEED_KMH: Int = 15

    /** Automatically close an active tour overlay if the vehicle accelerates to >= 25 km/h. */
    const val AUTO_CLOSE_DRIVING_SPEED_KMH: Int = 25

    val steps: List<InteractiveTourStep> = listOf(
        InteractiveTourStep(
            id = InteractiveTourStepId.COCKPIT_HOME,
            shortLabelAr = "الرئيسية",
            titleAr = "الشاشة الرئيسية التفاعلية للقيادة",
            summaryAr = "مركز التحكم اليومي: عداد السرعة الحي، الطقس، مواقيت الصلاة والقبلة، ومجسم سيارتك.",
            bulletsAr = listOf(
                "كل العناصر قابلة للنقل والتكبير بحرية كاملة لتناسب شاشة سيارتك.",
                "الأزرار السريعة (المكتبة الذكية، وضع البر 4x4، وحفظ نقاط التحذير) قابلة للسحب بإصبع واحد في أي وقت.",
                "اضغط مطوّلاً على أي عنصر للدخول لوضع التعديل وإظهار/إخفاء أو إعادة ضبط الترتيب."
            ),
            destination = CockpitDestination.COCKPIT,
            icon = Icons.Rounded.Home,
            spotlightHintAr = "أنت الآن في الشاشة الرئيسية — جرّب السحب والتكبير بعد إنهاء الشرح",
            gestureTips = listOf(
                InteractiveTourGestureTip("سحب حر بإصبع", Icons.Rounded.OpenWith),
                InteractiveTourGestureTip("تكبير/تصغير بإصبعين", Icons.Rounded.OpenInFull),
                InteractiveTourGestureTip("ضغط مطوّل للتعديل", Icons.Rounded.TouchApp)
            )
        ),
        InteractiveTourStep(
            id = InteractiveTourStepId.ROAD_HAZARD_RADAR,
            shortLabelAr = "نقاط التحذير",
            titleAr = "رادار نقاط التحذير الشخصية على الطريق",
            summaryAr = "احفظ المطبات القوية والحفر والرادارات بضغطة واحدة ليحذرك التطبيق صوتياً قبل الوصول إليها.",
            bulletsAr = listOf(
                "اضغط زر «حفظ تنبيه» في الشاشة الرئيسية عند مرورك بمطب أو حفرة، وسيحفظ الإحداثي والاتجاه تلقائياً.",
                "في كل مرة تمر بنفس الطريق لاحقاً، ينبهك التطبيق بالصوت والبانر قبل النقطة بـ 150 إلى 500 متر حسب سرعتك.",
                "اضغط على رقم النقاط بجانب الزر لإدارة القائمة أو مشاركتها أو حذف أي نقطة، ويمكنك سحب الزر وتكبيره لأي مكان."
            ),
            destination = CockpitDestination.COCKPIT,
            icon = Icons.Rounded.WarningAmber,
            spotlightHintAr = "زر «حفظ تنبيه» الحر يظهر على الشاشة الرئيسية ويمكنك نقله وتكبيره بحرية",
            gestureTips = listOf(
                InteractiveTourGestureTip("ضغطة واحدة = حفظ فوري", Icons.Rounded.TouchApp),
                InteractiveTourGestureTip("سحب حر لأي زاوية", Icons.Rounded.OpenWith)
            )
        ),
        InteractiveTourStep(
            id = InteractiveTourStepId.OFFROAD_4X4,
            shortLabelAr = "وضع البر 4x4",
            titleAr = "وضع البر والكشتات الاحترافي 4x4",
            summaryAr = "لوحة برّية كاملة تعمل 100% بدون إنترنت: ميزان ميلان، مسار العودة، وحاسبة وقود العودة.",
            bulletsAr = listOf(
                "مسار العودة ونقاط البر: سجّل أثرك بالـ GPS واحفظ مدخل الأسفلت والمخيم مع توجيه سهم البوصلة ومشاركة SOS بـ QR.",
                "حاسبة وقود العودة (نقطة اللاعودة): أدخل مدى الطبلون بالكم أو اللتر أو النسبة (أو OBD مباشر) مع خصم GPS تلقائي وتنبيه قبل التعمّق الزائد.",
                "ميزان الميلان وتنبيه التنسيم: يراقب زوايا الطعوس وينبهك صوتياً عند الميلان الخطر أو عند نسيان نفخ الكفرات على الأسفلت."
            ),
            destination = CockpitDestination.COCKPIT,
            opensOffRoadContext = true,
            icon = Icons.Rounded.Terrain,
            spotlightHintAr = "يُفتح بضغطة واحدة من زر «وضع البر 4x4» في الشاشة الرئيسية"
        ),
        InteractiveTourStep(
            id = InteractiveTourStepId.APPS,
            shortLabelAr = "التطبيقات",
            titleAr = "مشغّل تطبيقات شاشة السيارة",
            summaryAr = "وصول سريع ومنظم لجميع التطبيقات المثبّتة على شاشة سيارتك بأزرار كبيرة واضحة.",
            bulletsAr = listOf(
                "اعرض وافتح تطبيقاتك المفضلة مثل يوتيوب، سبوتيفاي، أو تطبيقات السيارة بضغطة واحدة.",
                "يمكنك تحديث قائمة التطبيقات في أي وقت بعد تثبيت تطبيقات جديدة على الشاشة.",
                "مصمم بأيقونات كبيرة لتسهيل الاختيار السريع والآمن داخل السيارة."
            ),
            destination = CockpitDestination.APPS,
            icon = Icons.Rounded.Apps,
            spotlightHintAr = "التبويب المعروض خلف البطاقة: قائمة التطبيقات المثبّتة"
        ),
        InteractiveTourStep(
            id = InteractiveTourStepId.NAVIGATION,
            shortLabelAr = "الخرائط",
            titleAr = "تبويب الخرائط والملاحة السريعة",
            summaryAr = "شغّل تطبيق الملاحة المفضل لديك (خرائط جوجل، ويز، وغيرها) بضغطة واحدة مع العودة السريعة.",
            bulletsAr = listOf(
                "اختر تطبيق الخرائط الافتراضي المفضل لك ليفتح فوراً عند الضغط على تبويب الخرائط.",
                "يدعم البحث الصوتي والوجهات السريعة والعودة السلسة إلى شاشة القيادة.",
                "يعمل بالتوازي مع رادار نقاط التحذير وتنبيه السرعة في الخلفية."
            ),
            destination = CockpitDestination.NAVIGATION,
            icon = Icons.Rounded.Map,
            spotlightHintAr = "التبويب المعروض خلف البطاقة: بوابة الخرائط والملاحة"
        ),
        InteractiveTourStep(
            id = InteractiveTourStepId.MEDIA_QURAN,
            shortLabelAr = "القرآن",
            titleAr = "القرآن الكريم والصوتيات والأذكار",
            summaryAr = "استمع للقرآن الكريم أثناء القيادة مع دعم الأذكار الصوتية التلقائية عند الركوب والخروج من المنزل.",
            bulletsAr = listOf(
                "اختر القارئ والسورة وتحكم بالتشغيل بسهولة بأزرار مخصصة لشاشة السيارة.",
                "المكتبة الذكية تضم أذكار الصباح والمساء ودعاء السفر والخروج من المنزل وتعمل تلقائياً بدون تعارض.",
                "لا تقاطع التنبيهات المرورية الأذكار الصوتية أثناء قراءتها احترامًا لها."
            ),
            destination = CockpitDestination.MEDIA,
            icon = Icons.AutoMirrored.Rounded.MenuBook,
            spotlightHintAr = "التبويب المعروض خلف البطاقة: مشغّل القرآن الكريم"
        ),
        InteractiveTourStep(
            id = InteractiveTourStepId.MAINTENANCE,
            shortLabelAr = "الصيانة",
            titleAr = "لوحة الصيانة الدورية ووثائق السيارة",
            summaryAr = "تابع مواعيد تغيير الزيوت والفلاتر والكفرات بالكيلومترات مع سجل صيانة محفوظ.",
            bulletsAr = listOf(
                "أدخل قراءة عداد سيارتك (أو اترك التطبيق يزيدها تلقائياً مع مشي الـ GPS) لمتابعة العمر المتبقي لكل قطعة.",
                "عند تغيير الزيت أو أي قطعة اضغط «تصفير» لتسجيلها تلقائياً في سجل الصيانة التاريخي.",
                "يمكنك إضافة تذكيرات مخصصة ومتابعة تواريخ انتهاء الاستمارة والتأمين والفحص الدوري."
            ),
            destination = CockpitDestination.MAINTENANCE,
            icon = Icons.Rounded.Build,
            spotlightHintAr = "التبويب المعروض خلف البطاقة: بطاقات الصيانة والسجل"
        ),
        InteractiveTourStep(
            id = InteractiveTourStepId.VEHICLE_OBD,
            shortLabelAr = "السيارة وOBD",
            titleAr = "حالة السيارة 360° وفحص OBD-II",
            summaryAr = "استعرض مجسّم سيارتك التفاعلي وراقب حرارة المحرك والقير وضغط الإطارات وأكواد الأعطال.",
            bulletsAr = listOf(
                "لف مجسّم السيارة بلمسة إصبع وتابع قراءات الحرارة والضغط والبطارية في مكان واحد.",
                "عند ربط قطعة OBD-II (بلوتوث أو واي فاي) تُقرأ بيانات المكينة والقير والبنزين والأعطال مباشرة.",
                "يدعم فحص أكواد الأعطال (DTC) وشرحها بالعربية مع إمكانية مسح الأكواد بعد الإصلاح."
            ),
            destination = CockpitDestination.VEHICLE,
            icon = Icons.Rounded.DirectionsCar,
            spotlightHintAr = "التبويب المعروض خلف البطاقة: حالة السيارة وفحص الحساسات"
        ),
        InteractiveTourStep(
            id = InteractiveTourStepId.PHONE,
            shortLabelAr = "الاتصال",
            titleAr = "لوحة الاتصال السريع أثناء القيادة",
            summaryAr = "اتصل بأهم أرقامك وجهات الاتصال بأزرار كبيرة ومريحة بدون تشتيت.",
            bulletsAr = listOf(
                "لوحة أرقام واضحة وسريعة الاستجابة مخصصة لشاشات اللمس في السيارة.",
                "وصول مباشر للمكالمات السريعة وجهات الاتصال المفضلة بضغطة واحدة.",
                "يمكنك إظهار أو إخفاء التبويب من محرر التخطيط متى ما أردت."
            ),
            destination = CockpitDestination.PHONE,
            icon = Icons.Rounded.Call,
            spotlightHintAr = "التبويب المعروض خلف البطاقة: لوحة الاتصال السريع"
        ),
        InteractiveTourStep(
            id = InteractiveTourStepId.SETTINGS,
            shortLabelAr = "الإعدادات",
            titleAr = "الإعدادات والتخصيص الكامل وأيقونة الاستعلام (?)",
            summaryAr = "خصّص شكل الثيمات 4K والألوان والخطوط والشفافية، وتابع النسخ الاحتياطي والتحديثات.",
            bulletsAr = listOf(
                "استخدم شريط البحث أعلى الإعدادات للوصول لأي ميزة في ثانية واحدة.",
                "من قسم «النظام والتحديثات ← الدليل التفاعلي» يمكنك تفعيل أيقونة الاستعلام (?) لتظهر في كل التبويبات.",
                "عند تفعيل أيقونة (?) اضغط عليها داخل أي تبويب لشرحه فوراً، أو أعد تشغيل هذه الجولة في أي وقت."
            ),
            destination = CockpitDestination.CUSTOMIZE,
            icon = Icons.Rounded.Settings,
            spotlightHintAr = "التبويب المعروض خلف البطاقة: مركز الإعدادات والتخصيص"
        )
    )

    fun shouldAutoLaunchFirstRunTour(
        tourCompleted: Boolean,
        speedKmh: Int,
        isPostFirstFrame: Boolean
    ): Boolean = !tourCompleted && isPostFirstFrame && speedKmh < AUTO_LAUNCH_MAX_SAFE_SPEED_KMH

    fun isDrivingWarningActive(speedKmh: Int): Boolean = speedKmh >= AUTO_LAUNCH_MAX_SAFE_SPEED_KMH

    fun shouldAutoCloseForDriving(speedKmh: Int): Boolean = speedKmh >= AUTO_CLOSE_DRIVING_SPEED_KMH

    fun resolveStepIndexForContext(
        destination: CockpitDestination,
        isOffRoadOpen: Boolean
    ): Int {
        if (isOffRoadOpen) {
            return steps.indexOfFirst { it.id == InteractiveTourStepId.OFFROAD_4X4 }.coerceAtLeast(0)
        }
        return steps.indexOfFirst { it.destination == destination && !it.opensOffRoadContext }
            .takeIf { it >= 0 } ?: 0
    }
}

/**
 * Floating Inquiry Icon (?) displayed across all tabs when enabled in Settings.
 */
@Composable
fun InteractiveHelpInquiryFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    val pulseTransition = rememberInfiniteTransition(label = "help_inquiry_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "help_inquiry_scale"
    )

    Surface(
        modifier = modifier
            .scale(pulseScale)
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("floating_help_inquiry_button"),
        shape = CircleShape,
        color = CockpitSurface.copy(alpha = 0.92f),
        border = BorderStroke(1.6.dp, accent.primary),
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Help,
                contentDescription = "استعلام وشرح التبويب الحالي",
                tint = accent.primary,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = "شرح",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = TextPrimary
            )
        }
    }
}

/**
 * Live Interactive Guided Tour & Contextual Inquiry Overlay.
 * Includes:
 * - Quick Index bar across all 10 tabs/modes (Suggestion #2)
 * - Driving Safety Guard warning & auto-pause on motion (Suggestion #3)
 * - Live switching of the real screen behind the card
 */
@Composable
fun InteractiveAppTourOverlay(
    visible: Boolean,
    stepIndex: Int,
    isFirstRunMode: Boolean,
    speedKmh: Int,
    helpInquiryBadgeEnabled: Boolean,
    onSelectStepIndex: (Int) -> Unit,
    onToggleHelpInquiryBadge: (Boolean) -> Unit,
    onFinishOrDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val steps = InteractiveTourCatalog.steps
    val safeIndex = stepIndex.coerceIn(0, steps.lastIndex)
    val step = steps[safeIndex]
    val accent = LocalCockpitAccent.current
    val isDrivingWarn = InteractiveTourCatalog.isDrivingWarningActive(speedKmh)

    if (visible) {
        BackHandler(onBack = onFinishOrDismiss)
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.96f, animationSpec = spring(stiffness = 380f)),
        exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.96f),
        modifier = modifier
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                ObsidianBlack.copy(alpha = 0.56f),
                                ObsidianBlack.copy(alpha = 0.72f),
                                ObsidianBlack.copy(alpha = 0.80f)
                            )
                        )
                    )
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("interactive_tour_overlay"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .testTag("interactive_tour_card"),
                    shape = RoundedCornerShape(24.dp),
                    color = CockpitSurface.copy(alpha = 0.96f),
                    border = BorderStroke(1.6.dp, accent.primary.copy(alpha = 0.85f)),
                    shadowElevation = 18.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Top Header: Mode badge + Step counter + Skip/Close
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = accent.primary.copy(alpha = 0.18f),
                                shape = CircleShape,
                                border = BorderStroke(1.2.dp, accent.primary)
                            ) {
                                Box(
                                    modifier = Modifier.size(44.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = step.icon,
                                        contentDescription = step.titleAr,
                                        tint = accent.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        color = accent.primary,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "${safeIndex + 1} / ${steps.size}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                                            color = ObsidianBlack,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = if (isFirstRunMode) "جولة تفاعلية لأول مرة" else "دليل الاستعلام التفاعلي",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = accent.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = step.titleAr,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = TextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onFinishOrDismiss)
                                    .testTag("interactive_tour_skip_button"),
                                color = CockpitCardElevated,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CockpitOutline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "إغلاق الشرح",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "تخطي",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = TextSecondary
                                    )
                                }
                            }
                        }

                        // Driving Safety Guard Warning Banner (Suggestion #3)
                        if (isDrivingWarn) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("interactive_tour_driving_safety_banner"),
                                color = StatusCritical.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.2.dp, StatusCritical)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Warning,
                                        contentDescription = "تنبيه أمان القيادة",
                                        tint = StatusCritical,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "السيارة تتحرك الآن ($speedKmh كم/س) — حفاظاً على سلامتك يُفضّل متابعة الشرح أثناء التوقف.",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = TextPrimary
                                    )
                                }
                            }
                        }

                        // Quick Index Bar across all 10 tabs/modes (Suggestion #2)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .testTag("interactive_tour_quick_index_bar"),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            steps.forEachIndexed { idx, item ->
                                val selected = idx == safeIndex
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSelectStepIndex(idx) }
                                        .testTag("tour_index_chip_${item.id.name}"),
                                    color = if (selected) accent.primary else CockpitCardElevated,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) accent.primary else CockpitOutline
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = item.shortLabelAr,
                                            tint = if (selected) ObsidianBlack else accent.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = item.shortLabelAr,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                                            ),
                                            color = if (selected) ObsidianBlack else TextPrimary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        // Live Spotlight Context Hint
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = accent.primary.copy(alpha = 0.11f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.40f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(StatusOptimal)
                                )
                                Text(
                                    text = step.spotlightHintAr,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = accent.primary
                                )
                            }
                        }

                        // Clear 1-line summary
                        Text(
                            text = step.summaryAr,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = TextPrimary
                        )

                        // Simplified Bullet Points Card
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = CockpitCard,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, CockpitOutline.copy(alpha = 0.7f))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                step.bulletsAr.forEach { bullet ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = accent.primary,
                                            modifier = Modifier
                                                .padding(top = 2.dp)
                                                .size(16.dp)
                                        )
                                        Text(
                                            text = bullet,
                                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                                            color = TextPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        // Visual Touch Gestures Strip (for Home / Road Hazard steps)
                        if (step.gestureTips.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                step.gestureTips.forEach { tip ->
                                    Surface(
                                        color = StatusCaution.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, StatusCaution.copy(alpha = 0.55f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = tip.icon,
                                                contentDescription = tip.labelAr,
                                                tint = StatusCaution,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = tip.labelAr,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                color = TextPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Quick Inquiry Icon (?) Toggle on last step (or Settings step)
                        if (safeIndex == steps.lastIndex) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onToggleHelpInquiryBadge(!helpInquiryBadgeEnabled) }
                                    .testTag("tour_toggle_inquiry_badge_row"),
                                color = CockpitCardElevated,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (helpInquiryBadgeEnabled) StatusOptimal else CockpitOutline
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                                            contentDescription = "أيقونة الاستعلام",
                                            tint = if (helpInquiryBadgeEnabled) StatusOptimal else accent.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = "إبقاء أيقونة الاستعلام (?) ظاهرة لشرح أي تبويب لاحقاً",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = TextPrimary
                                        )
                                    }
                                    Switch(
                                        checked = helpInquiryBadgeEnabled,
                                        onCheckedChange = onToggleHelpInquiryBadge,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = ObsidianBlack,
                                            checkedTrackColor = StatusOptimal
                                        )
                                    )
                                }
                            }
                        }

                        // Progress Bar
                        LinearProgressIndicator(
                            progress = { (safeIndex + 1).toFloat() / steps.size.toFloat() },
                            color = accent.primary,
                            trackColor = CockpitCardElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )

                        // Navigation Footer: Previous & Next/Finish
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(enabled = safeIndex > 0) {
                                        if (safeIndex > 0) onSelectStepIndex(safeIndex - 1)
                                    }
                                    .testTag("interactive_tour_prev_button"),
                                color = if (safeIndex > 0) CockpitCardElevated else CockpitCard.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (safeIndex > 0) accent.primary.copy(alpha = 0.55f) else CockpitOutline.copy(alpha = 0.35f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = "الخطوة السابقة",
                                        tint = if (safeIndex > 0) TextPrimary else TextSecondary.copy(alpha = 0.5f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "السابق",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (safeIndex > 0) TextPrimary else TextSecondary.copy(alpha = 0.5f)
                                    )
                                }
                            }

                            val isLast = safeIndex == steps.lastIndex
                            Surface(
                                modifier = Modifier
                                    .weight(1.4f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        if (isLast) onFinishOrDismiss()
                                        else onSelectStepIndex(safeIndex + 1)
                                    }
                                    .testTag("interactive_tour_next_button"),
                                color = accent.primary,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = if (isLast) "إنهاء الجولة وابدأ الاستخدام ✓" else "التالي (${steps[safeIndex + 1].shortLabelAr})",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                        color = ObsidianBlack,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!isLast) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                            contentDescription = "الخطوة التالية",
                                            tint = ObsidianBlack,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Dedicated Settings card for enabling the contextual Inquiry Icon (?)
 * and restarting or jumping into any tab of the Interactive App Guide.
 */
@Composable
fun InteractiveGuideSettingsCard(
    helpInquiryBadgeEnabled: Boolean,
    cardGlassColor: Color,
    onToggleHelpInquiryBadge: (Boolean) -> Unit,
    onStartFullInteractiveTour: () -> Unit,
    onOpenGuideAtStep: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current

    Surface(
        color = cardGlassColor,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.2.dp, accent.primary.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("interactive_guide_settings_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = accent.primary.copy(alpha = 0.16f),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.7f))
                ) {
                    Box(
                        modifier = Modifier.size(42.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Help,
                            contentDescription = "الدليل التفاعلي والاستعلام",
                            tint = accent.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "الدليل التفاعلي وأيقونة الاستعلام (?)",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = textColors.heading
                    )
                    Text(
                        text = "فعّل أيقونة الاستعلام (?) لتظهر في كل التبويبات وتشرح لك التبويب المفتوح وطريقة استخدامه بضغطة واحدة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = textColors.secondary
                    )
                }
            }

            // Toggle for Persistent Inquiry Icon (?) across all tabs
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onToggleHelpInquiryBadge(!helpInquiryBadgeEnabled) }
                    .testTag("settings_toggle_help_inquiry_badge"),
                color = CockpitCardElevated.copy(alpha = 0.85f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    width = 1.2.dp,
                    color = if (helpInquiryBadgeEnabled) StatusOptimal else CockpitOutline
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "تفعيل أيقونة الاستعلام (?) في جميع التبويبات",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = textColors.primary
                        )
                        Text(
                            text = if (helpInquiryBadgeEnabled) {
                                "مفعّلة — تظهر أيقونة «شرح ?» في زاوية الشاشة وتشرح لك التبويب الحالي"
                            } else {
                                "متوقفة — الشاشة نظيفة بدون أيقونة استعلام"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (helpInquiryBadgeEnabled) StatusOptimal else textColors.secondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = helpInquiryBadgeEnabled,
                        onCheckedChange = onToggleHelpInquiryBadge,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianBlack,
                            checkedTrackColor = StatusOptimal
                        )
                    )
                }
            }

            // Primary Action: Start Full Live Interactive Tour
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onStartFullInteractiveTour)
                    .testTag("settings_start_full_tour_button"),
                color = accent.primary,
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayCircleOutline,
                        contentDescription = "بدء الجولة التفاعلية الكاملة",
                        tint = ObsidianBlack,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "بدء الجولة التفاعلية الكاملة لجميع التبويبات",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = ObsidianBlack
                    )
                }
            }

            // Quick Index inside Settings: Jump to explain any specific tab directly
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "فهرس الشرح السريع (اضغط لأي تبويب لشرحه فوراً):",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = textColors.secondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InteractiveTourCatalog.steps.forEachIndexed { idx, step ->
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onOpenGuideAtStep(idx) }
                                .testTag("settings_guide_jump_${step.id.name}"),
                            color = CockpitCardElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = step.icon,
                                    contentDescription = step.shortLabelAr,
                                    tint = accent.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = step.shortLabelAr,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = textColors.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
