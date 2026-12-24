package io.github.chsssssss.moneybook.feature.purchase.domain.repository

import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseAttempt
import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseMarket
import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseQuery
import kotlinx.coroutines.flow.Flow

/** 스토어 결제. 플랫폼마다 구현하고, 예외를 던지지 않고 결과로 알린다. */
interface PurchaseStore {
    /** 결제할 수 있는 스토어. 아직 결제를 연결하지 않았으면 null이고, 이때 앱은 아무것도 잠그지 않는다. */
    val market: PurchaseMarket?

    /** 앱 밖에서 구매 상태가 바뀌었을 수 있다는 신호(결제 대기 완료, 다른 기기 구매 등). 받으면 [query]를 다시 부른다. */
    val changes: Flow<Unit>

    /** [refresh]가 true면 스토어 계정과 다시 맞춘 뒤 확인한다(구매 복원). 로그인 창이 뜰 수 있어 사용자가 누를 때만 쓴다. */
    suspend fun query(refresh: Boolean = false): PurchaseQuery

    /** 스토어가 알려 준 표시 가격(예: "9,900원"). 받지 못하면 null. */
    suspend fun price(): String?

    /** 결제 창을 연다. */
    suspend fun purchase(): PurchaseAttempt
}

/**
 * 오프라인에서도 열어 두려고 기기에 남기는 '구매 확인됨' 사본.
 * 백업 파일에 들어가면 결제하지 않은 기기까지 열리므로 app_settings 테이블에 저장하지 않는다.
 */
interface UnlockCopy {
    suspend fun isUnlocked(): Boolean

    suspend fun save(isUnlocked: Boolean)
}
