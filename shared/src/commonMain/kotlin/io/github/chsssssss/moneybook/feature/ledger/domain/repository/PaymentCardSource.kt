package io.github.chsssssss.moneybook.feature.ledger.domain.repository

import io.github.chsssssss.moneybook.core.model.CardKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * 거래 입력에서 고를 수 있는 카드. 사용자 카드(feature/card)를 거래 쪽에서 쓰는 모양으로 줄인 것이다.
 *
 * @property linkedAccountId 체크카드 연결 계좌. 체크카드 지출을 저장할 때 거래에 복사한다(C6).
 */
data class PaymentCard(
    val id: String,
    val name: String,
    val kind: CardKind,
    val linkedAccountId: String?,
    val isActive: Boolean,
)

/** 결제 카드 목록. 카드 기능이 제공하고(Koin), 카드가 없으면 [None]. */
interface PaymentCardSource {
    /** 비활성 카드를 포함한 전체 카드(정렬 순서). */
    fun observeCards(): Flow<List<PaymentCard>>

    suspend fun findCard(id: String): PaymentCard?

    companion object {
        val None: PaymentCardSource = object : PaymentCardSource {
            override fun observeCards(): Flow<List<PaymentCard>> = flowOf(emptyList())
            override suspend fun findCard(id: String): PaymentCard? = null
        }
    }
}
