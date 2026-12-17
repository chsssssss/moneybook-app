package io.github.chsssssss.moneybook.feature.card.presentation.component

import io.github.chsssssss.moneybook.core.model.CardKind
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.card_kind_check
import moneybook.shared.generated.resources.card_kind_credit
import org.jetbrains.compose.resources.StringResource

val CardKind.label: StringResource
    get() = when (this) {
        CardKind.CHECK -> Res.string.card_kind_check
        CardKind.CREDIT -> Res.string.card_kind_credit
    }
