package com.example

import com.example.data.local.MaintenanceItemEntity
import com.example.data.preferences.SpeedometerSize
import com.example.data.telemetry.compassDirectionAr
import com.example.data.telemetry.formatCoordinatesCompact
import com.example.ui.MaintenanceCardModel
import com.example.ui.MaintenanceStatusLevel
import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun maintenanceConsumptionAndResetCalculationIsAccurate() {
        val currentOdometer = 42_500.0
        val oilItem = MaintenanceItemEntity(
            id = "engine_oil",
            titleAr = "زيت المحرك والفلتر",
            subtitleAr = "5W-30 تخليقي بالكامل",
            intervalKm = 10_000,
            lastServiceKm = 36_000.0,
            lastServiceDateMillis = 0L,
            sortOrder = 1
        )

        val driven = (currentOdometer - oilItem.lastServiceKm).coerceAtLeast(0.0)
        val remaining = (oilItem.intervalKm - driven).coerceAtLeast(0.0)
        val consumedPct = ((driven / oilItem.intervalKm.toDouble()) * 100.0).toInt().coerceIn(0, 100)
        val remainingPct = (100 - consumedPct).coerceIn(0, 100)

        val card = MaintenanceCardModel(
            entity = oilItem,
            distanceDrivenKm = driven,
            remainingKm = remaining,
            consumedPercent = consumedPct,
            remainingPercent = remainingPct
        )

        assertEquals(6_500.0, card.distanceDrivenKm, 0.01)
        assertEquals(3_500.0, card.remainingKm, 0.01)
        assertEquals(65, card.consumedPercent)
        assertEquals(35, card.remainingPercent)
        assertEquals(MaintenanceStatusLevel.OPTIMAL, card.statusLevel)

        // Simulate Reset at currentOdometer
        val resetItem = oilItem.copy(lastServiceKm = currentOdometer)
        val resetDriven = (currentOdometer - resetItem.lastServiceKm).coerceAtLeast(0.0)
        val resetConsumed = ((resetDriven / resetItem.intervalKm.toDouble()) * 100.0).toInt()
        assertEquals(0, resetConsumed)
    }

    @Test
    fun compassDirectionAndSpeedometerSizeResolveCorrectly() {
        assertEquals("شمال", compassDirectionAr(0f))
        assertEquals("شمال", compassDirectionAr(355f))
        assertEquals("شمال شرق", compassDirectionAr(45f))
        assertEquals("شرق", compassDirectionAr(90f))
        assertEquals("جنوب", compassDirectionAr(180f))
        assertEquals("غرب", compassDirectionAr(270f))

        assertEquals(SpeedometerSize.SMALL, SpeedometerSize.fromId("small"))
        assertEquals(SpeedometerSize.MEDIUM, SpeedometerSize.fromId("medium"))
        assertEquals(SpeedometerSize.LARGE, SpeedometerSize.fromId("large"))
        assertEquals(SpeedometerSize.MEDIUM, SpeedometerSize.fromId("unknown"))

        assertEquals("بانتظار GPS", formatCoordinatesCompact(null, null))
        assertEquals("24.7136°N, 46.6753°E", formatCoordinatesCompact(24.7136, 46.6753))
        assertEquals("33.8688°S, 151.2093°W", formatCoordinatesCompact(-33.8688, -151.2093))
    }
}
