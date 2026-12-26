package io.github.chsssssss.moneybook.feature.purchase.data

/** 스토어 결제 설정(ADR-0027). */
object PurchaseConfig {
    /** 두 스토어에 같은 이름으로 등록할 상품 ID. 한 번 사면 계속 쓰는 상품 하나다. 가격은 스토어에서만 정한다. */
    const val UNLOCK_PRODUCT_ID: String = "unlock_all"

    /**
     * 스토어에 상품을 등록하고 판매할 준비가 됐는지. false면 결제를 시작하지 않고 모든 기능을 열어 둔다.
     * 상품이 없는데 켜면 살 수 없는 기능이 잠기므로, 등록한 스토어만 하나씩 켠다.
     */
    const val IS_ON_SALE_GOOGLE_PLAY: Boolean = false
    const val IS_ON_SALE_APP_STORE: Boolean = false
}
