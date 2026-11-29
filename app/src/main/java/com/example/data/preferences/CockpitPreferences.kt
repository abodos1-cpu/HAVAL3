package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.CockpitAccentTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.cockpitDataStore by preferencesDataStore(name = "haval_h9_prefs")

enum class SpeedometerStyle(val id: String, val titleAr: String, val subtitleAr: String) {
    CLASSIC_ANALOG("classic_analog", "كلاسيكي بعقرب", "عداد دائري تقليدي مع RPM"),
    DIGITAL_SPORT("digital_sport", "رقمي رياضي", "قوس مضيء وأرقام عريضة"),
    MINIMAL_HUD("minimal_hud", "بسيط مريح للعين", "عرض ليلي هادئ بدون تشتيت");

    companion object {
        fun fromId(id: String): SpeedometerStyle =
            entries.firstOrNull { it.id == id } ?: CLASSIC_ANALOG
    }
}

enum class TirePressureUnit(val id: String, val label: String) {
    PSI("PSI", "PSI"),
    BAR("BAR", "BAR");

    companion object {
        fun fromId(id: String): TirePressureUnit =
            entries.firstOrNull { it.id == id } ?: PSI
    }
}

data class CockpitSettings(
    val odometerKm: Double = 42_500.0,
    val tripKm: Double = 148.4,
    val accentTheme: CockpitAccentTheme = CockpitAccentTheme.CYAN_CARBON,
    val speedometerStyle: SpeedometerStyle = SpeedometerStyle.CLASSIC_ANALOG,
    val eyeComfortLevel: Float = 0.08f,
    val selectedCityId: String = "riyadh",
    val tirePressureUnit: TirePressureUnit = TirePressureUnit.PSI,
    val speedLimitKmh: Int = 60
)

class CockpitPreferencesRepository(private val context: Context) {
    private object Keys {
        val ODOMETER_KM = doublePreferencesKey("odometer_km")
        val TRIP_KM = doublePreferencesKey("trip_km")
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val SPEEDOMETER_STYLE = stringPreferencesKey("speedometer_style")
        val EYE_COMFORT_LEVEL = floatPreferencesKey("eye_comfort_level")
        val SELECTED_CITY_ID = stringPreferencesKey("selected_city_id")
        val TIRE_PRESSURE_UNIT = stringPreferencesKey("tire_pressure_unit")
        val SPEED_LIMIT_KMH = intPreferencesKey("speed_limit_kmh")
    }

    val settingsFlow: Flow<CockpitSettings> = context.cockpitDataStore.data.map { prefs ->
        CockpitSettings(
            odometerKm = prefs[Keys.ODOMETER_KM] ?: 42_500.0,
            tripKm = prefs[Keys.TRIP_KM] ?: 148.4,
            accentTheme = CockpitAccentTheme.fromId(prefs[Keys.ACCENT_THEME] ?: CockpitAccentTheme.CYAN_CARBON.id),
            speedometerStyle = SpeedometerStyle.fromId(prefs[Keys.SPEEDOMETER_STYLE] ?: SpeedometerStyle.CLASSIC_ANALOG.id),
            eyeComfortLevel = prefs[Keys.EYE_COMFORT_LEVEL] ?: 0.08f,
            selectedCityId = prefs[Keys.SELECTED_CITY_ID] ?: "riyadh",
            tirePressureUnit = TirePressureUnit.fromId(prefs[Keys.TIRE_PRESSURE_UNIT] ?: TirePressureUnit.PSI.id),
            speedLimitKmh = prefs[Keys.SPEED_LIMIT_KMH] ?: 60
        )
    }

    suspend fun setOdometerKm(value: Double) {
        context.cockpitDataStore.edit { prefs ->
            prefs[Keys.ODOMETER_KM] = value.coerceAtLeast(0.0)
        }
    }

    suspend fun addDistanceKm(deltaKm: Double) {
        if (deltaKm <= 0.0) return
        context.cockpitDataStore.edit { prefs ->
            val currentOdo = prefs[Keys.ODOMETER_KM] ?: 42_500.0
            val currentTrip = prefs[Keys.TRIP_KM] ?: 148.4
            prefs[Keys.ODOMETER_KM] = currentOdo + deltaKm
            prefs[Keys.TRIP_KM] = currentTrip + deltaKm
        }
    }

    suspend fun resetTrip() {
        context.cockpitDataStore.edit { prefs ->
            prefs[Keys.TRIP_KM] = 0.0
        }
    }

    suspend fun setAccentTheme(theme: CockpitAccentTheme) {
        context.cockpitDataStore.edit { prefs ->
            prefs[Keys.ACCENT_THEME] = theme.id
        }
    }

    suspend fun setSpeedometerStyle(style: SpeedometerStyle) {
        context.cockpitDataStore.edit { prefs ->
            prefs[Keys.SPEEDOMETER_STYLE] = style.id
        }
    }

    suspend fun setEyeComfortLevel(level: Float) {
        context.cockpitDataStore.edit { prefs ->
            prefs[Keys.EYE_COMFORT_LEVEL] = level.coerceIn(0f, 0.5f)
        }
    }

    suspend fun setSelectedCityId(cityId: String) {
        context.cockpitDataStore.edit { prefs ->
            prefs[Keys.SELECTED_CITY_ID] = cityId
        }
    }

    suspend fun setTirePressureUnit(unit: TirePressureUnit) {
        context.cockpitDataStore.edit { prefs ->
            prefs[Keys.TIRE_PRESSURE_UNIT] = unit.id
        }
    }

    suspend fun setSpeedLimitKmh(limit: Int) {
        context.cockpitDataStore.edit { prefs ->
            prefs[Keys.SPEED_LIMIT_KMH] = limit.coerceIn(40, 200)
        }
    }
}
