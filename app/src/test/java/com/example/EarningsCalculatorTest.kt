package com.example

import com.example.model.AppType
import com.example.model.EarningsCalculator
import com.example.model.RatePreset
import org.junit.Assert.assertEquals
import org.junit.Test

class EarningsCalculatorTest {

    @Test
    fun pathaoReceiptMatchesScreenshotExactly() {
        val calc = EarningsCalculator.calculate(
            appType = AppType.PATHAO,
            fareRaw = 337.61,
            pickupBonusRaw = 68.26,
            insuranceFeeRaw = 2.00,
            preset = RatePreset.defaultFor(AppType.PATHAO)
        )

        assertEquals(407.87, calc.subtotal, 0.001)
        assertEquals(20.39, calc.govtTax, 0.001)
        assertEquals(428.26, calc.customerPays, 0.001)
        assertEquals(0.00, calc.serviceFee, 0.001)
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
    fun uberInclusiveVatCalculationIsConsistent() {
        val calc = EarningsCalculator.calculate(
            appType = AppType.UBER,
            fareRaw = 650.00,
            pickupBonusRaw = 0.00,
            insuranceFeeRaw = 0.00,
            preset = RatePreset.defaultFor(AppType.UBER)
        )

        assertEquals(130.00, calc.serviceFee, 0.001)
        assertEquals(16.90, calc.serviceVat, 0.001)
        assertEquals(30.95, calc.govtTax, 0.001)
        assertEquals(6.50, calc.tds, 0.001)
        assertEquals(184.35, calc.totalDeductions, 0.001)
        assertEquals(465.65, calc.netEarning, 0.001)
    }

    @Test
    fun homuchExclusiveTaxCalculationIsConsistent() {
        val calc = EarningsCalculator.calculate(
            appType = AppType.HOMUCH,
            fareRaw = 300.00,
            pickupBonusRaw = 40.00,
            insuranceFeeRaw = 0.00,
            preset = RatePreset.defaultFor(AppType.HOMUCH)
        )

        assertEquals(340.00, calc.subtotal, 0.001)
        assertEquals(17.00, calc.govtTax, 0.001)
        assertEquals(357.00, calc.customerPays, 0.001)
        assertEquals(34.00, calc.serviceFee, 0.001)
        assertEquals(3.40, calc.tds, 0.001)
        assertEquals(37.40, calc.totalDeductions, 0.001)
        assertEquals(302.60, calc.netEarning, 0.001)
        assertEquals(54.40, calc.dueToApp, 0.001)
    }
}
