package com.example

import com.example.model.AppType
import com.example.model.DateFilter
import com.example.model.EarningsCalculator
import com.example.model.FormatUtils
import com.example.model.RatePreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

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

    @Test
    fun pathaoTipAddsToNetEarningWithoutDisturbingFormula() {
        val calc = EarningsCalculator.calculateFromPassengerPaid(
            appType = AppType.PATHAO,
            passengerPaidRaw = 428.26,
            pickupBonusRaw = 68.26,
            insuranceFeeRaw = 2.00,
            preset = RatePreset.defaultFor(AppType.PATHAO),
            tipRaw = 50.00
        )

        assertEquals(428.26, calc.customerPays, 0.001)
        assertEquals(407.87, calc.subtotal, 0.001)
        assertEquals(20.39, calc.govtTax, 0.001)
        assertEquals(337.61, calc.fare, 0.001)
        assertEquals(4.08, calc.tds, 0.001)
        assertEquals(26.47, calc.dueToApp, 0.001)
        assertEquals(50.00, calc.tip, 0.001)
        assertEquals(451.79, calc.netEarning, 0.001)
    }

    @Test
    fun indriveAndUberTipsAddDirectlyWithoutFees() {
        val indrive = EarningsCalculator.calculate(
            appType = AppType.INDRIVE,
            fareRaw = 556.00,
            pickupBonusRaw = 0.00,
            insuranceFeeRaw = 0.00,
            preset = RatePreset.defaultFor(AppType.INDRIVE),
            tipRaw = 100.00
        )
        assertEquals(82.05, indrive.totalDeductions, 0.001)
        assertEquals(82.05, indrive.dueToApp, 0.001)
        assertEquals(573.95, indrive.netEarning, 0.001)

        val uber = EarningsCalculator.calculate(
            appType = AppType.UBER,
            fareRaw = 650.00,
            pickupBonusRaw = 0.00,
            insuranceFeeRaw = 0.00,
            preset = RatePreset.defaultFor(AppType.UBER),
            tipRaw = 45.00
        )
        assertEquals(0.00, uber.dueToApp, 0.001)
        assertEquals(695.00, uber.netEarning, 0.001)
    }

    @Test
    fun dateFilterYesterdayMatchesOnlyPreviousDay() {
        val now = System.currentTimeMillis()
        val yesterday = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -1)
            set(Calendar.HOUR_OF_DAY, 14)
        }.timeInMillis
        val twoDaysAgo = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -2)
            set(Calendar.HOUR_OF_DAY, 14)
        }.timeInMillis

        assertTrue(FormatUtils.matchesFilter(now, DateFilter.TODAY))
        assertFalse(FormatUtils.matchesFilter(yesterday, DateFilter.TODAY))

        assertTrue(FormatUtils.matchesFilter(yesterday, DateFilter.YESTERDAY))
        assertFalse(FormatUtils.matchesFilter(now, DateFilter.YESTERDAY))
        assertFalse(FormatUtils.matchesFilter(twoDaysAgo, DateFilter.YESTERDAY))

        assertTrue(FormatUtils.matchesFilter(twoDaysAgo, DateFilter.WEEK))
        assertTrue(FormatUtils.matchesFilter(yesterday, DateFilter.ALL))
    }

    @Test
    fun pathaoDiscountedTripMatchesScreenshotExactly() {
        val calc = EarningsCalculator.calculateFromPassengerPaid(
            appType = AppType.PATHAO,
            passengerPaidRaw = 281.25,
            pickupBonusRaw = 0.00,
            insuranceFeeRaw = 2.00,
            preset = RatePreset.defaultFor(AppType.PATHAO),
            discountRaw = 93.75
        )

        assertEquals(281.25, calc.customerPays, 0.001)
        assertEquals(93.75, calc.discount, 0.001)
        assertEquals(357.14, calc.subtotal, 0.001)
        assertEquals(17.86, calc.govtTax, 0.001)
        assertEquals(355.14, calc.fare, 0.001)
        assertEquals(0.00, calc.serviceFee, 0.001)
        assertEquals(3.57, calc.tds, 0.001)
        assertEquals(351.57, calc.netEarning, 0.001)
        assertEquals(0.00, calc.dueToApp, 0.001)
        assertEquals(70.32, calc.appOwesDriver, 0.001)
    }

    @Test
    fun pathaoDiscountWithTipDoesNotAffectPathaoPayout() {
        val calc = EarningsCalculator.calculateFromPassengerPaid(
            appType = AppType.PATHAO,
            passengerPaidRaw = 281.25,
            pickupBonusRaw = 0.00,
            insuranceFeeRaw = 2.00,
            preset = RatePreset.defaultFor(AppType.PATHAO),
            tipRaw = 50.00,
            discountRaw = 93.75
        )

        assertEquals(355.14, calc.fare, 0.001)
        assertEquals(3.57, calc.tds, 0.001)
        assertEquals(401.57, calc.netEarning, 0.001)
        assertEquals(0.00, calc.dueToApp, 0.001)
        assertEquals(70.32, calc.appOwesDriver, 0.001)
    }
}

