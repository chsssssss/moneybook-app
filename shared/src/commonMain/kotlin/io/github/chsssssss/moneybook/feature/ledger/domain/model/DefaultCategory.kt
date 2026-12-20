package io.github.chsssssss.moneybook.feature.ledger.domain.model

import io.github.chsssssss.moneybook.core.model.CategoryIcon
import io.github.chsssssss.moneybook.core.model.CategoryType

/**
 * 처음 실행할 때 넣는 기본 카테고리. [id]는 고정값이라 시드를 여러 번 실행해도 중복되지 않는다.
 * 순서(선언 순서)가 유형 안의 정렬 순서다. 이름은 문자열 리소스에서 가져온다([DefaultCategoryNames]).
 */
enum class DefaultCategory(val id: String, val type: CategoryType, val icon: CategoryIcon) {
    EXPENSE_FOOD("default-expense-food", CategoryType.EXPENSE, CategoryIcon.RESTAURANT),
    EXPENSE_CAFE("default-expense-cafe", CategoryType.EXPENSE, CategoryIcon.CAFE),
    EXPENSE_TRANSPORT("default-expense-transport", CategoryType.EXPENSE, CategoryIcon.BUS),
    EXPENSE_HOUSING("default-expense-housing", CategoryType.EXPENSE, CategoryIcon.HOME),
    EXPENSE_TELECOM("default-expense-telecom", CategoryType.EXPENSE, CategoryIcon.PHONE),
    EXPENSE_LIVING("default-expense-living", CategoryType.EXPENSE, CategoryIcon.BASKET),
    EXPENSE_SHOPPING("default-expense-shopping", CategoryType.EXPENSE, CategoryIcon.SHOPPING),
    EXPENSE_HEALTH("default-expense-health", CategoryType.EXPENSE, CategoryIcon.HOSPITAL),
    EXPENSE_LEISURE("default-expense-leisure", CategoryType.EXPENSE, CategoryIcon.MOVIE),
    EXPENSE_EDUCATION("default-expense-education", CategoryType.EXPENSE, CategoryIcon.SCHOOL),
    EXPENSE_GIFT("default-expense-gift", CategoryType.EXPENSE, CategoryIcon.GIFT),
    EXPENSE_INSURANCE("default-expense-insurance", CategoryType.EXPENSE, CategoryIcon.SHIELD),
    EXPENSE_TAX("default-expense-tax", CategoryType.EXPENSE, CategoryIcon.RECEIPT),
    EXPENSE_OTHER("default-expense-other", CategoryType.EXPENSE, CategoryIcon.MORE),
    INCOME_SALARY("default-income-salary", CategoryType.INCOME, CategoryIcon.SALARY),
    INCOME_SIDE("default-income-side", CategoryType.INCOME, CategoryIcon.WORK),
    INCOME_ALLOWANCE("default-income-allowance", CategoryType.INCOME, CategoryIcon.WALLET),
    INCOME_INTEREST("default-income-interest", CategoryType.INCOME, CategoryIcon.SAVINGS),
    INCOME_OTHER("default-income-other", CategoryType.INCOME, CategoryIcon.MORE),
}

/** 기본 카테고리의 표시 이름(한국어 리소스). presentation 계층에서 구현한다. */
fun interface DefaultCategoryNames {
    suspend fun nameOf(category: DefaultCategory): String
}
