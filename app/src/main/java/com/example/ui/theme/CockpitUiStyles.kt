package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.BuildCircle
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ContactPhone
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.DeviceThermostat
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhoneInTalk
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TimeToLeave
import androidx.compose.material.icons.outlined.TireRepair
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewCompact
import androidx.compose.material.icons.rounded.Adjust
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AssistantDirection
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.BuildCircle
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.ContactPhone
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.DirectionsCarFilled
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.ElectricCar
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Garage
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HomeRepairService
import androidx.compose.material.icons.rounded.ImportContacts
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MinorCrash
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.PermPhoneMsg
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.PinDrop
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.RingVolume
import androidx.compose.material.icons.rounded.SatelliteAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsPhone
import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.TimeToLeave
import androidx.compose.material.icons.rounded.TireRepair
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.ViewModule
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.sharp.Apps
import androidx.compose.material.icons.sharp.AutoStories
import androidx.compose.material.icons.sharp.Build
import androidx.compose.material.icons.sharp.Call
import androidx.compose.material.icons.sharp.Dashboard
import androidx.compose.material.icons.sharp.DashboardCustomize
import androidx.compose.material.icons.sharp.DeviceThermostat
import androidx.compose.material.icons.sharp.DirectionsCar
import androidx.compose.material.icons.sharp.Explore
import androidx.compose.material.icons.sharp.Handyman
import androidx.compose.material.icons.sharp.LocationOn
import androidx.compose.material.icons.sharp.MenuBook
import androidx.compose.material.icons.sharp.PhoneInTalk
import androidx.compose.material.icons.sharp.Settings
import androidx.compose.material.icons.sharp.TimeToLeave
import androidx.compose.material.icons.sharp.TireRepair
import androidx.compose.material.icons.sharp.Tune
import androidx.compose.material.icons.twotone.AutoStories
import androidx.compose.material.icons.twotone.Build
import androidx.compose.material.icons.twotone.Call
import androidx.compose.material.icons.twotone.DashboardCustomize
import androidx.compose.material.icons.twotone.DeviceThermostat
import androidx.compose.material.icons.twotone.DirectionsCar
import androidx.compose.material.icons.twotone.Engineering
import androidx.compose.material.icons.twotone.GridView
import androidx.compose.material.icons.twotone.Handyman
import androidx.compose.material.icons.twotone.LibraryBooks
import androidx.compose.material.icons.twotone.Map
import androidx.compose.material.icons.twotone.MenuBook
import androidx.compose.material.icons.twotone.Navigation
import androidx.compose.material.icons.twotone.Palette
import androidx.compose.material.icons.twotone.PhoneInTalk
import androidx.compose.material.icons.twotone.PinDrop
import androidx.compose.material.icons.twotone.RingVolume
import androidx.compose.material.icons.twotone.Settings
import androidx.compose.material.icons.twotone.TimeToLeave
import androidx.compose.material.icons.twotone.TireRepair
import androidx.compose.material.icons.twotone.Tune
import androidx.compose.material.icons.twotone.ViewModule
import androidx.compose.material.icons.twotone.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class TabShapeMode(val labelAr: String) {
    LUXURY_SOFT("حواف ناعمة فاخرة"),
    ARMORED_CUT("زوايا مشطوفة 4x4"),
    FULL_CAPSULE("كبسولة بيضاوية"),
    LEAF_DIAGONAL("ورقة قطرية انسيابية"),
    REVERSE_WAVE("موجة هندسية عكسية"),
    STEALTH_SLASH("قص هجومي مائل"),
    ULTRA_MINIMAL("مربع زجاجي نقي"),
    HEX_CHAMFER("ثماني تكنولوجي"),
    RACING_GT("سباق حاد مقصوص"),
    DOME_ARCH("قوس علوي أنيق"),
    OCEAN_BOAT("قوس سفلي بحري"),
    BUBBLE_PILL("فقاعة ناعمة مستديرة"),
    COSMIC_BEVEL("شطف فضائي مزدوج"),
    SPORT_CHASSIS("شاصي رياضي مدمج"),
    EXECUTIVE_TICKET("بطاقة تنفيذية مقصوصة");

    fun cardShape(compact: Boolean = false): CornerBasedShape = when (this) {
        LUXURY_SOFT -> RoundedCornerShape(if (compact) 10.dp else 15.dp)
        ARMORED_CUT -> CutCornerShape(if (compact) 7.dp else 11.dp)
        FULL_CAPSULE -> RoundedCornerShape(if (compact) 16.dp else 28.dp)
        LEAF_DIAGONAL -> RoundedCornerShape(
            topStart = if (compact) 14.dp else 22.dp,
            topEnd = if (compact) 4.dp else 6.dp,
            bottomEnd = if (compact) 14.dp else 22.dp,
            bottomStart = if (compact) 4.dp else 6.dp
        )
        REVERSE_WAVE -> RoundedCornerShape(
            topStart = if (compact) 4.dp else 6.dp,
            topEnd = if (compact) 14.dp else 22.dp,
            bottomEnd = if (compact) 4.dp else 6.dp,
            bottomStart = if (compact) 14.dp else 22.dp
        )
        STEALTH_SLASH -> CutCornerShape(
            topStart = 2.dp,
            topEnd = if (compact) 9.dp else 15.dp,
            bottomEnd = 2.dp,
            bottomStart = if (compact) 9.dp else 15.dp
        )
        ULTRA_MINIMAL -> RoundedCornerShape(if (compact) 6.dp else 8.dp)
        HEX_CHAMFER -> CutCornerShape(
            topStart = if (compact) 8.dp else 13.dp,
            topEnd = if (compact) 8.dp else 13.dp,
            bottomEnd = if (compact) 4.dp else 6.dp,
            bottomStart = if (compact) 4.dp else 6.dp
        )
        RACING_GT -> CutCornerShape(
            topStart = if (compact) 8.dp else 14.dp,
            topEnd = 2.dp,
            bottomEnd = if (compact) 8.dp else 14.dp,
            bottomStart = 2.dp
        )
        DOME_ARCH -> RoundedCornerShape(
            topStart = if (compact) 14.dp else 24.dp,
            topEnd = if (compact) 14.dp else 24.dp,
            bottomEnd = if (compact) 5.dp else 7.dp,
            bottomStart = if (compact) 5.dp else 7.dp
        )
        OCEAN_BOAT -> RoundedCornerShape(
            topStart = if (compact) 5.dp else 7.dp,
            topEnd = if (compact) 5.dp else 7.dp,
            bottomEnd = if (compact) 14.dp else 24.dp,
            bottomStart = if (compact) 14.dp else 24.dp
        )
        BUBBLE_PILL -> RoundedCornerShape(if (compact) 15.dp else 23.dp)
        COSMIC_BEVEL -> CutCornerShape(
            topStart = if (compact) 5.dp else 8.dp,
            topEnd = if (compact) 10.dp else 16.dp,
            bottomEnd = if (compact) 5.dp else 8.dp,
            bottomStart = if (compact) 10.dp else 16.dp
        )
        SPORT_CHASSIS -> RoundedCornerShape(
            topStart = if (compact) 3.dp else 4.dp,
            topEnd = if (compact) 12.dp else 18.dp,
            bottomEnd = if (compact) 12.dp else 18.dp,
            bottomStart = if (compact) 3.dp else 4.dp
        )
        EXECUTIVE_TICKET -> CutCornerShape(
            topStart = if (compact) 9.dp else 14.dp,
            topEnd = if (compact) 3.dp else 4.dp,
            bottomEnd = if (compact) 9.dp else 14.dp,
            bottomStart = if (compact) 3.dp else 4.dp
        )
    }
}

enum class IconBadgeMode {
    PLAIN,
    CIRCLE_TINT,
    SOLID_PILL,
    HEX_CUT_BADGE,
    OUTLINE_RING,
    GRADIENT_ORB,
    ROUNDED_CHIP
}

enum class SurfaceDecoratorMode {
    TOP_NEON,
    BOTTOM_LASER,
    SIDE_STRIPE,
    DOUBLE_FRAME,
    DIAGONAL_SHEEN,
    MINIMAL_HAIRLINE
}

@Immutable
data class CockpitThemeIconSet(
    val apps: ImageVector,
    val navigation: ImageVector,
    val media: ImageVector,
    val maintenance: ImageVector,
    val vehicle: ImageVector,
    val customize: ImageVector,
    val phone: ImageVector,
    val layoutEditor: ImageVector,
    val engineTemp: ImageVector,
    val gearboxTemp: ImageVector,
    val tirePressure: ImageVector
)

enum class CockpitUiStylePreset(
    val id: String,
    val styleLabelAr: String,
    val shapeMode: TabShapeMode,
    val iconBadgeMode: IconBadgeMode,
    val surfaceDecoratorMode: SurfaceDecoratorMode,
    val borderWidthDp: Float,
    val iconSet: CockpitThemeIconSet
) {
    CLASSIC_GOLD_PILL(
        id = "classic_gold_pill",
        styleLabelAr = "أيقونات مملوءة • هالة دائرية ناعمة",
        shapeMode = TabShapeMode.LUXURY_SOFT,
        iconBadgeMode = IconBadgeMode.CIRCLE_TINT,
        surfaceDecoratorMode = SurfaceDecoratorMode.TOP_NEON,
        borderWidthDp = 1.1f,
        iconSet = CockpitThemeIconSet(
            apps = Icons.Rounded.Apps,
            navigation = Icons.Rounded.Map,
            media = Icons.Rounded.MenuBook,
            maintenance = Icons.Rounded.Build,
            vehicle = Icons.Rounded.DirectionsCar,
            customize = Icons.Rounded.Settings,
            phone = Icons.Rounded.Call,
            layoutEditor = Icons.Rounded.DashboardCustomize,
            engineTemp = Icons.Rounded.DeviceThermostat,
            gearboxTemp = Icons.Rounded.Settings,
            tirePressure = Icons.Rounded.TireRepair
        )
    ),
    SAFARI_ARMOR_4X4(
        id = "safari_armor_4x4",
        styleLabelAr = "تبويبات مشطوفة 4x4 • شارة سداسية صلبة",
        shapeMode = TabShapeMode.ARMORED_CUT,
        iconBadgeMode = IconBadgeMode.HEX_CUT_BADGE,
        surfaceDecoratorMode = SurfaceDecoratorMode.DOUBLE_FRAME,
        borderWidthDp = 1.5f,
        iconSet = CockpitThemeIconSet(
            apps = Icons.Rounded.Widgets,
            navigation = Icons.Rounded.Explore,
            media = Icons.Rounded.AutoStories,
            maintenance = Icons.Rounded.Handyman,
            vehicle = Icons.Rounded.TimeToLeave,
            customize = Icons.Rounded.Tune,
            phone = Icons.Rounded.PhoneInTalk,
            layoutEditor = Icons.Rounded.AutoAwesomeMosaic,
            engineTemp = Icons.Rounded.Thermostat,
            gearboxTemp = Icons.Rounded.Engineering,
            tirePressure = Icons.Rounded.Adjust
        )
    ),
    ROYAL_CAPSULE_SILK(
        id = "royal_capsule_silk",
        styleLabelAr = "كبسولة ملكية • أيقونات مفرغة راقية",
        shapeMode = TabShapeMode.FULL_CAPSULE,
        iconBadgeMode = IconBadgeMode.OUTLINE_RING,
        surfaceDecoratorMode = SurfaceDecoratorMode.DIAGONAL_SHEEN,
        borderWidthDp = 1.2f,
        iconSet = CockpitThemeIconSet(
            apps = Icons.Outlined.GridView,
            navigation = Icons.Outlined.NearMe,
            media = Icons.Outlined.MenuBook,
            maintenance = Icons.Outlined.BuildCircle,
            vehicle = Icons.Outlined.DirectionsCar,
            customize = Icons.Outlined.Palette,
            phone = Icons.Outlined.Call,
            layoutEditor = Icons.Outlined.DashboardCustomize,
            engineTemp = Icons.Outlined.DeviceThermostat,
            gearboxTemp = Icons.Outlined.Tune,
            tirePressure = Icons.Outlined.TireRepair
        )
    ),
    EMERALD_LEAF_FLOW(
        id = "emerald_leaf_flow",
        styleLabelAr = "تبويب ورقة انسيابية • أيقونات كبسولة مصمتة",
        shapeMode = TabShapeMode.LEAF_DIAGONAL,
        iconBadgeMode = IconBadgeMode.SOLID_PILL,
        surfaceDecoratorMode = SurfaceDecoratorMode.SIDE_STRIPE,
        borderWidthDp = 1.1f,
        iconSet = CockpitThemeIconSet(
            apps = Icons.Rounded.ViewModule,
            navigation = Icons.Rounded.Navigation,
            media = Icons.Rounded.LibraryBooks,
            maintenance = Icons.Rounded.Engineering,
            vehicle = Icons.Rounded.DirectionsCarFilled,
            customize = Icons.Rounded.DisplaySettings,
            phone = Icons.Rounded.RingVolume,
            layoutEditor = Icons.Rounded.Dashboard,
            engineTemp = Icons.Rounded.DeviceThermostat,
            gearboxTemp = Icons.Rounded.BuildCircle,
            tirePressure = Icons.Rounded.TireRepair
        )
    ),
    AVIATION_STEALTH_HUD(
        id = "aviation_stealth_hud",
        styleLabelAr = "قص طيران HUD حاد • أيقونات Sharp هندسية",
        shapeMode = TabShapeMode.STEALTH_SLASH,
        iconBadgeMode = IconBadgeMode.PLAIN,
        surfaceDecoratorMode = SurfaceDecoratorMode.BOTTOM_LASER,
        borderWidthDp = 1.4f,
        iconSet = CockpitThemeIconSet(
            apps = Icons.Sharp.Apps,
            navigation = Icons.Sharp.LocationOn,
            media = Icons.Sharp.AutoStories,
            maintenance = Icons.Sharp.Build,
            vehicle = Icons.Sharp.DirectionsCar,
            customize = Icons.Sharp.Settings,
            phone = Icons.Sharp.Call,
            layoutEditor = Icons.Sharp.DashboardCustomize,
            engineTemp = Icons.Sharp.DeviceThermostat,
            gearboxTemp = Icons.Sharp.Tune,
            tirePressure = Icons.Sharp.TireRepair
        )
    ),
    SPORT_DUOTONE_GRID(
        id = "sport_duotone_grid",
        styleLabelAr = "موجة عكسية • أيقونات ثنائية اللون داخل مربع",
        shapeMode = TabShapeMode.REVERSE_WAVE,
        iconBadgeMode = IconBadgeMode.ROUNDED_CHIP,
        surfaceDecoratorMode = SurfaceDecoratorMode.TOP_NEON,
        borderWidthDp = 1.2f,
        iconSet = CockpitThemeIconSet(
            apps = Icons.TwoTone.Widgets,
            navigation = Icons.TwoTone.Map,
            media = Icons.TwoTone.MenuBook,
            maintenance = Icons.TwoTone.Handyman,
            vehicle = Icons.TwoTone.TimeToLeave,
            customize = Icons.TwoTone.Tune,
            phone = Icons.TwoTone.PhoneInTalk,
            layoutEditor = Icons.TwoTone.DashboardCustomize,
            engineTemp = Icons.TwoTone.DeviceThermostat,
            gearboxTemp = Icons.TwoTone.Engineering,
            tirePressure = Icons.TwoTone.TireRepair
        )
    ),
    TURBINE_COBALT_ORB(
        id = "turbine_cobalt_orb",
        styleLabelAr = "شاصي رياضي مدمج • كرة نيون مضيئة للأيقونات",
        shapeMode = TabShapeMode.SPORT_CHASSIS,
        iconBadgeMode = IconBadgeMode.GRADIENT_ORB,
        surfaceDecoratorMode = SurfaceDecoratorMode.BOTTOM_LASER,
        borderWidthDp = 1.4f,
        iconSet = CockpitThemeIconSet(
            apps = Icons.Rounded.Dashboard,
            navigation = Icons.Rounded.AssistantDirection,
            media = Icons.Rounded.GraphicEq,
            maintenance = Icons.Rounded.HomeRepairService,
            vehicle = Icons.Rounded.Speed,
            customize = Icons.Rounded.AutoAwesome,
            phone = Icons.Rounded.ContactPhone,
            layoutEditor = Icons.Rounded.SpaceDashboard,
            engineTemp = Icons.Rounded.Thermostat,
            gearboxTemp = Icons.Rounded.Speed,
            tirePressure = Icons.Rounded.TireRepair
        )
    ),
    VECTOR_HEX_CRYSTAL(
        id = "vector_hex_crystal",
        styleLabelAr = "سداسي مشطوف • أيقونات Outlined زجاجية نقية",
        shapeMode = TabShapeMode.HEX_CHAMFER,
        iconBadgeMode = IconBadgeMode.HEX_CUT_BADGE,
        surfaceDecoratorMode = SurfaceDecoratorMode.MINIMAL_HAIRLINE,
        borderWidthDp = 1.0f,
        iconSet = CockpitThemeIconSet(
            apps = Icons.Outlined.ViewCompact,
            navigation = Icons.Outlined.Explore,
            media = Icons.Outlined.AutoStories,
            maintenance = Icons.Outlined.Build,
            vehicle = Icons.Outlined.TimeToLeave,
            customize = Icons.Outlined.Tune,
            phone = Icons.Outlined.PhoneInTalk,
            layoutEditor = Icons.Outlined.DashboardCustomize,
            engineTemp = Icons.Outlined.DeviceThermostat,
            gearboxTemp = Icons.Outlined.Settings,
            tirePressure = Icons.Outlined.TireRepair
        )
    ),
    GT_RACING_BLADE(
        id = "gt_racing_blade",
        styleLabelAr = "نصل سباق GT مقصوص • أيقونات سباق بارزة",
        shapeMode = TabShapeMode.RACING_GT,
        iconBadgeMode = IconBadgeMode.SOLID_PILL,
        surfaceDecoratorMode = SurfaceDecoratorMode.DOUBLE_FRAME,
        borderWidthDp = 1.6f,
        iconSet = CockpitThemeIconSet(
            apps = Icons.Rounded.AutoAwesomeMosaic,
            navigation = Icons.Rounded.PinDrop,
            media = Icons.Rounded.Headphones,
            maintenance = Icons.Rounded.Construction,
            vehicle = Icons.Rounded.MinorCrash,
            customize = Icons.Rounded.Style,
            phone = Icons.Rounded.SettingsPhone,
            layoutEditor = Icons.Rounded.DashboardCustomize,
            engineTemp = Icons.Rounded.DeviceThermostat,
            gearboxTemp = Icons.Rounded.Speed,
            tirePressure = Icons.Rounded.Adjust
        )
    ),
    TITANIUM_MINIMAL_PRO(
        id = "titanium_minimal_pro",
        styleLabelAr = "حواف دقيقة • أيقونات ثنائية اللون مصقولة",
        shapeMode = TabShapeMode.ULTRA_MINIMAL,
        iconBadgeMode = IconBadgeMode.PLAIN,
        surfaceDecoratorMode = SurfaceDecoratorMode.MINIMAL_HAIRLINE,
        borderWidthDp = 0.9f,
        iconSet = CockpitThemeIconSet(
            apps = Icons.TwoTone.GridView,
            navigation = Icons.TwoTone.Navigation,
            media = Icons.TwoTone.LibraryBooks,
            maintenance = Icons.TwoTone.Build,
            vehicle = Icons.TwoTone.DirectionsCar,
            customize = Icons.TwoTone.Settings,
            phone = Icons.TwoTone.Call,
            layoutEditor = Icons.TwoTone.DashboardCustomize,
            engineTemp = Icons.TwoTone.DeviceThermostat,
            gearboxTemp = Icons.TwoTone.Settings,
            tirePressure = Icons.TwoTone.TireRepair
        )
    ),
    OCEAN_BOAT_GLOW(
        id = "ocean_boat_glow",
        styleLabelAr = "قوس بحري منحني • حلقة نيون مضيئة حول الأيقونة",
        shapeMode = TabShapeMode.OCEAN_BOAT,
        iconBadgeMode = IconBadgeMode.OUTLINE_RING,
        surfaceDecoratorMode = SurfaceDecoratorMode.BOTTOM_LASER,
        borderWidthDp = 1.3f,
        iconSet = CockpitThemeIconSet(
            apps = Icons.Rounded.SpaceDashboard,
            navigation = Icons.Rounded.SatelliteAlt,
            media = Icons.Rounded.Radio,
            maintenance = Icons.Rounded.Verified,
            vehicle = Icons.Rounded.ElectricCar,
            customize = Icons.Rounded.Layers,
            phone = Icons.Rounded.PermPhoneMsg,
            layoutEditor = Icons.Rounded.Widgets,
            engineTemp = Icons.Rounded.Thermostat,
            gearboxTemp = Icons.Rounded.Tune,
            tirePressure = Icons.Rounded.TireRepair
        )
    ),
    RETRO_ARCH_BRASS(
        id = "retro_arch_brass",
        styleLabelAr = "قوس علوي كلاسيكي • أيقونات Sharp حادة",
        shapeMode = TabShapeMode.DOME_ARCH,
        iconBadgeMode = IconBadgeMode.ROUNDED_CHIP,
        surfaceDecoratorMode = SurfaceDecoratorMode.SIDE_STRIPE,
        borderWidthDp = 1.3f,
        iconSet = CockpitThemeIconSet(
            apps = Icons.Sharp.Dashboard,
            navigation = Icons.Sharp.Explore,
            media = Icons.Sharp.MenuBook,
            maintenance = Icons.Sharp.Handyman,
            vehicle = Icons.Sharp.TimeToLeave,
            customize = Icons.Sharp.Tune,
            phone = Icons.Sharp.PhoneInTalk,
            layoutEditor = Icons.Sharp.DashboardCustomize,
            engineTemp = Icons.Sharp.DeviceThermostat,
            gearboxTemp = Icons.Sharp.Settings,
            tirePressure = Icons.Sharp.TireRepair
        )
    ),
    COSMIC_BEVEL_PRISM(
        id = "cosmic_bevel_prism",
        styleLabelAr = "شطف فضائي مزدوج • كرة إضاءة وأيقونات ثنائية",
        shapeMode = TabShapeMode.COSMIC_BEVEL,
        iconBadgeMode = IconBadgeMode.GRADIENT_ORB,
        surfaceDecoratorMode = SurfaceDecoratorMode.DIAGONAL_SHEEN,
        borderWidthDp = 1.3f,
        iconSet = CockpitThemeIconSet(
            apps = Icons.TwoTone.ViewModule,
            navigation = Icons.TwoTone.PinDrop,
            media = Icons.TwoTone.AutoStories,
            maintenance = Icons.TwoTone.Engineering,
            vehicle = Icons.TwoTone.DirectionsCar,
            customize = Icons.TwoTone.Palette,
            phone = Icons.TwoTone.RingVolume,
            layoutEditor = Icons.TwoTone.DashboardCustomize,
            engineTemp = Icons.TwoTone.DeviceThermostat,
            gearboxTemp = Icons.TwoTone.Tune,
            tirePressure = Icons.TwoTone.TireRepair
        )
    ),
    AURORA_BUBBLE_FRESH(
        id = "aurora_bubble_fresh",
        styleLabelAr = "فقاعة ناعمة عصرية • أيقونات Outlined خفيفة",
        shapeMode = TabShapeMode.BUBBLE_PILL,
        iconBadgeMode = IconBadgeMode.CIRCLE_TINT,
        surfaceDecoratorMode = SurfaceDecoratorMode.TOP_NEON,
        borderWidthDp = 1.0f,
        iconSet = CockpitThemeIconSet(
            apps = Icons.Outlined.Apps,
            navigation = Icons.Outlined.Map,
            media = Icons.Outlined.LibraryBooks,
            maintenance = Icons.Outlined.Handyman,
            vehicle = Icons.Outlined.DirectionsCar,
            customize = Icons.Outlined.Settings,
            phone = Icons.Outlined.ContactPhone,
            layoutEditor = Icons.Outlined.DashboardCustomize,
            engineTemp = Icons.Outlined.DeviceThermostat,
            gearboxTemp = Icons.Outlined.Tune,
            tirePressure = Icons.Outlined.TireRepair
        )
    ),
    EXECUTIVE_TICKET_ELITE(
        id = "executive_ticket_elite",
        styleLabelAr = "بطاقة تنفيذية فاخرة • شارة حصرية وأيقونات فخمة",
        shapeMode = TabShapeMode.EXECUTIVE_TICKET,
        iconBadgeMode = IconBadgeMode.ROUNDED_CHIP,
        surfaceDecoratorMode = SurfaceDecoratorMode.DOUBLE_FRAME,
        borderWidthDp = 1.4f,
        iconSet = CockpitThemeIconSet(
            apps = Icons.Rounded.Widgets,
            navigation = Icons.Rounded.MyLocation,
            media = Icons.Rounded.ImportContacts,
            maintenance = Icons.Rounded.BuildCircle,
            vehicle = Icons.Rounded.Garage,
            customize = Icons.Rounded.ColorLens,
            phone = Icons.Rounded.Phone,
            layoutEditor = Icons.Rounded.AutoAwesomeMosaic,
            engineTemp = Icons.Rounded.DeviceThermostat,
            gearboxTemp = Icons.Rounded.Settings,
            tirePressure = Icons.Rounded.TireRepair
        )
    );

    fun cardShape(compact: Boolean = false): CornerBasedShape = shapeMode.cardShape(compact)

    companion object {
        fun fromId(id: String): CockpitUiStylePreset =
            entries.firstOrNull { it.id == id } ?: CLASSIC_GOLD_PILL
    }
}

fun Modifier.themeSurfaceDecorator(
    mode: SurfaceDecoratorMode,
    highlightColor: Color,
    isActive: Boolean = false
): Modifier = composed {
    drawBehind {
        val alphaBoost = if (isActive) 0.96f else 0.56f
        when (mode) {
            SurfaceDecoratorMode.TOP_NEON -> {
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, highlightColor.copy(alpha = alphaBoost), Color.Transparent)
                    ),
                    start = Offset(0f, 1.5.dp.toPx()),
                    end = Offset(size.width, 1.5.dp.toPx()),
                    strokeWidth = if (isActive) 2.5.dp.toPx() else 1.8.dp.toPx()
                )
            }
            SurfaceDecoratorMode.BOTTOM_LASER -> {
                val y = size.height - 1.5.dp.toPx()
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, highlightColor.copy(alpha = alphaBoost), Color.Transparent)
                    ),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = if (isActive) 3.dp.toPx() else 2.2.dp.toPx()
                )
            }
            SurfaceDecoratorMode.SIDE_STRIPE -> {
                val x = size.width - 2.5.dp.toPx()
                drawLine(
                    color = highlightColor.copy(alpha = alphaBoost),
                    start = Offset(x, size.height * 0.16f),
                    end = Offset(x, size.height * 0.84f),
                    strokeWidth = 3.2.dp.toPx()
                )
            }
            SurfaceDecoratorMode.DOUBLE_FRAME -> {
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(highlightColor.copy(alpha = 0.2f), highlightColor.copy(alpha = alphaBoost), highlightColor.copy(alpha = 0.2f))
                    ),
                    start = Offset(0f, 1.dp.toPx()),
                    end = Offset(size.width, 1.dp.toPx()),
                    strokeWidth = 2.dp.toPx()
                )
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(highlightColor.copy(alpha = 0.2f), highlightColor.copy(alpha = alphaBoost), highlightColor.copy(alpha = 0.2f))
                    ),
                    start = Offset(0f, size.height - 1.dp.toPx()),
                    end = Offset(size.width, size.height - 1.dp.toPx()),
                    strokeWidth = 2.dp.toPx()
                )
            }
            SurfaceDecoratorMode.DIAGONAL_SHEEN -> {
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, highlightColor.copy(alpha = alphaBoost * 0.6f), Color.Transparent)
                    ),
                    start = Offset(0f, size.height * 0.25f),
                    end = Offset(size.width, 0f),
                    strokeWidth = 2.dp.toPx()
                )
            }
            SurfaceDecoratorMode.MINIMAL_HAIRLINE -> {
                if (isActive) {
                    drawLine(
                        color = highlightColor.copy(alpha = 0.85f),
                        start = Offset(size.width * 0.28f, size.height - 1.5.dp.toPx()),
                        end = Offset(size.width * 0.72f, size.height - 1.5.dp.toPx()),
                        strokeWidth = 2.dp.toPx()
                    )
                }
            }
        }
    }
}

@Composable
fun ThemeDecoratedIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    tint: Color,
    badgeMode: IconBadgeMode,
    iconSize: Dp = 20.dp,
    containerSize: Dp = 30.dp,
    modifier: Modifier = Modifier
) {
    when (badgeMode) {
        IconBadgeMode.PLAIN -> {
            Icon(
                imageVector = imageVector,
                contentDescription = contentDescription,
                tint = tint,
                modifier = modifier.size(iconSize)
            )
        }
        IconBadgeMode.CIRCLE_TINT -> {
            Box(
                modifier = modifier
                    .size(containerSize)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = imageVector,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.size((iconSize.value * 0.86f).dp)
                )
            }
        }
        IconBadgeMode.SOLID_PILL -> {
            Box(
                modifier = modifier
                    .size(containerSize)
                    .clip(CircleShape)
                    .background(tint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = imageVector,
                    contentDescription = contentDescription,
                    tint = ObsidianBlack,
                    modifier = Modifier.size((iconSize.value * 0.84f).dp)
                )
            }
        }
        IconBadgeMode.HEX_CUT_BADGE -> {
            Surface(
                modifier = modifier.size(containerSize),
                shape = CutCornerShape(6.dp),
                color = tint.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, tint.copy(alpha = 0.75f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = imageVector,
                        contentDescription = contentDescription,
                        tint = tint,
                        modifier = Modifier.size((iconSize.value * 0.82f).dp)
                    )
                }
            }
        }
        IconBadgeMode.OUTLINE_RING -> {
            Surface(
                modifier = modifier.size(containerSize),
                shape = CircleShape,
                color = Color.Transparent,
                border = BorderStroke(1.3.dp, tint.copy(alpha = 0.85f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = imageVector,
                        contentDescription = contentDescription,
                        tint = tint,
                        modifier = Modifier.size((iconSize.value * 0.82f).dp)
                    )
                }
            }
        }
        IconBadgeMode.GRADIENT_ORB -> {
            Box(
                modifier = modifier
                    .size(containerSize)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(tint.copy(alpha = 0.42f), tint.copy(alpha = 0.08f))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = imageVector,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.size((iconSize.value * 0.88f).dp)
                )
            }
        }
        IconBadgeMode.ROUNDED_CHIP -> {
            Surface(
                modifier = modifier.size(containerSize),
                shape = RoundedCornerShape(8.dp),
                color = tint.copy(alpha = 0.15f),
                border = BorderStroke(0.9.dp, tint.copy(alpha = 0.55f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = imageVector,
                        contentDescription = contentDescription,
                        tint = tint,
                        modifier = Modifier.size((iconSize.value * 0.84f).dp)
                    )
                }
            }
        }
    }
}
