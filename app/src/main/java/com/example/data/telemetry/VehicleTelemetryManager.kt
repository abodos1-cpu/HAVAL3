package com.example.data.telemetry

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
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
    val compassBearingDeg: Float = 0f,
    val hasLiveCompassSensor: Boolean = false,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val hasGpsLock: Boolean = false,
    val isDemoSimulationActive: Boolean = false,
    val frontLeftTire: TireInfo = TireInfo("FL", "أمامي يسار", 35, 33),
    val frontRightTire: TireInfo = TireInfo("FR", "أمامي يمين", 35, 34),
    val rearLeftTire: TireInfo = TireInfo("RL", "خلفي يسار", 34, 32),
    val rearRightTire: TireInfo = TireInfo("RR", "خلفي يمين", 34, 32),
    val spareTirePsi: Int = 36,
    val currentStreetName: String? = null,
    val gpsRoadSpeedLimitKmh: Int? = null,
    val roadSpeedSourceAr: String = "يدوي",
    val showStreetEntryAlert: Boolean = false,
    val streetEntryEventId: Long = 0L,
    val isObdConnected: Boolean = false,
    val obdStatusLabelAr: String = "بدون قطعة (وضع قياسي)",
    val hasLiveEngineTemp: Boolean = false,
    val hasLiveGearboxTemp: Boolean = false,
    val hasLiveTpms: Boolean = false
)

fun compassDirectionAr(degrees: Float): String {
    val normalized = ((degrees % 360f) + 360f) % 360f
    return when {
        normalized < 22.5f || normalized >= 337.5f -> "شمال"
        normalized < 67.5f -> "شمال شرق"
        normalized < 112.5f -> "شرق"
        normalized < 157.5f -> "جنوب شرق"
        normalized < 202.5f -> "جنوب"
        normalized < 247.5f -> "جنوب غرب"
        normalized < 292.5f -> "غرب"
        else -> "شمال غرب"
    }
}

fun formatCoordinatesCompact(lat: Double?, lon: Double?): String {
    if (lat == null || lon == null) return "بانتظار GPS"
    val latDir = if (lat >= 0.0) "N" else "S"
    val lonDir = if (lon >= 0.0) "E" else "W"
    return "${String.format(java.util.Locale.US, "%.4f", abs(lat))}°$latDir, ${String.format(java.util.Locale.US, "%.4f", abs(lon))}°$lonDir"
}

class VehicleTelemetryManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onDistanceTraveledKm: (Double) -> Unit
) {
    private val _state = MutableStateFlow(VehicleTelemetryState())
    val state: StateFlow<VehicleTelemetryState> = _state.asStateFlow()

    private var locationManager: LocationManager? = null
    private var sensorManager: SensorManager? = null
    private var lastLocation: Location? = null
    private var lastGpsMoveMillis: Long = 0L
    private var demoJob: Job? = null
    private val roadSpeedService = RoadSpeedService(context)
    private var lastRoadLookupLat: Double? = null
    private var lastRoadLookupLon: Double? = null
    private var lastRoadLookupMillis: Long = 0L
    private var roadLookupJob: Job? = null
    private var streetAlertHideJob: Job? = null

    private val gravity = FloatArray(3)
    private val geomagnetic = FloatArray(3)
    private var hasGravity = false
    private var hasMagnetic = false
    private var smoothedAzimuth = 0f
    private var hasSmoothedAzimuth = false
    private var lastCompassUiEmitMillis = 0L

    private val compassSensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (_state.value.isDemoSimulationActive) return
            // While actively moving by GPS (<4s since last GPS bearing update), let GPS course lead compass heading
            val gpsLeading = (System.currentTimeMillis() - lastGpsMoveMillis) < 4000L && _state.value.speedKmh > 4
            if (gpsLeading) return

            var rawAzimuthDeg: Float? = null
            when (event.sensor.type) {
                Sensor.TYPE_ROTATION_VECTOR -> {
                    val rotationMatrix = FloatArray(9)
                    val orientation = FloatArray(3)
                    SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                    SensorManager.getOrientation(rotationMatrix, orientation)
                    val deg = Math.toDegrees(orientation[0].toDouble()).toFloat()
                    rawAzimuthDeg = ((deg % 360f) + 360f) % 360f
                }

                Sensor.TYPE_ACCELEROMETER -> {
                    val alpha = 0.2f
                    gravity[0] = alpha * event.values[0] + (1f - alpha) * gravity[0]
                    gravity[1] = alpha * event.values[1] + (1f - alpha) * gravity[1]
                    gravity[2] = alpha * event.values[2] + (1f - alpha) * gravity[2]
                    hasGravity = true
                    rawAzimuthDeg = computeFallbackAzimuth()
                }

                Sensor.TYPE_MAGNETIC_FIELD -> {
                    val alpha = 0.2f
                    geomagnetic[0] = alpha * event.values[0] + (1f - alpha) * geomagnetic[0]
                    geomagnetic[1] = alpha * event.values[1] + (1f - alpha) * geomagnetic[1]
                    geomagnetic[2] = alpha * event.values[2] + (1f - alpha) * geomagnetic[2]
                    hasMagnetic = true
                    rawAzimuthDeg = computeFallbackAzimuth()
                }
            }

            if (rawAzimuthDeg != null) {
                val filtered = smoothAngle(rawAzimuthDeg)
                val now = System.currentTimeMillis()
                val elapsed = now - lastCompassUiEmitMillis
                val changedEnough = abs(angleDelta(filtered, _state.value.compassBearingDeg)) >= 2.0f
                if (!_state.value.hasLiveCompassSensor || (changedEnough && elapsed >= 250L)) {
                    lastCompassUiEmitMillis = now
                    _state.update {
                        it.copy(
                            compassBearingDeg = filtered,
                            hasLiveCompassSensor = true
                        )
                    }
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    private fun computeFallbackAzimuth(): Float? {
        if (!hasGravity || !hasMagnetic) return null
        val r = FloatArray(9)
        val i = FloatArray(9)
        if (!SensorManager.getRotationMatrix(r, i, gravity, geomagnetic)) return null
        val orientation = FloatArray(3)
        SensorManager.getOrientation(r, orientation)
        val deg = Math.toDegrees(orientation[0].toDouble()).toFloat()
        return ((deg % 360f) + 360f) % 360f
    }

    private fun smoothAngle(target: Float): Float {
        if (!hasSmoothedAzimuth) {
            smoothedAzimuth = target
            hasSmoothedAzimuth = true
            return target
        }
        val delta = angleDelta(target, smoothedAzimuth)
        smoothedAzimuth = ((smoothedAzimuth + delta * 0.28f) % 360f + 360f) % 360f
        return smoothedAzimuth
    }

    private fun angleDelta(target: Float, current: Float): Float {
        var diff = (target - current) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return diff
    }

    private fun handleLocationUpdate(location: Location) {
        val prev = lastLocation
        val movedMeters = prev?.distanceTo(location) ?: 0f
        if (prev != null && location.accuracy <= 65f && movedMeters in 3.0f..2500.0f) {
            onDistanceTraveledKm(movedMeters / 1000.0)
        }

        val gpsSpeedKmh = if (location.hasSpeed()) (location.speed * 3.6f).roundToInt() else 0

        // Compute GPS movement bearing either from Location.bearing or vector between consecutive coordinates
        val movementBearing: Float? = when {
            location.hasBearing() && (!location.hasSpeed() || location.speed >= 0.8f) -> {
                ((location.bearing % 360f) + 360f) % 360f
            }
            prev != null && movedMeters >= 2.0f -> {
                ((prev.bearingTo(location) % 360f) + 360f) % 360f
            }
            else -> null
        }

        if (movementBearing != null) {
            lastGpsMoveMillis = System.currentTimeMillis()
        }

        lastLocation = location

        _state.update { current ->
            val updatedBearing = if (movementBearing != null && !current.isDemoSimulationActive) {
                smoothAngle(movementBearing)
            } else {
                current.compassBearingDeg
            }
            if (current.isDemoSimulationActive) {
                current.copy(
                    latitude = location.latitude,
                    longitude = location.longitude,
                    hasGpsLock = true
                )
            } else {
                val computedRpm = if (gpsSpeedKmh <= 2) 750 else (1100 + gpsSpeedKmh * 28).coerceAtMost(5800)
                current.copy(
                    speedKmh = if (current.isObdConnected) current.speedKmh else gpsSpeedKmh,
                    rpm = if (current.isObdConnected) current.rpm else computedRpm,
                    compassBearingDeg = updatedBearing,
                    hasLiveCompassSensor = current.hasLiveCompassSensor || movementBearing != null,
                    latitude = location.latitude,
                    longitude = location.longitude,
                    hasGpsLock = true
                )
            }
        }
        maybeRefreshRoadSpeedInfo(location.latitude, location.longitude)
    }

    fun applyObdSnapshot(snapshot: ObdLiveSnapshot) {
        _state.update { current ->
            if (current.isDemoSimulationActive) {
                return@update current.copy(
                    isObdConnected = snapshot.isConnected,
                    obdStatusLabelAr = if (snapshot.isConnected) {
                        "OBD مباشر • ${snapshot.connectedDeviceName ?: "متصل"}"
                    } else {
                        snapshot.lastErrorAr ?: snapshot.status.labelAr
                    }
                )
            }
            if (!snapshot.isConnected) {
                current.copy(
                    isObdConnected = false,
                    obdStatusLabelAr = snapshot.lastErrorAr ?: snapshot.status.labelAr,
                    hasLiveEngineTemp = false,
                    hasLiveGearboxTemp = false,
                    hasLiveTpms = false
                )
            } else {
                val tpms = snapshot.tpmsReading
                current.copy(
                    isObdConnected = true,
                    obdStatusLabelAr = "OBD مباشر • ${snapshot.connectedDeviceName ?: "كمبيوتر السيارة"}",
                    hasLiveEngineTemp = snapshot.hasFreshEngineTemp,
                    hasLiveGearboxTemp = snapshot.hasFreshGearboxTemp,
                    hasLiveTpms = snapshot.hasFreshTpms,
                    speedKmh = snapshot.speedKmh ?: current.speedKmh,
                    rpm = snapshot.rpm ?: current.rpm,
                    engineTempC = snapshot.engineTempC ?: current.engineTempC,
                    gearboxTempC = snapshot.gearboxTempC ?: current.gearboxTempC,
                    batteryVolts = snapshot.batteryVolts ?: current.batteryVolts,
                    fuelPercent = snapshot.fuelPercent ?: current.fuelPercent,
                    gear = if ((snapshot.speedKmh ?: current.speedKmh) > 1 && current.gear == DriveGear.PARK) {
                        DriveGear.DRIVE
                    } else {
                        current.gear
                    },
                    frontLeftTire = if (tpms != null) {
                        current.frontLeftTire.copy(pressurePsi = tpms.flPsi, tempC = tpms.flTempC)
                    } else current.frontLeftTire,
                    frontRightTire = if (tpms != null) {
                        current.frontRightTire.copy(pressurePsi = tpms.frPsi, tempC = tpms.frTempC)
                    } else current.frontRightTire,
                    rearLeftTire = if (tpms != null) {
                        current.rearLeftTire.copy(pressurePsi = tpms.rlPsi, tempC = tpms.rlTempC)
                    } else current.rearLeftTire,
                    rearRightTire = if (tpms != null) {
                        current.rearRightTire.copy(pressurePsi = tpms.rrPsi, tempC = tpms.rrTempC)
                    } else current.rearRightTire
                )
            }
        }
    }

    private fun maybeRefreshRoadSpeedInfo(lat: Double, lon: Double) {
        val now = System.currentTimeMillis()
        val prevLat = lastRoadLookupLat
        val prevLon = lastRoadLookupLon
        val distMeters = if (prevLat != null && prevLon != null) {
            val res = FloatArray(1)
            Location.distanceBetween(prevLat, prevLon, lat, lon, res)
            res[0]
        } else {
            Float.MAX_VALUE
        }
        val elapsed = now - lastRoadLookupMillis
        if (prevLat != null && distMeters < 35f && elapsed < 12_000L) return

        lastRoadLookupLat = lat
        lastRoadLookupLon = lon
        lastRoadLookupMillis = now

        roadLookupJob?.cancel()
        roadLookupJob = scope.launch(Dispatchers.IO) {
            val info = roadSpeedService.lookupRoadInfo(lat, lon) ?: return@launch
            val newStreet = info.streetName?.trim()?.takeIf { it.isNotEmpty() }
            val newLimit = info.speedLimitKmh
            val oldStreet = _state.value.currentStreetName?.trim()
            val enteredNewStreet = newStreet != null && !newStreet.equals(oldStreet, ignoreCase = true)

            _state.update { current ->
                current.copy(
                    currentStreetName = newStreet ?: current.currentStreetName,
                    gpsRoadSpeedLimitKmh = newLimit ?: current.gpsRoadSpeedLimitKmh,
                    roadSpeedSourceAr = info.sourceLabelAr,
                    showStreetEntryAlert = if (enteredNewStreet) true else current.showStreetEntryAlert,
                    streetEntryEventId = if (enteredNewStreet) current.streetEntryEventId + 1L else current.streetEntryEventId
                )
            }

            if (enteredNewStreet) {
                streetAlertHideJob?.cancel()
                streetAlertHideJob = scope.launch {
                    delay(30_000L)
                    _state.update { it.copy(showStreetEntryAlert = false) }
                }
            }
        }
    }

    fun dismissStreetEntryAlert() {
        streetAlertHideJob?.cancel()
        _state.update { it.copy(showStreetEntryAlert = false) }
    }

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            handleLocationUpdate(location)
        }

        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {
            val lm = locationManager
            val anyEnabled = lm != null && (
                lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                    lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
                )
            if (!anyEnabled) {
                _state.update { it.copy(hasGpsLock = false) }
            }
        }
        @Deprecated("Deprecated in Android Q")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }

    fun startCompassUpdates() {
        try {
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
            sensorManager = sm
            val rotVector = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            if (rotVector != null) {
                sm.registerListener(compassSensorListener, rotVector, SensorManager.SENSOR_DELAY_NORMAL)
            } else {
                val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
                val magnet = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
                if (accel != null && magnet != null) {
                    sm.registerListener(compassSensorListener, accel, SensorManager.SENSOR_DELAY_NORMAL)
                    sm.registerListener(compassSensorListener, magnet, SensorManager.SENSOR_DELAY_NORMAL)
                }
            }
        } catch (_: Exception) {
        }
    }

    @SuppressLint("MissingPermission")
    fun startGpsUpdates() {
        try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return
            locationManager = lm

            val lastKnown = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            if (lastKnown != null) {
                handleLocationUpdate(lastKnown)
            }

            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    1000L,
                    1.5f,
                    locationListener,
                    Looper.getMainLooper()
                )
            }
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    4000L,
                    5f,
                    locationListener,
                    Looper.getMainLooper()
                )
            }
        } catch (_: SecurityException) {
            _state.update { it.copy(hasGpsLock = false) }
        } catch (_: Exception) {
        }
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
            var simLat = _state.value.latitude ?: 24.7136
            var simLon = _state.value.longitude ?: 46.6753
            while (isActive && _state.value.isDemoSimulationActive) {
                val phase = tick * 0.14
                val speed = (68.0 + 48.0 * sin(phase) + 12.0 * sin(phase * 0.45)).roundToInt().coerceIn(0, 168)
                val rpm = (950 + speed * 29 + (120 * sin(phase * 2.1)).roundToInt()).coerceIn(750, 5600)
                val engineTemp = (89 + (6.0 * sin(phase * 0.25)).roundToInt()).coerceIn(82, 104)
                val gearboxTemp = (78 + (8.0 * sin(phase * 0.2 + 0.8)).roundToInt()).coerceIn(70, 98)
                val bearing = ((_state.value.compassBearingDeg + 3.0f) % 360f)

                val rad = Math.toRadians(bearing.toDouble())
                val stepDeg = (speed / 3600.0) * 0.0045
                simLat += cos(rad) * stepDeg
                simLon += sin(rad) * stepDeg

                _state.update { current ->
                    current.copy(
                        speedKmh = speed,
                        rpm = rpm,
                        engineTempC = engineTemp,
                        gearboxTempC = gearboxTemp,
                        compassBearingDeg = bearing,
                        latitude = if (current.hasGpsLock) current.latitude else simLat,
                        longitude = if (current.hasGpsLock) current.longitude else simLon
                    )
                }
                val activeLat = _state.value.latitude ?: simLat
                val activeLon = _state.value.longitude ?: simLon
                if (tick == 0 || tick % 10 == 0) {
                    maybeRefreshRoadSpeedInfo(activeLat, activeLon)
                }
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
        _state.update { current ->
            current.copy(
                isDemoSimulationActive = false,
                speedKmh = 0,
                rpm = 750,
                engineTempC = 88,
                gearboxTempC = 78,
                gear = DriveGear.PARK,
                latitude = if (current.hasGpsLock) current.latitude else null,
                longitude = if (current.hasGpsLock) current.longitude else null
            )
        }
    }

    fun release() {
        demoJob?.cancel()
        roadLookupJob?.cancel()
        streetAlertHideJob?.cancel()
        try {
            sensorManager?.unregisterListener(compassSensorListener)
        } catch (_: Exception) {
        }
        try {
            locationManager?.removeUpdates(locationListener)
        } catch (_: Exception) {
        }
    }
}
