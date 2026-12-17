package io.github.chsssssss.moneybook.feature.card.domain.repository

import io.github.chsssssss.moneybook.feature.card.domain.model.CardAdjustment
import io.github.chsssssss.moneybook.feature.card.domain.model.CardPerformancePolicy
import io.github.chsssssss.moneybook.feature.card.domain.model.CardPerformanceSettings
import io.github.chsssssss.moneybook.feature.card.domain.model.UserCard
import kotlinx.coroutines.flow.Flow

/** 사용자 카드와 카드 실적 설정 저장소. 여러 행을 바꾸는 작업은 UseCase가 `TransactionRunner`로 묶는다. */
interface CardRepository {
    /** 비활성 카드를 포함한 전체 카드(정렬 순서). */
    fun observeCards(): Flow<List<UserCard>>

    suspend fun getCards(): List<UserCard>

    suspend fun findById(id: String): UserCard?

    /** 새 카드에 줄 정렬 순서(기존 최댓값 + 1, 카드가 없으면 0). */
    suspend fun nextSortOrder(): Int

    suspend fun insert(card: UserCard)

    suspend fun update(card: UserCard)

    /** 카드 ID → 실적 정책·보정. 설정이 없는 카드는 빠진다. */
    fun observePerformanceSettings(): Flow<Map<String, CardPerformanceSettings>>

    /** 같은 적용 시작 달의 버전이 있으면 바꾸고(구간 포함), 없으면 새 버전으로 추가한다. */
    suspend fun savePolicy(cardId: String, policy: CardPerformancePolicy)

    suspend fun insertAdjustment(adjustment: CardAdjustment)

    suspend fun deleteAdjustment(id: String)
}
