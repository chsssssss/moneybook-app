package io.github.chsssssss.moneybook.feature.ledger.presentation

import io.github.chsssssss.moneybook.feature.ledger.domain.model.DefaultCategory
import io.github.chsssssss.moneybook.feature.ledger.domain.model.DefaultCategoryNames
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.category_default_expense_cafe
import moneybook.shared.generated.resources.category_default_expense_education
import moneybook.shared.generated.resources.category_default_expense_food
import moneybook.shared.generated.resources.category_default_expense_gift
import moneybook.shared.generated.resources.category_default_expense_health
import moneybook.shared.generated.resources.category_default_expense_housing
import moneybook.shared.generated.resources.category_default_expense_insurance
import moneybook.shared.generated.resources.category_default_expense_leisure
import moneybook.shared.generated.resources.category_default_expense_living
import moneybook.shared.generated.resources.category_default_expense_other
import moneybook.shared.generated.resources.category_default_expense_shopping
import moneybook.shared.generated.resources.category_default_expense_tax
import moneybook.shared.generated.resources.category_default_expense_telecom
import moneybook.shared.generated.resources.category_default_expense_transport
import moneybook.shared.generated.resources.category_default_income_allowance
import moneybook.shared.generated.resources.category_default_income_interest
import moneybook.shared.generated.resources.category_default_income_other
import moneybook.shared.generated.resources.category_default_income_salary
import moneybook.shared.generated.resources.category_default_income_side
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/** 기본 카테고리 이름을 Compose 문자열 리소스에서 읽는다. */
class ResourceDefaultCategoryNames : DefaultCategoryNames {
    override suspend fun nameOf(category: DefaultCategory): String = getString(resourceOf(category))

    private fun resourceOf(category: DefaultCategory): StringResource = when (category) {
        DefaultCategory.EXPENSE_FOOD -> Res.string.category_default_expense_food
        DefaultCategory.EXPENSE_CAFE -> Res.string.category_default_expense_cafe
        DefaultCategory.EXPENSE_TRANSPORT -> Res.string.category_default_expense_transport
        DefaultCategory.EXPENSE_HOUSING -> Res.string.category_default_expense_housing
        DefaultCategory.EXPENSE_TELECOM -> Res.string.category_default_expense_telecom
        DefaultCategory.EXPENSE_LIVING -> Res.string.category_default_expense_living
        DefaultCategory.EXPENSE_SHOPPING -> Res.string.category_default_expense_shopping
        DefaultCategory.EXPENSE_HEALTH -> Res.string.category_default_expense_health
        DefaultCategory.EXPENSE_LEISURE -> Res.string.category_default_expense_leisure
        DefaultCategory.EXPENSE_EDUCATION -> Res.string.category_default_expense_education
        DefaultCategory.EXPENSE_GIFT -> Res.string.category_default_expense_gift
        DefaultCategory.EXPENSE_INSURANCE -> Res.string.category_default_expense_insurance
        DefaultCategory.EXPENSE_TAX -> Res.string.category_default_expense_tax
        DefaultCategory.EXPENSE_OTHER -> Res.string.category_default_expense_other
        DefaultCategory.INCOME_SALARY -> Res.string.category_default_income_salary
        DefaultCategory.INCOME_SIDE -> Res.string.category_default_income_side
        DefaultCategory.INCOME_ALLOWANCE -> Res.string.category_default_income_allowance
        DefaultCategory.INCOME_INTEREST -> Res.string.category_default_income_interest
        DefaultCategory.INCOME_OTHER -> Res.string.category_default_income_other
    }
}
