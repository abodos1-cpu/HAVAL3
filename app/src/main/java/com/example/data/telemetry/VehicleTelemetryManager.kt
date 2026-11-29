package com.example.data.telemetry

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.sin

enum class DriveGear(val symbol: String, val labelAr: String) {
    PARK("P", "توقف"),
    REVERSE("R", "رجوع"),
    NEUTRAL("N", "حياد"),
    DRIVE("D", "قيادة"),
    FOUR_HIGH("4H", "دفع رباعي"),
    FOUR_LOW("4L", "دبل ثقيل")
}

data class TireInfo(
    val id: String,
    val labelAr: String,
    val pressurePsi: Int,
    val tempC: Int
) {
    val isLow: Boolean get() = pressurePsi < 30
    val isHigh: Boolean get() = pressurePsi > 40
    val isWarning: Boolean get() = isLow || isHigh
}

data class VehicleTelemetryState(
    val speedKmh: Int = 0,
    val rpm: Int = 750,
    val engineTempC: Int = 88,
    val gearboxTempC: Int = 78,
    val gear: DriveGear = DriveGear.PARK,
    val batteryVolts: Float = 14.1f,
    val fuelPercent: Int = 74,
    val compassBearingDeg: Float = 28f,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val hasGpsLock: Boolean = false,
    val isDemoSimulationActive: Boolean = false,
    val frontLeftTire: TireInfo = TireInfo("FL", "أمامي يسار", 35, 33),
    val frontRightTire: TireInfo = TireInfo("FR", "أمامي يمين", 35, 34),
    val rearLeftTire: TireInfo = TireInfo("RL", "خلفي يسار", 34, 32),
    val rearRightTire: TireInfo = TireInfo("RR", "خلفي يمين", 34, 32),
    val spareTirePsi: Int = 36
)

class VehicleTelemetryManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onDistanceTraveledKm: (Double) -> Unit
) {
    private val _state = MutableStateFlow(VehicleTelemetryState())
    val state: StateFlow<VehicleTelemetryState> = _state.asStateFlow()

    private var locationManager: LocationManager? = null
    private var lastLocation: Location? = null
    private var demoJob: Job? = null

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            val prev = lastLocation
            if (prev != null && location.accuracy <= 60f) {
                val meters = prev.distanceTo(location)
                if (meters in 3.0f..2500.0f) {
                    onDistanceTraveledKm(meters / 1000.0)
                }
            }
            lastLocation = location

            val gpsSpeedKmh = if (location.hasSpeed()) (location.speed * 3.6f).roundToInt() else 0
            val bearing = if (location.hasBearing()) location.bearing else _state.value.compassBearingDeg

            _state.update { current ->
                if (current.isDemoSimulationActive) {
                    current.copy(
                        latitude = location.latitude,
                        longitude = location.longitude,
                        hasGpsLock = true
                    )
                } else {
                    val computedRpm = if (gpsSpeedKmh <= 2) 750 else (1100 + gpsSpeedKmh * 28).coerceAtMost(5800)
                    val autoGear = if (gpsSpeedKmh > 2 && current.gear == DriveGear.PARK) DriveGear.DRIVE else current.gear
                    current.copy(
                        speedKmh = gpsSpeedKmh,
                        rpm = computedRpm,
                        gear = autoGear,
                        compassBearingDeg = bearing,
                        latitude = location.latitude,
                        longitude = location.longitude,
                        hasGpsLock = true
                    )
                }
            }
        }

        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
        @Deprecated("Deprecated in Android Q")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }

    @SuppressLint("MissingPermission")
    fun startGpsUpdates() {
        try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return
            locationManager = lm
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    1500L,
                    2f,
                    locationListener,
                    Looper.getMainLooper()
                )
            }
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    5000L,
                    10f,
                    locationListener,
                    Looper.getMainLooper()
                )
            }
        } catch (_: SecurityException) {
            // Permission not granted yet
        } catch (_: Exception) {
        }
    }

    fun selectGear(gear: DriveGear) {
        _state.update { it.copy(gear = gear) }
    }

    fun toggleDemoSimulation() {
        val next = !_state.value.isDemoSimulationActive
        if (next) {
            startDemoSimulation()
        } else {
            stopDemoSimulation()
        }
    }

    fun toggleLowTirePressureDemo() {
        _state.update { current ->
            val targetPsi = if (current.rearRightTire.pressurePsi < 30) 34 else 26
            current.copy(
                rearRightTire = current.rearRightTire.copy(
                    pressurePsi = targetPsi,
                    tempC = if (targetPsi < 30) 41 else 32
                )
            )
        }
    }

    private fun startDemoSimulation() {
        demoJob?.cancel()
        _state.update {
            it.copy(
                isDemoSimulationActive = true,
                gear = DriveGear.DRIVE
            )
        }
        demoJob = scope.launch {
            var tick = 0
            while (isActive && _state.value.isDemoSimulationActive) {
                val phase = tick * 0.14
                val speed = (68.0 + 48.0 * sin(phase) + 12.0 * sin(phase * 0.45)).roundToInt().coerceIn(0, 168)
                val rpm = (950 + speed * 29 + (120 * sin(phase * 2.1)).roundToInt()).coerceIn(750, 5600)
                val engineTemp = (89 + (6.0 * sin(phase * 0.25)).roundToInt()).coerceIn(82, 104)
                val gearboxTemp = (78 + (8.0 * sin(phase * 0.2 + 0.8)).roundToInt()).coerceIn(70, 98)
                val bearing = ((_state.value.compassBearingDeg + 2.5f) % 360f)

                _state.update {
                    it.copy(
                        speedKmh = speed,
                        rpm = rpm,
                        engineTempC = engineTemp,
                        gearboxTempC = gearboxTemp,
                        compassBearingDeg = bearing
                    )
                }
                // Advance simulated trip/odometer proportionally every second
                if (tick % 2 == 0 && speed > 0) {
                    onDistanceTraveledKm(speed / 3600.0)
                }
                tick++
                delay(500L)
            }
        }
    }

    private fun stopDemoSimulation() {
        demoJob?.cancel()
        _state.update {
            it.copy(
                isDemoSimulationActive = false,
                speedKmh = 0,
                rpm = 750,
                engineTempC = 88,
                gearboxTempC = 78,
                gear = DriveGear.PARK
            )
        }
    }

    fun release() {
        demoJob?.cancel()
        try {
            locationManager?.removeUpdates(locationListener)
        } catch (_: Exception) {
        }
    }
}
