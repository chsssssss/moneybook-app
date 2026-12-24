package io.github.chsssssss.moneybook.feature.card.domain.model

import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.model.CardRef
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.time.Instant

/**
 * 사용자가 보유한 카드(명세 8). 삭제하지 않고 [isActive]로 비활성화한다.
 *
 * @property linkedAccountId 체크카드는 연결 계좌(지출 시점에 거래에 복사), 신용카드는 대금 출금 계좌(선택).
 * @property billingCycle 신용카드 이용기간. 없으면 미상환 총액만 보여준다(ACCOUNTING_RULES 5.3).
 * @property catalogCardId 카드 상품 카탈로그 ID(Phase 6). 상품이 바뀌어도 이 카드와 과거 거래는 그대로다.
 * @property autoPayment 결제일에 대금 상환을 자동으로 기록할지(ACCOUNTING_RULES 5.6). 조건을 갖춘 신용카드에만 쓰인다([canAutoPay]).
 * @property autoPaidThrough 이 날짜까지의 결제일은 이미 처리했다. 아직 시작하지 않았으면 null.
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
    val autoPayment: Boolean = true,
    val autoPaidThrough: LocalDate? = null,
) {
    /** 자동 상환 기록에 필요한 정보(이용기간·결제일·출금 계좌)를 모두 갖춘 사용 중인 신용카드. */
    val canAutoPay: Boolean
        get() = kind == CardKind.CREDIT && isActive && billingCycle != null && linkedAccountId != null

    fun toRef(): CardRef = CardRef(id, kind, isActive)

    /**
     * 카드를 저장할 때 자동 상환의 시작 날짜를 맞춘다. [previous]는 바꾸기 전 카드(새 카드면 null).
     *
     * 자동 상환이 새로 켜지거나 이용기간·결제일이 바뀌면 [today]부터 다시 시작해 지난 결제일을 채우지 않는다.
     * 계속 켜져 있으면 처리한 날짜를 유지하고, 꺼져 있으면 null이다.
     */
    fun withAutoPaymentStart(previous: UserCard?, today: LocalDate): UserCard {
        val continues = previous != null && previous.autoPayment && previous.canAutoPay && previous.billingCycle == billingCycle
        return copy(
            autoPaidThrough = when {
                !autoPayment || !canAutoPay -> null
                continues -> previous.autoPaidThrough ?: today
                else -> today
            },
        )
    }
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
