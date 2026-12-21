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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwipeRight
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.audio.defaultQuranStations
import com.example.data.preferences.CockpitFontFamilyPreset
import com.example.data.preferences.SpeedometerStyle
import com.example.data.preferences.VEHICLE_CATALOG_MODELS
import com.example.ui.CockpitDestination
import com.example.ui.theme.CockpitAccentTheme
import com.example.ui.theme.CockpitBackgroundScene
import com.example.ui.theme.CockpitCard
import com.example.ui.theme.CockpitCardElevated
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.CockpitSurface
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ReadyThemePresets
import com.example.ui.theme.StatusCaution
import com.example.ui.theme.StatusOptimal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Live bounds registry so Tap-to-Explain spotlight rings lock onto the exact real position
 * of every icon/widget on screen — even after the user drags or resizes widgets freely.
 */
@Stable
class InteractiveTourTargetRegistry {
    private val boundsMap = mutableStateMapOf<String, Rect>()

    fun updateBounds(id: String, rect: Rect) {
        if (rect.width <= 1f || rect.height <= 1f) return
        val existing = boundsMap[id]
        if (
            existing == null ||
            abs(existing.left - rect.left) > 2f ||
            abs(existing.top - rect.top) > 2f ||
            abs(existing.right - rect.right) > 2f ||
            abs(existing.bottom - rect.bottom) > 2f
        ) {
            boundsMap[id] = rect
        }
    }

    fun removeBounds(id: String) {
        boundsMap.remove(id)
    }

    fun boundsFor(id: String): Rect? = boundsMap[id]

    fun snapshot(): Map<String, Rect> = boundsMap.toMap()
}

val LocalTourTargetRegistry = staticCompositionLocalOf<InteractiveTourTargetRegistry?> { null }

/**
 * Registers this Composable's live root bounds under [targetId] for Tap-to-Explain hotspots.
 */
fun Modifier.tourTarget(targetId: String): Modifier = composed {
    val registry = LocalTourTargetRegistry.current
    if (registry == null) {
        this
    } else {
        DisposableEffect(registry, targetId) {
            onDispose { registry.removeBounds(targetId) }
        }
        this.onGloballyPositioned { coords ->
            if (coords.isAttached) {
                registry.updateBounds(targetId, coords.boundsInRoot())
            }
        }
    }
}

/**
 * Dynamic live counts pulled directly from the app's real catalogs so explanations
 * always show accurate numbers.
 */
object CockpitFeatureCounts {
    val speedometerStylesCount: Int get() = SpeedometerStyle.entries.size
    val readyThemesCount: Int get() = ReadyThemePresets.presets.size
    val backgroundScenesCount: Int get() = CockpitBackgroundScene.entries.size
    val accentThemesCount: Int get() = CockpitAccentTheme.entries.size
    val fontPresetsCount: Int get() = CockpitFontFamilyPreset.entries.size
    val vehicleModelsCount: Int get() = VEHICLE_CATALOG_MODELS.size
    val quranStationsCount: Int get() = defaultQuranStations.size
}

/**
 * Describes a tappable interactive icon/feature on a specific screen.
 */
data class InteractiveHotspotSpec(
    val targetId: String,
    val shortLabelAr: String,
    val titleAr: String,
    val summaryAr: String,
    val optionsAndFeaturesAr: List<String>,
    val gestureTips: List<InteractiveTourGestureTip> = emptyList(),
    val icon: ImageVector,
    val targetDestination: CockpitDestination? = null,
    val opensOffRoadContext: Boolean = false
)

object InteractiveHotspotCatalog {

    fun hotspotsForContext(
        destination: CockpitDestination,
        isOffRoadOpen: Boolean
    ): List<InteractiveHotspotSpec> {
        if (isOffRoadOpen) return offRoadHotspots()
        val screenSpecific = when (destination) {
            CockpitDestination.COCKPIT -> homeCockpitHotspots()
            CockpitDestination.APPS -> appsScreenHotspots()
            CockpitDestination.NAVIGATION -> navigationScreenHotspots()
            CockpitDestination.MEDIA -> mediaScreenHotspots()
            CockpitDestination.MAINTENANCE -> maintenanceScreenHotspots()
            CockpitDestination.VEHICLE -> vehicleScreenHotspots()
            CockpitDestination.PHONE -> phoneScreenHotspots()
            CockpitDestination.CUSTOMIZE -> settingsScreenHotspots()
        }
        return screenSpecific + dockSharedHotspots()
    }

    fun homeCockpitHotspots(): List<InteractiveHotspotSpec> {
        val spCount = CockpitFeatureCounts.speedometerStylesCount
        val themesCount = CockpitFeatureCounts.readyThemesCount
        val bgCount = CockpitFeatureCounts.backgroundScenesCount
        val accentCount = CockpitFeatureCounts.accentThemesCount
        val carsCount = CockpitFeatureCounts.vehicleModelsCount
        return listOf(
            InteractiveHotspotSpec(
                targetId = "home_speedometer",
                shortLabelAr = "عداد السرعة",
                titleAr = "عداد السرعة التفاعلي ($spCount شكلاً)",
                summaryAr = "اضغط مطوّلاً على عداد السرعة لتعديل حجمه أو اختيار شكله وألوانه فوراً من بين $spCount شكلاً احترافياً، مع دعم النقل الحر والتكبير بإصبعين.",
                optionsAndFeaturesAr = listOf(
                    "$spCount شكل عداد (كلاسيكي، فورمولا F1، توربو، 4x4، HUD...)",
                    "ضغط مطوّل = فتح قائمة تعديل الحجم والشكل والألوان",
                    "تكبير/تصغير بإصبعين + نقل حر لأي مكان",
                    "تنبيه تجاوز سرعة الطريق تلقائياً بالـ GPS",
                    "عرض عداد الممشى الكلي مدمج أسفل العداد"
                ),
                gestureTips = listOf(
                    InteractiveTourGestureTip("ضغط مطوّل لتعديل الشكل والحجم", Icons.Rounded.TouchApp),
                    InteractiveTourGestureTip("تكبير/تصغير بإصبعين", Icons.Rounded.OpenInFull),
                    InteractiveTourGestureTip("سحب حر في وضع التعديل", Icons.Rounded.OpenWith)
                ),
                icon = Icons.Rounded.Speed
            ),
            InteractiveHotspotSpec(
                targetId = "home_vehicle_hero",
                shortLabelAr = "مجسم سيارتك",
                titleAr = "مجسم سيارتك ثلاثي الأبعاد 360°",
                summaryAr = "اسحب المجسم بإصبعك لتدوير السيارة 360°، واضغط عليه للدخول السريع لبيانات الحرارة وضغط الكفرات، مع دعم $carsCount موديلاً مختلفاً.",
                optionsAndFeaturesAr = listOf(
                    "دوران حر 360° باللمس المباشر",
                    "اختيار من بين $carsCount موديلاً وألواناً للسيارة",
                    "تنبيه بصري فوري عند انخفاض ضغط أي إطار",
                    "تكبير/تصغير بإصبعين ونقل حر"
                ),
                gestureTips = listOf(
                    InteractiveTourGestureTip("سحب لتدوير السيارة 360°", Icons.Rounded.OpenWith),
                    InteractiveTourGestureTip("ضغطة = فتح شاشة السيارة", Icons.Rounded.TouchApp)
                ),
                icon = Icons.Rounded.DirectionsCar,
                targetDestination = CockpitDestination.VEHICLE
            ),
            InteractiveHotspotSpec(
                targetId = "home_themes_4k",
                shortLabelAr = "الثيمات",
                titleAr = "اختصار الثيمات 4K والخلفيات",
                summaryAr = "غيّر هوية شاشة سيارتك بضغطة واحدة: يتوفر $themesCount ثيماً كاملاً جاهزاً، $bgCount خلفية ومشهداً، و$accentCount لون إضاءة.",
                optionsAndFeaturesAr = listOf(
                    "$themesCount ثيم كامل جاهز (رملي، رياضي، ليلي، فاخر...)",
                    "$bgCount خلفية ومشهد (الرياض، العلا، دبي، الصحراء...)",
                    "$accentCount لون إضاءة وتخصيص كامل للشفافية",
                    "تبديل تلقائي بين النهاري والليلي مع الغروب"
                ),
                gestureTips = listOf(
                    InteractiveTourGestureTip("ضغطة = فتح مركز الثيمات", Icons.Rounded.TouchApp),
                    InteractiveTourGestureTip("تكبير/تصغير بإصبعين", Icons.Rounded.OpenInFull)
                ),
                icon = Icons.Rounded.Palette,
                targetDestination = CockpitDestination.CUSTOMIZE
            ),
            InteractiveHotspotSpec(
                targetId = "home_road_hazard",
                shortLabelAr = "نقاط التحذير",
                titleAr = "رادار نقاط التحذير الشخصية على الطريق",
                summaryAr = "اضغط مرة واحدة عند المطب أو الحفرة أو كاميرا ساهر لحفظ موقعها واتجاهها، وسينبهك التطبيق صوتياً قبل الوصول إليها في كل مرة. الزر حر النقل والتكبير.",
                optionsAndFeaturesAr = listOf(
                    "حفظ فوري بضغطة واحدة (مطب، حفرة، ساهر، رادار، تحويل)",
                    "تنبيه صوتي وبانر مسبق من 150 إلى 500 متر حسب سرعتك",
                    "يميز اتجاه السير ولا يزعجك في المسار المعاكس",
                    "قابل للنقل بإصبع والتكبير بإصبعين لأي مكان بالشاشة"
                ),
                gestureTips = listOf(
                    InteractiveTourGestureTip("ضغطة واحدة = حفظ فوري", Icons.Rounded.TouchApp),
                    InteractiveTourGestureTip("سحب حر بإصبع لأي زاوية", Icons.Rounded.OpenWith),
                    InteractiveTourGestureTip("تكبير/تصغير بإصبعين", Icons.Rounded.OpenInFull)
                ),
                icon = Icons.Rounded.WarningAmber
            ),
            InteractiveHotspotSpec(
                targetId = "home_offroad_mode",
                shortLabelAr = "وضع البر 4x4",
                titleAr = "زر وضع البر والكشتات الاحترافي 4x4",
                summaryAr = "يفتح لوحة البر الكاملة بدون إنترنت: حاسبة وقود العودة، مسار العودة للأسفلت، ميزان ميلان الطعوس، وتنبيه نفخ الكفرات.",
                optionsAndFeaturesAr = listOf(
                    "يعمل 100% بدون إنترنت عبر GPS والحساسات",
                    "حاسبة وقود العودة (مدى الطبلون كم / لتر / % / OBD)",
                    "خصم GPS تلقائي للوقود وتنبيه قبل نقطة اللاعودة",
                    "مسار العودة + بوصلة + بطاقة طوارئ SOS برمز QR"
                ),
                gestureTips = listOf(
                    InteractiveTourGestureTip("ضغطة = فتح وضع البر 4x4", Icons.Rounded.TouchApp),
                    InteractiveTourGestureTip("سحب حر بإصبع لأي مكان", Icons.Rounded.OpenWith)
                ),
                icon = Icons.Rounded.Terrain,
                opensOffRoadContext = true
            ),
            InteractiveHotspotSpec(
                targetId = "home_smart_library",
                shortLabelAr = "المكتبة الذكية",
                titleAr = "المكتبة الذكية والأذكار والذكاء الاصطناعي",
                summaryAr = "دليلك السريع لأذكار القيادة والصباح والمساء، ونصائح صيانة مخصصة لسيارتك عبر الذكاء الاصطناعي، وفك شفرة رقم الشاصي VIN.",
                optionsAndFeaturesAr = listOf(
                    "أذكار الركوب والصباح والمساء صوتياً وبصرياً",
                    "مستشار ذكي يعطي نصائح حسب سيارتك وطقسك",
                    "قارئ رقم الشاصي VIN ومواصفات السيارة",
                    "قابل للنقل الحر بإصبع واحد"
                ),
                gestureTips = listOf(
                    InteractiveTourGestureTip("ضغطة = فتح المكتبة الذكية", Icons.Rounded.TouchApp),
                    InteractiveTourGestureTip("سحب حر بإصبع لأي مكان", Icons.Rounded.OpenWith)
                ),
                icon = Icons.AutoMirrored.Rounded.MenuBook
            ),
            InteractiveHotspotSpec(
                targetId = "home_weather_widget",
                shortLabelAr = "الطقس الحي",
                titleAr = "بطاقة الطقس الحي وتأثيرات الشاشة",
                summaryAr = "تعرض الحرارة والرياح وحالة الجو في موقعك أو مدينتك المختارة، مع إمكانية اختيار شكل الأيقونة وتأثيرات المطر والغبار على الشاشة.",
                optionsAndFeaturesAr = listOf(
                    "تحديث حي حسب موقعك GPS أو اختيار المدينة",
                    "تأثيرات شاشة تفاعلية (مطر، غبار، غيوم، شمس)",
                    "أنماط متعددة لأيقونة الطقس"
                ),
                gestureTips = listOf(
                    InteractiveTourGestureTip("ضغطة = تغيير المدينة أو الشكل", Icons.Rounded.TouchApp),
                    InteractiveTourGestureTip("ضغط مطوّل لتعديل المكان والحجم", Icons.Rounded.OpenWith)
                ),
                icon = Icons.Rounded.WbSunny
            ),
            InteractiveHotspotSpec(
                targetId = "home_prayer_qibla",
                shortLabelAr = "الصلاة والقبلة",
                titleAr = "مواقيت الصلاة والقبلة الحية",
                summaryAr = "يعرض الوقت المتبقي للصلاة القادمة وسهم بوصلة القبلة الدقيق أينما كنت، ويضبط الوضع الليلي التلقائي مع الشروق والمغرب.",
                optionsAndFeaturesAr = listOf(
                    "عد تنازلي حي للصلاة القادمة بدون إنترنت",
                    "سهم بوصلة قبلة حي بحساسات السيارة",
                    "يدعم التبديل التلقائي للوضع الليلي"
                ),
                gestureTips = listOf(
                    InteractiveTourGestureTip("ضغطة = اختيار المدينة", Icons.Rounded.TouchApp),
                    InteractiveTourGestureTip("تكبير/تصغير بإصبعين", Icons.Rounded.OpenInFull)
                ),
                icon = Icons.Rounded.Mosque
            ),
            InteractiveHotspotSpec(
                targetId = "top_status_bar",
                shortLabelAr = "الشريط العلوي",
                titleAr = "الشريط العلوي للمعلومات والأدوات السريعة",
                summaryAr = "يعرض الساعة والتاريخ، الخريطة المصغرة العائمة، عداد الرحلات، وتنبيهات السرعة والحرارة، مع إمكانية تخصيص الأيقونات الظاهرة وحجمها.",
                optionsAndFeaturesAr = listOf(
                    "فتح الخريطة المصغرة العائمة فوق أي شاشة",
                    "عداد رحلات حي يسجل المسافة والوقت",
                    "تخصيص محاذاة وحجم وإخفاء أيقونات الشريط"
                ),
                gestureTips = listOf(
                    InteractiveTourGestureTip("ضغطة على أي أيقونة لتشغيلها", Icons.Rounded.TouchApp)
                ),
                icon = Icons.Rounded.Tune
            )
        )
    }

    fun dockSharedHotspots(): List<InteractiveHotspotSpec> {
        val spCount = CockpitFeatureCounts.speedometerStylesCount
        val themesCount = CockpitFeatureCounts.readyThemesCount
        val bgCount = CockpitFeatureCounts.backgroundScenesCount
        val accentCount = CockpitFeatureCounts.accentThemesCount
        val quranCount = CockpitFeatureCounts.quranStationsCount
        return listOf(
            InteractiveHotspotSpec(
                targetId = "dock_apps",
                shortLabelAr = "التطبيقات",
                titleAr = "تبويب التطبيقات وإضافة الاختصارات",
                summaryAr = "يعرض كل التطبيقات المثبتة على شاشة سيارتك بأزرار كبيرة، ويمكنك سحب الشريط السفلي لليمين لإضافة اختصار لأي تطبيق تريده مباشرة في الشريط!",
                optionsAndFeaturesAr = listOf(
                    "اسحب الشريط السفلي لليمين لإضافة اختصارات لأي تطبيق (+)",
                    "اضغط مطوّلاً على أي أيقونة في الشريط لتبديلها أو استبدالها بتطبيق",
                    "تصفية وبحث سريع بين جميع تطبيقات الشاشة"
                ),
                gestureTips = listOf(
                    InteractiveTourGestureTip("سحب الشريط السفلي لليمين = اختصارات (+)", Icons.Rounded.SwipeRight),
                    InteractiveTourGestureTip("ضغط مطوّل = إدارة وتبديل الأيقونة", Icons.Rounded.TouchApp)
                ),
                icon = Icons.Rounded.Apps,
                targetDestination = CockpitDestination.APPS
            ),
            InteractiveHotspotSpec(
                targetId = "dock_swipe_shortcuts",
                shortLabelAr = "اختصارات الشريط (+)",
                titleAr = "إضافة اختصار لأي تطبيق في الشريط السفلي",
                summaryAr = "اسحب الشريط السفلي لليمين (أو اضغط على نقاط الصفحات هنا) لتظهر لك خانات (+) وتضيف أي تطبيق تفضله مثل يوتيوب أو سبوتيفاي أو خرائط جوجل بضغطة واحدة.",
                optionsAndFeaturesAr = listOf(
                    "سحب الشريط السفلي لليمين يكشف صفحة اختصارات إضافية",
                    "ضغطة على (+) تختار أي تطبيق مثبّت لإضافته فوراً",
                    "ضغط مطوّل على أي اختصار لنقله أو تغييره أو حذفه"
                ),
                gestureTips = listOf(
                    InteractiveTourGestureTip("اسحب الشريط السفلي لليمين", Icons.Rounded.SwipeRight),
                    InteractiveTourGestureTip("اضغط (+) لإضافة تطبيق", Icons.Rounded.AddCircleOutline)
                ),
                icon = Icons.Rounded.AddCircleOutline
            ),
            InteractiveHotspotSpec(
                targetId = "dock_navigation",
                shortLabelAr = "الخرائط",
                titleAr = "تبويب الخرائط والملاحة الذكية",
                summaryAr = "ضغطة واحدة تفتح تطبيق الملاحة المفضل لديك (خرائط جوجل، Waze، أو الخريطة المدمجة)، والضغط المطوّل يتيح لك تغيير تطبيق الملاحة الافتراضي.",
                optionsAndFeaturesAr = listOf(
                    "خريطة مدمجة (ليلي / أقمار صناعية) + خريطة مصغرة عائمة",
                    "ضغط مطوّل على أيقونة الخرائط لاختيار Google Maps أو Waze",
                    "حفظ موقع المنزل للعودة السريعة بضغطة واحدة"
                ),
                gestureTips = listOf(
                    InteractiveTourGestureTip("ضغطة = فتح الملاحة", Icons.Rounded.TouchApp),
                    InteractiveTourGestureTip("ضغط مطوّل = اختيار تطبيق الخرائط", Icons.Rounded.Map)
                ),
                icon = Icons.Rounded.Map,
                targetDestination = CockpitDestination.NAVIGATION
            ),
            InteractiveHotspotSpec(
                targetId = "dock_media",
                shortLabelAr = "القرآن",
                titleAr = "تبويب القرآن الكريم والصوتيات",
                summaryAr = "بث مباشر لـ $quranCount إذاعة للقرآن الكريم (مكة والمدينة وكبار القرّاء) مع مشغل ملفات صوتية محلية يعمل في الخلفية أثناء القيادة.",
                optionsAndFeaturesAr = listOf(
                    "$quranCount إذاعة قرآن كريم وبث مباشر للحرمين",
                    "تشغيل ملفاتك الصوتية المحلية بدون إنترنت",
                    "استمرار الصوت في الخلفية أثناء الملاحة"
                ),
                gestureTips = listOf(
                    InteractiveTourGestureTip("ضغطة = فتح مشغّل القرآن", Icons.Rounded.TouchApp)
                ),
                icon = Icons.Rounded.PlayCircleOutline,
                targetDestination = CockpitDestination.MEDIA
            ),
            InteractiveHotspotSpec(
                targetId = "dock_maintenance",
                shortLabelAr = "الصيانة",
                titleAr = "تبويب الصيانة الدورية والوثائق",
                summaryAr = "يتابع عمر زيت المحرك والقير والفحمات والفلاتر تلقائياً حسب عداد الممشى، ويذكّرك بمواعيد انتهاء التأمين والفحص الدوري والاستمارة.",
                optionsAndFeaturesAr = listOf(
                    "نسب استهلاك حية لزيت المحرك والقير والفحمات",
                    "تصفير بضغطة واحدة بعد الصيانة + سجل تاريخي",
                    "تنبيهات ذكية لانتهاء التأمين والفحص والاستمارة"
                ),
                gestureTips = listOf(
                    InteractiveTourGestureTip("ضغطة = فتح جدول الصيانة", Icons.Rounded.TouchApp)
                ),
                icon = Icons.Rounded.Build,
                targetDestination = CockpitDestination.MAINTENANCE
            ),
            InteractiveHotspotSpec(
                targetId = "dock_vehicle",
                shortLabelAr = "السيارة وOBD",
                titleAr = "تبويب السيارة وفحص OBD-II",
                summaryAr = "مراقبة حية لحرارة المحرك والقير والبطارية وضغط الكفرات TPMS، مع ربط OBD-II بلوتوث/Wi-Fi لفحص الأعطال وشرحها بالذكاء الاصطناعي.",
                optionsAndFeaturesAr = listOf(
                    "ربط مباشر بأجهزة OBD-II (Bluetooth وWi-Fi)",
                    "فحص أكواد الأعطال DTC وشرحها بالعربي بالـ AI",
                    "مراقبة حرارة المحرك والقير وضغط الكفرات",
                    "تغيير شكل عداد السرعة ($spCount شكلاً)"
                ),
                gestureTips = listOf(
                    InteractiveTourGestureTip("ضغطة = فتح شاشة السيارة", Icons.Rounded.TouchApp)
                ),
                icon = Icons.Rounded.DirectionsCar,
                targetDestination = CockpitDestination.VEHICLE
            ),
            InteractiveHotspotSpec(
                targetId = "dock_phone",
                shortLabelAr = "الاتصال",
                titleAr = "تبويب الاتصال السريع",
                summaryAr = "لوحة اتصال بأزرار ضخمة مصممة للقيادة السريعة مع اختصارات المكالمات والواتساب وتطبيقات الهاتف على الشاشة.",
                optionsAndFeaturesAr = listOf(
                    "أزرار اتصال كبيرة واضحة للقيادة",
                    "اختصارات واتساب ومكالمات بلوتوث",
                    "اختيار تطبيق الهاتف المفضل في الشاشة"
                ),
                gestureTips = listOf(
                    InteractiveTourGestureTip("ضغطة = فتح لوحة الاتصال", Icons.Rounded.TouchApp)
                ),
                icon = Icons.Rounded.Call,
                targetDestination = CockpitDestination.PHONE
            ),
            InteractiveHotspotSpec(
                targetId = "dock_customize",
                shortLabelAr = "الإعدادات",
                titleAr = "مركز الإعدادات والتخصيص الشامل",
                summaryAr = "تحكم كامل بكل تفاصيل التطبيق: $themesCount ثيماً جاهزاً، $bgCount خلفية، $accentCount لون إضاءة، $spCount شكل عداد، والنسخ الاحتياطي وأيقونة الاستعلام (?).",
                optionsAndFeaturesAr = listOf(
                    "$themesCount ثيم كامل جاهز + $bgCount خلفية + $accentCount لون",
                    "$spCount شكل عداد سرعة + ${CockpitFeatureCounts.fontPresetsCount} خطوط عربية",
                    "بحث فوري بأعلى الإعدادات للوصول لأي خيار",
                    "نسخ احتياطي واستعادة + تحديثات التطبيق"
                ),
                gestureTips = listOf(
                    InteractiveTourGestureTip("ضغطة = فتح الإعدادات", Icons.Rounded.TouchApp)
                ),
                icon = Icons.Rounded.Settings,
                targetDestination = CockpitDestination.CUSTOMIZE
            )
        )
    }

    fun offRoadHotspots(): List<InteractiveHotspotSpec> = listOf(
        InteractiveHotspotSpec(
            targetId = "offroad_fuel_guard",
            shortLabelAr = "وقود العودة",
            titleAr = "حاسبة نقطة اللاعودة لوقود البر",
            summaryAr = "أدخل مدى الطبلون بالكم أو المتبقي باللتر أو النسبة (أو اقرأه من OBD)، ويخصم التطبيق المسافة تلقائياً بالـ GPS وينبّهك قبل التعمق الزائد في الرمال.",
            optionsAndFeaturesAr = listOf(
                "4 طرق إدخال: مدى الطبلون (كم)، المتبقي (لتر)، نسبة التانكي %، أو OBD حي",
                "خصم GPS تلقائي للوقود المستهلك أثناء المشي",
                "معامل استهلاك التطعيس (رمال ناعمة / غراز / دبل ثقيل)",
                "تنبيه تلقائي أعلى الشاشة قبل تجاوز مسافة العودة للأسفلت"
            ),
            icon = Icons.Rounded.LocalGasStation
        ),
        InteractiveHotspotSpec(
            targetId = "offroad_breadcrumb",
            shortLabelAr = "مسار العودة",
            titleAr = "مسار العودة للأسفلت ونقاط البر بدون إنترنت",
            summaryAr = "يرسم أثرك بالـ GPS تلقائياً ويحفظ موقع «مدخل الأسفلت» أو «المخيم» مع سهم بوصلة يوجّهك للعودة حتى بدون تغطية شبكة.",
            optionsAndFeaturesAr = listOf(
                "تسجيل أثر العودة (Breadcrumb) بدون إنترنت",
                "حفظ نقاط مهمة (مدخل الأسفلت، المخيم، بئر، سيارة صديق)",
                "بطاقة طوارئ SOS وإحداثيات برمز QR للمشاركة السريعة"
            ),
            icon = Icons.Rounded.Explore
        ),
        InteractiveHotspotSpec(
            targetId = "offroad_tilt_tires",
            shortLabelAr = "الميلان والتنسيم",
            titleAr = "ميزان ميلان الطعوس وتنبيه نفخ الكفرات",
            summaryAr = "يعرض زاوية ميلان السيارة (طولي وعرضي) مع تنبيه صوتي عند الخطر، ويذكّرك تلقائياً بنفخ الكفرات إذا عدت للأسفلت بسرعة بعد التنسيم.",
            optionsAndFeaturesAr = listOf(
                "ميزان ميلان حي مع حفظ أعلى زاوية وصلت لها",
                "تنبيه صوتي وبصري عند اقتراب زاوية الخطر",
                "تنبيه تلقائي عند نسيان نفخ الكفرات على الأسفلت"
            ),
            icon = Icons.Rounded.Terrain
        )
    )

    private fun appsScreenHotspots(): List<InteractiveHotspotSpec> = listOf(
        InteractiveHotspotSpec(
            targetId = "apps_launcher_overview",
            shortLabelAr = "قائمة التطبيقات",
            titleAr = "مشغّل تطبيقات شاشة السيارة",
            summaryAr = "تصفح وشغّل جميع التطبيقات المثبتة على شاشة سيارتك بأزرار كبيرة مصممة للقيادة، مع إمكانية تثبيت أي تطبيق كاختصار مباشر في الشريط السفلي.",
            optionsAndFeaturesAr = listOf(
                "تشغيل سريع ليوتيوب، سبوتيفاي، خرائط جوجل وغيرها",
                "اسحب الشريط السفلي لليمين لإضافة أي تطبيق كاختصار (+)",
                "تحديث تلقائي عند تثبيت تطبيقات جديدة على الشاشة"
            ),
            gestureTips = listOf(
                InteractiveTourGestureTip("سحب الشريط السفلي لليمين = إضافة اختصار", Icons.Rounded.SwipeRight)
            ),
            icon = Icons.Rounded.Apps
        )
    )

    private fun navigationScreenHotspots(): List<InteractiveHotspotSpec> = listOf(
        InteractiveHotspotSpec(
            targetId = "nav_map_overview",
            shortLabelAr = "الخريطة والملاحة",
            titleAr = "الخرائط المدمجة والملاحة الذكية",
            summaryAr = "خريطة تفاعلية بنمط ليلي وأقمار صناعية مع خريطة مصغرة عائمة، وفتح مباشر لخرائط جوجل أو Waze بضغطة واحدة.",
            optionsAndFeaturesAr = listOf(
                "خريطة مدمجة (عادي / ليلي / أقمار صناعية)",
                "فتح Google Maps أو Waze بضغطة أو تقسيم شاشة",
                "توجيه سريع لموقع المنزل المحفوظ"
            ),
            icon = Icons.Rounded.Map
        )
    )

    private fun mediaScreenHotspots(): List<InteractiveHotspotSpec> = listOf(
        InteractiveHotspotSpec(
            targetId = "media_quran_overview",
            shortLabelAr = "إذاعات القرآن",
            titleAr = "إذاعات القرآن الكريم والصوتيات المحلية",
            summaryAr = "استمع لـ ${CockpitFeatureCounts.quranStationsCount} إذاعة قرآن كريم مباشرة (مكة، المدينة، وكبار القرّاء) أو أضف ملفاتك الصوتية المحلية للاستماع بدون إنترنت.",
            optionsAndFeaturesAr = listOf(
                "${CockpitFeatureCounts.quranStationsCount} إذاعة قرآن كريم مصنفة حسب القرّاء",
                "إضافة وتشغيل ملفات صوتية محلية بدون إنترنت",
                "تحكم كامل بالتكرار والعشوائي والتشغيل بالخلفية"
            ),
            icon = Icons.Rounded.PlayCircleOutline
        )
    )

    private fun maintenanceScreenHotspots(): List<InteractiveHotspotSpec> = listOf(
        InteractiveHotspotSpec(
            targetId = "maintenance_overview",
            shortLabelAr = "جدول الصيانة",
            titleAr = "متابعة الصيانة الدورية والوثائق",
            summaryAr = "يحسب المتبقي لكل قطعة (زيت المحرك، القير، الفحمات، الفلاتر، البواجي) تلقائياً مع عداد الممشى، مع سجل تاريخي وتذكير الوثائق.",
            optionsAndFeaturesAr = listOf(
                "تصفير فوري بعد كل صيانة وتوثيق في السجل",
                "تنبيهات مسبقة عند وصول الاستهلاك لـ 75% و90%",
                "تذكير انتهاء التأمين والفحص الدوري والاستمارة"
            ),
            icon = Icons.Rounded.Build
        )
    )

    private fun vehicleScreenHotspots(): List<InteractiveHotspotSpec> = listOf(
        InteractiveHotspotSpec(
            targetId = "vehicle_obd_overview",
            shortLabelAr = "فحص OBD والحرارة",
            titleAr = "شاشة السيارة وفحص OBD-II الذكي",
            summaryAr = "راقب حرارة المحرك والقير والبطارية وضغط الكفرات، وافحص أكواد أعطال المحرك DTC مع شرح عربي واضح بالذكاء الاصطناعي.",
            optionsAndFeaturesAr = listOf(
                "دعم OBD-II عبر بلوتوث وWi-Fi مع اتصال تلقائي",
                "فحص ومسح أعطال المحرك وشرحها بالـ AI",
                "تخصيص عداد السرعة (${CockpitFeatureCounts.speedometerStylesCount} شكلاً) وحجمه",
                "زر دخول مباشر لوضع البر 4x4"
            ),
            icon = Icons.Rounded.DirectionsCar
        )
    )

    private fun phoneScreenHotspots(): List<InteractiveHotspotSpec> = listOf(
        InteractiveHotspotSpec(
            targetId = "phone_overview",
            shortLabelAr = "لوحة الاتصال",
            titleAr = "لوحة الاتصال السريع الآمنة للقيادة",
            summaryAr = "اتصال سريع بأزرار ضخمة مع دعم البلوتوث ومكالمات واتساب وتطبيق الهاتف المفضل على شاشة السيارة.",
            optionsAndFeaturesAr = listOf(
                "لوحة أرقام كبيرة للقيادة الآمنة",
                "دعم الاتصال عبر البلوتوث وواتساب",
                "اختيار تطبيق الهاتف الافتراضي للشاشة"
            ),
            icon = Icons.Rounded.Call
        )
    )

    private fun settingsScreenHotspots(): List<InteractiveHotspotSpec> = listOf(
        InteractiveHotspotSpec(
            targetId = "settings_themes_overview",
            shortLabelAr = "الثيمات والمظهر",
            titleAr = "الثيمات والخلفيات والألوان والخطوط",
            summaryAr = "يضم التطبيق ${CockpitFeatureCounts.readyThemesCount} ثيماً كاملاً جاهزاً، ${CockpitFeatureCounts.backgroundScenesCount} خلفية ومشهداً، ${CockpitFeatureCounts.accentThemesCount} لون إضاءة، و${CockpitFeatureCounts.fontPresetsCount} خطوط عربية.",
            optionsAndFeaturesAr = listOf(
                "${CockpitFeatureCounts.readyThemesCount} ثيم كامل جاهز بتطبيق فوري",
                "${CockpitFeatureCounts.backgroundScenesCount} خلفية (الرياض، العلا، دبي، الصحراء، القمر...)",
                "${CockpitFeatureCounts.accentThemesCount} لون إضاءة + تحكم كامل بالشفافية",
                "وضع ليلي تلقائي وفلتر راحة العين"
            ),
            icon = Icons.Rounded.AutoAwesome
        ),
        InteractiveHotspotSpec(
            targetId = "settings_speedometer_layout",
            shortLabelAr = "العدادات والتخطيط",
            titleAr = "تخصيص العدادات وأبعاد الشاشة",
            summaryAr = "اختر من بين ${CockpitFeatureCounts.speedometerStylesCount} شكل عداد سرعة، اضبط مقاسات الشاشة تلقائياً، ورتّب أو أخفِ أي عنصر في الشاشة الرئيسية والشريط السفلي.",
            optionsAndFeaturesAr = listOf(
                "${CockpitFeatureCounts.speedometerStylesCount} شكل عداد سرعة + ألوان شريط مخصصة",
                "تكيف تلقائي مع جميع مقاسات شاشات السيارات",
                "تحرير تخطيط الشاشة الرئيسية والشريط السفلي"
            ),
            icon = Icons.Rounded.Speed
        ),
        InteractiveHotspotSpec(
            targetId = "settings_system_backup",
            shortLabelAr = "النظام والاستعلام",
            titleAr = "النسخ الاحتياطي والتحديثات وأيقونة الاستعلام",
            summaryAr = "احفظ كل إعداداتك في نسخة احتياطية واستعدها في أي وقت، تحقق من تحديثات التطبيق، وتحكم في أيقونة الاستعلام (?) والبحث الفوري بأعلى الإعدادات.",
            optionsAndFeaturesAr = listOf(
                "تصدير واستيراد نسخة احتياطية لكل الإعدادات",
                "فحص وتثبيت التحديثات بضغطة واحدة",
                "بحث سريع أعلى الإعدادات للوصول لأي خيار"
            ),
            icon = Icons.Rounded.Settings
        )
    )
}

/**
 * Interactive "Tap-the-Icon to Explain" Spotlight Overlay.
 * - Highlights REAL icons/widgets on screen using their live coordinates from [LocalTourTargetRegistry].
 * - Tapping any highlighted icon (or its pulsing '?' pin) pops up a non-overlapping explanation card
 *   with full available features, real counts, and touch gestures.
 * - Includes Quick Tab Index bar (Suggestion #2) and Driving Safety Guard warning (Suggestion #3).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InteractiveTapExplainOverlay(
    visible: Boolean,
    currentDestination: CockpitDestination,
    isOffRoadOpen: Boolean,
    speedKmh: Int,
    onJumpToTabContext: (CockpitDestination, Boolean) -> Unit,
    onSwitchToFullGuidedTour: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val registry = LocalTourTargetRegistry.current
    val accent = LocalCockpitAccent.current
    val density = LocalDensity.current
    val isDrivingWarn = InteractiveTourCatalog.isDrivingWarningActive(speedKmh)

    val allHotspots = remember(currentDestination, isOffRoadOpen) {
        InteractiveHotspotCatalog.hotspotsForContext(
            destination = currentDestination,
            isOffRoadOpen = isOffRoadOpen
        )
    }

    var overlayRootOffset by remember { mutableStateOf(Offset.Zero) }
    val rawBoundsSnapshot = registry?.snapshot().orEmpty()
    val boundsSnapshot = remember(rawBoundsSnapshot, overlayRootOffset) {
        if (overlayRootOffset == Offset.Zero) {
            rawBoundsSnapshot
        } else {
            rawBoundsSnapshot.mapValues { (_, r) ->
                r.translate(-overlayRootOffset.x, -overlayRootOffset.y)
            }
        }
    }
    // Keep hotspots that either have real live bounds on screen OR are screen-level feature cards
    val visibleHotspots = remember(allHotspots, boundsSnapshot) {
        allHotspots.filter { spec ->
            boundsSnapshot.containsKey(spec.targetId) ||
                (!spec.targetId.startsWith("home_") && !spec.targetId.startsWith("dock_") && spec.targetId != "top_status_bar")
        }.ifEmpty { allHotspots }
    }

    var selectedTargetId by remember(currentDestination, isOffRoadOpen, visible) {
        mutableStateOf<String?>(null)
    }

    // Auto-select the first screen-specific hotspot on secondary screens so user sees immediate rich guide
    LaunchedEffect(visible, currentDestination, isOffRoadOpen) {
        if (visible) {
            selectedTargetId = if (currentDestination == CockpitDestination.COCKPIT && !isOffRoadOpen) {
                null // On Home screen, let all real icons glow so user taps any icon directly!
            } else {
                visibleHotspots.firstOrNull()?.targetId
            }
        }
    }

    val selectedSpec = visibleHotspots.firstOrNull { it.targetId == selectedTargetId }
    val selectedIndex = visibleHotspots.indexOfFirst { it.targetId == selectedTargetId }
    val selectedBounds = selectedTargetId?.let { boundsSnapshot[it] }

    if (visible) {
        BackHandler(onBack = onDismiss)
    }

    val pulseTransition = rememberInfiniteTransition(label = "hotspot_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(1150, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hotspot_pulse_scale"
    )
    val glowAlpha by pulseTransition.animateFloat(
        initialValue = 0.42f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(1150, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hotspot_glow_alpha"
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(200)),
        exit = fadeOut(tween(170)),
        modifier = modifier
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    if (coords.isAttached) {
                        val pos = coords.positionInRoot()
                        if (abs(pos.x - overlayRootOffset.x) > 1f || abs(pos.y - overlayRootOffset.y) > 1f) {
                            overlayRootOffset = pos
                        }
                    }
                }
                .testTag("interactive_tap_explain_overlay")
        ) {
            val containerWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val containerHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
            val anchoredHotspots = visibleHotspots.mapNotNull { spec ->
                boundsSnapshot[spec.targetId]?.let { rect -> spec to rect }
            }

            // 1. Translucent spotlight scrim with real punched-out cutouts for live anchored icons
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            ) {
                val scrimAlpha = if (selectedSpec != null) 0.68f else 0.50f
                drawRect(color = ObsidianBlack.copy(alpha = scrimAlpha))

                anchoredHotspots.forEach { (spec, rect) ->
                    val isSelected = spec.targetId == selectedTargetId
                    val pad = if (isSelected) 8.dp.toPx() else 4.dp.toPx()
                    val left = (rect.left - pad).coerceAtLeast(0f)
                    val top = (rect.top - pad).coerceAtLeast(0f)
                    val right = (rect.right + pad).coerceAtMost(size.width)
                    val bottom = (rect.bottom + pad).coerceAtMost(size.height)
                    val w = (right - left).coerceAtLeast(1f)
                    val h = (bottom - top).coerceAtLeast(1f)
                    val corner = CornerRadius(18.dp.toPx(), 18.dp.toPx())

                    // Punch out clear window over real UI element so user sees the actual icon!
                    drawRoundRect(
                        color = Color.Transparent,
                        topLeft = Offset(left, top),
                        size = Size(w, h),
                        cornerRadius = corner,
                        blendMode = BlendMode.Clear
                    )
                    // Glowing ring around the real icon
                    drawRoundRect(
                        color = if (isSelected) accent.primary else accent.primary.copy(alpha = glowAlpha * 0.72f),
                        topLeft = Offset(left, top),
                        size = Size(w, h),
                        cornerRadius = corner,
                        style = Stroke(width = if (isSelected) 3.dp.toPx() else 1.8.dp.toPx())
                    )
                }
            }

            // 2. Direct clickable hitboxes & pulsing (?) badges positioned LIVE over every anchored icon
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                anchoredHotspots.forEach { (spec, rect) ->
                    val isSelected = spec.targetId == selectedTargetId
                    val widthDp = with(density) { rect.width.toDp() }.coerceAtLeast(48.dp)
                    val heightDp = with(density) { rect.height.toDp() }.coerceAtLeast(48.dp)
                    val offsetX = rect.left.roundToInt().coerceIn(0, (containerWidthPx - 48f).roundToInt().coerceAtLeast(0))
                    val offsetY = rect.top.roundToInt().coerceIn(0, (containerHeightPx - 48f).roundToInt().coerceAtLeast(0))

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(offsetX, offsetY) }
                            .size(width = widthDp, height = heightDp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { selectedTargetId = spec.targetId }
                            .testTag("tap_explain_hotspot_${spec.targetId}"),
                        contentAlignment = Alignment.TopEnd
                    ) {
                        // Compact pulsing '?' indicator pin at corner of the real icon
                        Surface(
                            modifier = Modifier
                                .padding(2.dp)
                                .scale(if (isSelected) 1.12f else pulseScale),
                            shape = CircleShape,
                            color = if (isSelected) accent.primary else CockpitSurface.copy(alpha = 0.94f),
                            border = BorderStroke(1.4.dp, if (isSelected) ObsidianBlack else accent.primary),
                            shadowElevation = 6.dp
                        ) {
                            Box(
                                modifier = Modifier.size(26.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Help,
                                    contentDescription = "شرح ${spec.shortLabelAr}",
                                    tint = if (isSelected) ObsidianBlack else accent.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 3. Top Control Strip (RTL): Mode prompt + Driving Safety Guard + Quick Tab Index + Full Tour / Close
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = CockpitSurface.copy(alpha = 0.95f),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.3.dp, accent.primary.copy(alpha = 0.78f)),
                        shadowElevation = 10.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Help,
                                    contentDescription = "وضع الاستعلام باللمس",
                                    tint = accent.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "وضع الاستعلام التفاعلي — المس أي أيقونة مضيئة لشرحها",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "اضغط على أي عنصر أو شارة (?) لمعرفة وظيفته وخياراته وحركات اللمس",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(onClick = onSwitchToFullGuidedTour)
                                        .testTag("tap_explain_full_tour_button"),
                                    color = accent.primary.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, accent.primary)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "جولة شاملة",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = accent.primary
                                        )
                                    }
                                }

                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(onClick = onDismiss)
                                        .testTag("tap_explain_close_button"),
                                    color = CockpitCardElevated,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, CockpitOutline)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "إغلاق وضع الاستعلام",
                                            tint = TextSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "إغلاق",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }

                            // Driving Safety Guard Warning (Suggestion #3)
                            if (isDrivingWarn) {
                                Surface(
                                    color = StatusCaution.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, StatusCaution)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Warning,
                                            contentDescription = "تنبيه سلامة القيادة",
                                            tint = StatusCaution,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "السيارة تتحرك ($speedKmh كم/س) — سيُغلق الشرح تلقائياً عند 25 كم/س لسلامتك.",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = StatusCaution
                                        )
                                    }
                                }
                            }

                            // Quick Selectable Hotspot / Tab Index Chips (Suggestion #2)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                visibleHotspots.forEach { spec ->
                                    val isCurrent = spec.targetId == selectedTargetId
                                    Surface(
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .clickable { selectedTargetId = spec.targetId }
                                            .testTag("tap_explain_chip_${spec.targetId}"),
                                        color = if (isCurrent) accent.primary else CockpitCard,
                                        shape = RoundedCornerShape(11.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isCurrent) accent.primary else CockpitOutline.copy(alpha = 0.65f)
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = spec.icon,
                                                contentDescription = null,
                                                tint = if (isCurrent) ObsidianBlack else accent.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = spec.shortLabelAr,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.SemiBold
                                                ),
                                                color = if (isCurrent) ObsidianBlack else TextPrimary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Smart Non-Overlapping Callout Explanation Card for the tapped icon
                if (selectedSpec != null) {
                    val isTargetInLowerHalf = selectedBounds != null &&
                        selectedBounds.center.y > (containerHeightPx * 0.56f)
                    val cardAlignment = if (isTargetInLowerHalf) Alignment.Center else Alignment.BottomCenter
                    val cardBottomPad = if (isTargetInLowerHalf) 16.dp else 94.dp

                    AnimatedVisibility(
                        visible = true,
                        enter = fadeIn(tween(160)) + scaleIn(initialScale = 0.95f, animationSpec = spring(stiffness = 420f)),
                        exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.95f),
                        modifier = Modifier
                            .align(cardAlignment)
                            .navigationBarsPadding()
                            .padding(start = 14.dp, end = 14.dp, top = 128.dp, bottom = cardBottomPad)
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 650.dp)
                                .testTag("tap_explain_callout_card"),
                            shape = RoundedCornerShape(22.dp),
                            color = CockpitSurface.copy(alpha = 0.97f),
                            border = BorderStroke(1.6.dp, accent.primary),
                            shadowElevation = 18.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Header: Icon + Title + Step index + Close card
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
                                            modifier = Modifier.size(42.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = selectedSpec.icon,
                                                contentDescription = selectedSpec.titleAr,
                                                tint = accent.primary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        if (selectedIndex >= 0) {
                                            Text(
                                                text = "عنصر ${selectedIndex + 1} من ${visibleHotspots.size}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = accent.primary
                                            )
                                        }
                                        Text(
                                            text = selectedSpec.titleAr,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                            color = TextPrimary
                                        )
                                    }

                                    Surface(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .clickable { selectedTargetId = null }
                                            .testTag("tap_explain_dismiss_callout"),
                                        color = CockpitCardElevated,
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, CockpitOutline)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "إخفاء البطاقة واختيار أيقونة أخرى",
                                                tint = TextSecondary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }

                                // Summary
                                Text(
                                    text = selectedSpec.summaryAr,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = TextPrimary
                                )

                                // Available Options & Features
                                Surface(
                                    color = CockpitCard.copy(alpha = 0.90f),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, CockpitOutline.copy(alpha = 0.55f))
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "المزايا والخيارات المتوفرة:",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                            color = accent.primary
                                        )
                                        selectedSpec.optionsAndFeaturesAr.forEach { bullet ->
                                            Row(
                                                verticalAlignment = Alignment.Top,
                                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .padding(top = 6.dp)
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(StatusOptimal)
                                                )
                                                Text(
                                                    text = bullet,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = TextPrimary
                                                )
                                            }
                                        }
                                    }
                                }

                                // Gesture Tips
                                if (selectedSpec.gestureTips.isNotEmpty()) {
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        selectedSpec.gestureTips.forEach { tip ->
                                            Surface(
                                                color = accent.primary.copy(alpha = 0.14f),
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.55f))
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = tip.icon,
                                                        contentDescription = null,
                                                        tint = accent.primary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = tip.labelAr,
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = TextPrimary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Action Row: Prev / Open Tab / Next
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val canPrev = selectedIndex > 0
                                    Surface(
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable(enabled = canPrev) {
                                                if (canPrev) {
                                                    selectedTargetId = visibleHotspots[selectedIndex - 1].targetId
                                                }
                                            }
                                            .testTag("tap_explain_prev_button"),
                                        color = if (canPrev) CockpitCardElevated else CockpitCard.copy(alpha = 0.4f),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, CockpitOutline.copy(alpha = if (canPrev) 0.9f else 0.3f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                                contentDescription = "العنصر السابق",
                                                tint = if (canPrev) TextPrimary else TextSecondary.copy(alpha = 0.45f),
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "السابق",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = if (canPrev) TextPrimary else TextSecondary.copy(alpha = 0.45f)
                                            )
                                        }
                                    }

                                    // Optional button to jump straight into the tapped tab/mode and inspect its features
                                    val jumpDest = selectedSpec.targetDestination
                                    val shouldOfferJump = selectedSpec.opensOffRoadContext ||
                                        (jumpDest != null && (jumpDest != currentDestination || isOffRoadOpen))
                                    if (shouldOfferJump) {
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    onJumpToTabContext(
                                                        jumpDest ?: CockpitDestination.COCKPIT,
                                                        selectedSpec.opensOffRoadContext
                                                    )
                                                }
                                                .testTag("tap_explain_open_tab_button"),
                                            color = StatusOptimal.copy(alpha = 0.20f),
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.2.dp, StatusOptimal)
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(horizontal = 10.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "افتح واشرح التبويب",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                                    color = StatusOptimal,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }

                                    val nextIdx = if (selectedIndex in 0 until visibleHotspots.lastIndex) {
                                        selectedIndex + 1
                                    } else {
                                        0
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                selectedTargetId = visibleHotspots[nextIdx].targetId
                                            }
                                            .testTag("tap_explain_next_button"),
                                        color = accent.primary,
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "العنصر التالي",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                                color = ObsidianBlack
                                            )
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                                contentDescription = "العنصر التالي",
                                                tint = ObsidianBlack,
                                                modifier = Modifier.size(18.dp)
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
}
