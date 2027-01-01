package io.github.chsssssss.moneybook.core.navigation

import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

/** 앱의 모든 화면 키. 새 화면을 추가하면 [navSavedStateConfiguration]에도 등록한다. */
@Serializable
sealed interface Route : NavKey

@Serializable
data object LedgerRoute : Route

@Serializable
data object StatisticsRoute : Route

@Serializable
data object AssetRoute : Route

@Serializable
data object CardRoute : Route

@Serializable
data object RecurringRoute : Route

@Serializable
data object SearchRoute : Route

/** 통계에서 고른 카테고리의 내역. [from]·[to]는 ISO-8601(yyyy-MM-dd) 문자열. */
@Serializable
data class CategoryHistoryRoute(val categoryId: String, val from: String, val to: String) : Route

/**
 * 거래 입력. 인자가 모두 null이면 새 거래. [date]는 ISO-8601(yyyy-MM-dd) 문자열.
 * 수정([transactionId]), 복사([copyFromId]), 환불 등록([refundOfId]), 카드 대금 상환([payCardId]) 중 하나만 쓴다.
 */
@Serializable
data class TransactionEditRoute(
    val transactionId: String? = null,
    val copyFromId: String? = null,
    val refundOfId: String? = null,
    val payCardId: String? = null,
    val date: String? = null,
    /** 새 거래의 처음 유형 이름(EXPENSE·INCOME·TRANSFER). */
    val presetType: String? = null,
    val presetAccountId: String? = null,
) : Route

/** [openAdjust]: 잔액 맞추기 창을 연 채로 시작한다. */
@Serializable
data class AccountDetailRoute(val accountId: String, val openAdjust: Boolean = false) : Route

@Serializable
data object CategoryManageRoute : Route

/** 계좌 등록(accountId = null)·수정. */
@Serializable
data class AccountEditRoute(val accountId: String? = null) : Route

/** 카드 상세. */
@Serializable
data class CardDetailRoute(val cardId: String) : Route

/** 카드 실적 정책 입력. */
@Serializable
data class CardPolicyRoute(val cardId: String) : Route

/** 카드 등록(cardId = null)·수정. */
@Serializable
data class CardEditRoute(val cardId: String? = null, val catalogProductId: String? = null) : Route

/** 카드 상품 검색 등록. */
@Serializable
data object CatalogSearchRoute : Route

/** 정기 거래 등록(ruleId = null)·수정. */
@Serializable
data class RecurringEditRoute(val ruleId: String? = null) : Route

/** 예적금 목록. */
@Serializable
data object SavingsRoute : Route

/** 예적금 등록. */
@Serializable
data object SavingsEditRoute : Route

/** 예적금 상세. */
@Serializable
data class SavingsDetailRoute(val productId: String) : Route

/** 만기 수령(kind = MATURITY)·중도 해지(EARLY_TERMINATION). */
@Serializable
data class SavingsCloseRoute(val productId: String, val kind: String) : Route

/** 연말정산(처음 보여 줄 해). */
@Serializable
data class YearEndTaxRoute(val year: Int) : Route

/** 연말정산 기준 입력. */
@Serializable
data class YearEndTaxSettingRoute(val year: Int) : Route

/** 연말정산 자동 분류(카테고리·청약통장). */
@Serializable
data object TaxClassifyRoute : Route

/** 연말정산 종류를 확인할 지출. */
@Serializable
data class TaxReviewRoute(val year: Int) : Route

@Serializable
data object SettingsRoute : Route

/** 결제 안내(모든 기능 열기). */
@Serializable
data object UnlockRoute : Route

/**
 * 백스택 저장·복원용 직렬화 설정. Android 이외 플랫폼에는 리플렉션이 없어서
 * NavKey 하위 타입을 모두 직접 등록해야 한다.
 */
val navSavedStateConfiguration = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(LedgerRoute::class, LedgerRoute.serializer())
            subclass(StatisticsRoute::class, StatisticsRoute.serializer())
            subclass(AssetRoute::class, AssetRoute.serializer())
            subclass(CardRoute::class, CardRoute.serializer())
            subclass(RecurringRoute::class, RecurringRoute.serializer())
            subclass(CategoryHistoryRoute::class, CategoryHistoryRoute.serializer())
            subclass(SearchRoute::class, SearchRoute.serializer())
            subclass(SettingsRoute::class, SettingsRoute.serializer())
            subclass(AccountEditRoute::class, AccountEditRoute.serializer())
            subclass(AccountDetailRoute::class, AccountDetailRoute.serializer())
            subclass(CategoryManageRoute::class, CategoryManageRoute.serializer())
            subclass(TransactionEditRoute::class, TransactionEditRoute.serializer())
            subclass(RecurringEditRoute::class, RecurringEditRoute.serializer())
            subclass(CardEditRoute::class, CardEditRoute.serializer())
            subclass(CardDetailRoute::class, CardDetailRoute.serializer())
            subclass(CardPolicyRoute::class, CardPolicyRoute.serializer())
            subclass(CatalogSearchRoute::class, CatalogSearchRoute.serializer())
            subclass(SavingsRoute::class, SavingsRoute.serializer())
            subclass(SavingsEditRoute::class, SavingsEditRoute.serializer())
            subclass(SavingsDetailRoute::class, SavingsDetailRoute.serializer())
            subclass(SavingsCloseRoute::class, SavingsCloseRoute.serializer())
            subclass(YearEndTaxRoute::class, YearEndTaxRoute.serializer())
            subclass(YearEndTaxSettingRoute::class, YearEndTaxSettingRoute.serializer())
            subclass(TaxClassifyRoute::class, TaxClassifyRoute.serializer())
            subclass(TaxReviewRoute::class, TaxReviewRoute.serializer())
            subclass(UnlockRoute::class, UnlockRoute.serializer())
        }
    }
}
