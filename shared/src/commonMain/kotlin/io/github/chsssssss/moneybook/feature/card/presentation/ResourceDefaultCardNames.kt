package io.github.chsssssss.moneybook.feature.card.presentation

import io.github.chsssssss.moneybook.feature.card.domain.model.DefaultCardItem
import io.github.chsssssss.moneybook.feature.card.domain.model.DefaultCardNames
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.default_account_bank
import moneybook.shared.generated.resources.default_card_check
import moneybook.shared.generated.resources.default_card_credit
import org.jetbrains.compose.resources.getString

/** 기본 통장·카드 이름을 Compose 문자열 리소스에서 읽는다. */
class ResourceDefaultCardNames : DefaultCardNames {
    override suspend fun nameOf(item: DefaultCardItem): String = getString(
        when (item) {
            DefaultCardItem.BANK_ACCOUNT -> Res.string.default_account_bank
            DefaultCardItem.CHECK_CARD -> Res.string.default_card_check
            DefaultCardItem.CREDIT_CARD -> Res.string.default_card_credit
        },
    )
}
