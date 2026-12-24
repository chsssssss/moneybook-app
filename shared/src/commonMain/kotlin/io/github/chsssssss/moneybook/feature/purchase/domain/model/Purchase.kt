package io.github.chsssssss.moneybook.feature.purchase.domain.model

/** 스토어에 물어본 구매 상태. */
enum class PurchaseQuery {
    /** 구매가 있다. */
    OWNED,

    /** 결제가 아직 끝나지 않았다(현금·계좌 결제 등). */
    PENDING,

    /** 물어봤지만 구매가 없다(환불된 경우 포함). */
    NONE,

    /** 인터넷이나 스토어 문제로 확인하지 못했다. */
    UNAVAILABLE,
}

/** 결제 창을 닫은 뒤의 결과. */
enum class PurchaseAttempt { COMPLETED, PENDING, CANCELLED, FAILED }

/** 구매가 이루어지는 스토어. 안내 문구에만 쓴다. */
enum class PurchaseMarket { GOOGLE_PLAY, APP_STORE }

/** 유료 기능을 쓸 수 있는지. */
enum class UnlockStatus {
    /** 결제가 앱에 연결되지 않았다. 모든 기능이 열려 있고 결제 안내를 보여 주지 않는다. */
    NOT_ON_SALE,

    /** 앱을 켜고 처음 확인하는 중. 잠금 표시가 깜빡이지 않게 아직 잠그지 않는다. */
    CHECKING,

    UNLOCKED,

    LOCKED,

    /** 결제가 끝나기를 기다리는 중. 아직 잠겨 있다. */
    PAYMENT_PENDING,

    /** 한 번도 확인하지 못했다. 잠겨 있고, 인터넷에 연결한 뒤 구매 복원을 안내한다. */
    UNVERIFIED,
    ;

    val isLocked: Boolean get() = this == LOCKED || this == PAYMENT_PENDING || this == UNVERIFIED
}
