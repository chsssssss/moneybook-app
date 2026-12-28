package io.github.chsssssss.moneybook.core.designsystem.component

import io.github.chsssssss.moneybook.core.model.CardKind
import kotlin.test.Test
import kotlin.test.assertEquals
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.tx_check_card_from
import moneybook.shared.generated.resources.tx_credit_card_from

class WithdrawalLabelTest {
    @Test
    fun onlyCheckCardWithdrawsRightAway() {
        assertEquals(Res.string.tx_check_card_from, CardKind.CHECK.withdrawalLabel)
        assertEquals(Res.string.tx_credit_card_from, CardKind.CREDIT.withdrawalLabel)
    }
}
