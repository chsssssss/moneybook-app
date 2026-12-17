package io.github.chsssssss.moneybook.feature.savings.domain.service

import io.github.chsssssss.moneybook.feature.savings.domain.model.TaxType
import kotlin.test.Test
import kotlin.test.assertEquals

class InterestTaxTest {

    @Test
    fun generalTaxTruncatesEachTaxBelowTenWon() {
        // 12,345 × 14% = 1,728.3 → 1,720 / 1,720 × 10% = 172 → 170
        assertEquals(WithholdingTax(1_720, 170), InterestTax.of(12_345, TaxType.GENERAL))
    }

    @Test
    fun smallInterestHasNoTax() {
        // 71 × 14% = 9.94 → 0
        assertEquals(WithholdingTax(0, 0), InterestTax.of(71, TaxType.GENERAL))
        assertEquals(WithholdingTax(0, 0), InterestTax.of(0, TaxType.GENERAL))
    }

    @Test
    fun totalIsFifteenPointFourPercentForRoundAmounts() {
        val tax = InterestTax.of(1_000_000, TaxType.GENERAL)
        assertEquals(154_000, tax.incomeTax + tax.localIncomeTax)
    }

    @Test
    fun taxFreeHasNoTax() {
        assertEquals(WithholdingTax(0, 0), InterestTax.of(1_000_000, TaxType.TAX_FREE))
    }
}
