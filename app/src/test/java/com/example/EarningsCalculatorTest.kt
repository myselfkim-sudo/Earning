package com.example

import com.example.model.AppType
import com.example.model.EarningsCalculator
import com.example.model.RatePreset
import org.junit.Assert.assertEquals
import org.junit.Test

class EarningsCalculatorTest {

    @Test
    fun pathaoReverseFromPassengerPaidWithBonusMatchesScreenshot() {
        val calc = EarningsCalculator.calculateFromPassengerPaid(
            appType = AppType.PATHAO,
            passengerPaidRaw = 428.26,
            pickupBonusRaw = 68.26,
            insuranceFeeRaw = 2.00,
            preset = RatePreset.defaultFor(AppType.PATHAO)
        )

        assertEquals(428.26, calc.customerPays, 0.001)
        assertEquals(407.87, calc.subtotal, 0.001)
        assertEquals(20.39, calc.govtTax, 0.001)
        assertEquals(337.61, calc.fare, 0.001)
        assertEquals(68.26, calc.pickupBonus, 0.001)
        assertEquals(0.00, calc.serviceFee, 0.001)
        assertEquals(4.08, calc.tds, 0.001)
        assertEquals(401.79, calc.netEarning, 0.001)
        assertEquals(26.47, calc.dueToApp, 0.001)
    }

    @Test
    fun pathaoReverseFromPassengerPaidWithoutBonusGivesExactSameEarning() {
        val calc = EarningsCalculator.calculateFromPassengerPaid(
            appType = AppType.PATHAO,
            passengerPaidRaw = 428.26,
            pickupBonusRaw = 0.00,
            insuranceFeeRaw = 2.00,
            preset = RatePreset.defaultFor(AppType.PATHAO)
        )

        assertEquals(428.26, calc.customerPays, 0.001)
        assertEquals(407.87, calc.subtotal, 0.001)
        assertEquals(20.39, calc.govtTax, 0.001)
        assertEquals(4.08, calc.tds, 0.001)
        assertEquals(401.79, calc.netEarning, 0.001)
        assertEquals(26.47, calc.dueToApp, 0.001)
    }

    @Test
    fun indriveReceiptMatchesScreenshotExactly() {
        val calc = EarningsCalculator.calculate(
            appType = AppType.INDRIVE,
            fareRaw = 556.00,
            pickupBonusRaw = 0.00,
            insuranceFeeRaw = 0.00,
            preset = RatePreset.defaultFor(AppType.INDRIVE)
        )

        assertEquals(556.00, calc.customerPays, 0.001)
        assertEquals(44.26, calc.serviceFee, 0.001)
        assertEquals(5.75, calc.serviceVat, 0.001)
        assertEquals(26.48, calc.govtTax, 0.001)
        assertEquals(5.56, calc.tds, 0.001)
        assertEquals(82.05, calc.totalDeductions, 0.001)
        assertEquals(473.95, calc.netEarning, 0.001)
        assertEquals(82.05, calc.dueToApp, 0.001)
    }

    @Test
    fun uberIsAllEarnedByDefault() {
        val calc = EarningsCalculator.calculate(
            appType = AppType.UBER,
            fareRaw = 650.00,
            pickupBonusRaw = 0.00,
            insuranceFeeRaw = 0.00,
            preset = RatePreset.defaultFor(AppType.UBER)
        )

        assertEquals(650.00, calc.customerPays, 0.001)
        assertEquals(0.00, calc.totalDeductions, 0.001)
        assertEquals(650.00, calc.netEarning, 0.001)
        assertEquals(0.00, calc.dueToApp, 0.001)
    }

    @Test
    fun howMuchIsAllEarnedByDefault() {
        val calc = EarningsCalculator.calculate(
            appType = AppType.HOMUCH,
            fareRaw = 340.00,
            pickupBonusRaw = 0.00,
            insuranceFeeRaw = 0.00,
            preset = RatePreset.defaultFor(AppType.HOMUCH)
        )

        assertEquals(340.00, calc.customerPays, 0.001)
        assertEquals(0.00, calc.totalDeductions, 0.001)
        assertEquals(340.00, calc.netEarning, 0.001)
        assertEquals(0.00, calc.dueToApp, 0.001)
    }
}
