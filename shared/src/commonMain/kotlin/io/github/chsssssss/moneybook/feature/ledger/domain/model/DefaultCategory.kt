package io.github.chsssssss.moneybook.feature.ledger.domain.model

import io.github.chsssssss.moneybook.core.model.CategoryType

/**
 * 처음 실행할 때 넣는 기본 카테고리. [id]는 고정값이라 시드를 여러 번 실행해도 중복되지 않는다.
 * 순서(선언 순서)가 유형 안의 정렬 순서다. 이름은 문자열 리소스에서 가져온다([DefaultCategoryNames]).
 */
enum class DefaultCategory(val id: String, val type: CategoryType) {
    EXPENSE_FOOD("default-expense-food", CategoryType.EXPENSE),
    EXPENSE_CAFE("default-expense-cafe", CategoryType.EXPENSE),
    EXPENSE_TRANSPORT("default-expense-transport", CategoryType.EXPENSE),
    EXPENSE_HOUSING("default-expense-housing", CategoryType.EXPENSE),
    EXPENSE_TELECOM("default-expense-telecom", CategoryType.EXPENSE),
    EXPENSE_LIVING("default-expense-living", CategoryType.EXPENSE),
    EXPENSE_SHOPPING("default-expense-shopping", CategoryType.EXPENSE),
    EXPENSE_HEALTH("default-expense-health", CategoryType.EXPENSE),
    EXPENSE_LEISURE("default-expense-leisure", CategoryType.EXPENSE),
    EXPENSE_EDUCATION("default-expense-education", CategoryType.EXPENSE),
    EXPENSE_GIFT("default-expense-gift", CategoryType.EXPENSE),
    EXPENSE_INSURANCE("default-expense-insurance", CategoryType.EXPENSE),
    EXPENSE_TAX("default-expense-tax", CategoryType.EXPENSE),
    EXPENSE_OTHER("default-expense-other", CategoryType.EXPENSE),
    INCOME_SALARY("default-income-salary", CategoryType.INCOME),
    INCOME_SIDE("default-income-side", CategoryType.INCOME),
    INCOME_ALLOWANCE("default-income-allowance", CategoryType.INCOME),
    INCOME_INTEREST("default-income-interest", CategoryType.INCOME),
    INCOME_OTHER("default-income-other", CategoryType.INCOME),
}

/** 기본 카테고리의 표시 이름(한국어 리소스). presentation 계층에서 구현한다. */
fun interface DefaultCategoryNames {
    suspend fun nameOf(category: DefaultCategory): String
}
