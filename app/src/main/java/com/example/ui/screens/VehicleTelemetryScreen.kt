package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.preferences.SpeedometerSize
import com.example.data.preferences.SpeedometerStyle
import com.example.ui.CockpitUiState
import com.example.ui.components.SpeedometerCard
import com.example.ui.components.ThermalGaugesCard
import com.example.ui.components.TpmsCard

@Composable
fun VehicleTelemetryScreen(
    state: CockpitUiState,
    isWide: Boolean,
    onSelectSpeedometerStyle: (SpeedometerStyle) -> Unit,
    onSelectSpeedometerSize: (SpeedometerSize) -> Unit,
    onToggleTireTest: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (isWide) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .testTag("vehicle_telemetry_screen"),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SpeedometerCard(
                speedKmh = state.telemetry.speedKmh,
                rpm = state.telemetry.rpm,
                speedLimitKmh = state.settings.speedLimitKmh,
                odometerKm = state.settings.odometerKm,
                tripKm = state.settings.tripKm,
                compassBearingDeg = state.telemetry.compassBearingDeg,
                style = state.settings.speedometerStyle,
                size = state.settings.speedometerSize,
                onSelectStyle = onSelectSpeedometerStyle,
                onSelectSize = onSelectSpeedometerSize,
                modifier = Modifier.weight(1f)
            )
            Column(
                modifier = Modifier.weight(1.1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ThermalGaugesCard(
                    engineTempC = state.telemetry.engineTempC,
                    gearboxTempC = state.telemetry.gearboxTempC,
                    batteryVolts = state.telemetry.batteryVolts,
                    fuelPercent = state.telemetry.fuelPercent
                )
                TpmsCard(
                    telemetry = state.telemetry,
                    unit = state.settings.tirePressureUnit,
                    onToggleTireTest = onToggleTireTest
                )
            }
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .testTag("vehicle_telemetry_screen"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SpeedometerCard(
                speedKmh = state.telemetry.speedKmh,
                rpm = state.telemetry.rpm,
                speedLimitKmh = state.settings.speedLimitKmh,
                odometerKm = state.settings.odometerKm,
                tripKm = state.settings.tripKm,
                compassBearingDeg = state.telemetry.compassBearingDeg,
                style = state.settings.speedometerStyle,
                size = state.settings.speedometerSize,
                onSelectStyle = onSelectSpeedometerStyle,
                onSelectSize = onSelectSpeedometerSize
            )
            ThermalGaugesCard(
                engineTempC = state.telemetry.engineTempC,
                gearboxTempC = state.telemetry.gearboxTempC,
                batteryVolts = state.telemetry.batteryVolts,
                fuelPercent = state.telemetry.fuelPercent
            )
            TpmsCard(
                telemetry = state.telemetry,
                unit = state.settings.tirePressureUnit,
                onToggleTireTest = onToggleTireTest
            )
        }
    }
}
