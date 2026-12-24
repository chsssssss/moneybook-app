package io.github.chsssssss.moneybook.feature.purchase.domain.service

import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseQuery
import io.github.chsssssss.moneybook.feature.purchase.domain.model.UnlockStatus

/** 스토어 조회 결과와 기기에 남긴 사본으로 잠금 상태를 정하는 규칙(ADR-0022). */
object UnlockRules {
    /**
     * 조회에 성공하면 결과를 그대로 따르고, 실패하면 전에 확인한 상태를 기간 제한 없이 유지한다.
     *
     * @param query 스토어 조회 결과
     * @param wasUnlocked 기기에 남긴 사본. 전에 구매를 확인한 적이 있으면 true
     * @return 새 상태. 새 사본은 언제나 '상태가 [UnlockStatus.UNLOCKED]인지'와 같다.
     */
    fun decide(query: PurchaseQuery, wasUnlocked: Boolean): UnlockStatus = when (query) {
        PurchaseQuery.OWNED -> UnlockStatus.UNLOCKED
        PurchaseQuery.PENDING -> UnlockStatus.PAYMENT_PENDING
        PurchaseQuery.NONE -> UnlockStatus.LOCKED
        PurchaseQuery.UNAVAILABLE -> if (wasUnlocked) UnlockStatus.UNLOCKED else UnlockStatus.UNVERIFIED
    }
}
