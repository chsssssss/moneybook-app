package io.github.chsssssss.moneybook.feature.card.domain.model

import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.model.CardRef
import kotlinx.datetime.YearMonth
import kotlin.time.Instant

/**
 * 사용자가 보유한 카드(명세 8). 삭제하지 않고 [isActive]로 비활성화한다.
 *
 * @property linkedAccountId 체크카드는 연결 계좌(지출 시점에 거래에 복사), 신용카드는 대금 출금 계좌(선택).
 * @property billingCycle 신용카드 이용기간. 없으면 미상환 총액만 보여준다(ACCOUNTING_RULES 5.3).
 * @property catalogCardId 카드 상품 카탈로그 ID(Phase 6). 상품이 바뀌어도 이 카드와 과거 거래는 그대로다.
 */
data class UserCard(
    val id: String,
    val name: String,
    val kind: CardKind,
    val linkedAccountId: String?,
    val billingCycle: BillingCycle?,
    val catalogCardId: String?,
    val isActive: Boolean,
    val sortOrder: Int,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    fun toRef(): CardRef = CardRef(id, kind, isActive)
}

/** 저장된 월별 수동 실적 보정. */
data class CardAdjustment(
    val id: String,
    val cardId: String,
    val month: YearMonth,
    val amount: Long,
    val memo: String,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    fun toEngine(): PerformanceAdjustment = PerformanceAdjustment(month, amount)
}

/** 카드 하나의 실적 정책 버전 목록(적용 시작 달 오름차순)과 보정. */
data class CardPerformanceSettings(
    val policies: List<CardPerformancePolicy> = emptyList(),
    val adjustments: List<CardAdjustment> = emptyList(),
)
