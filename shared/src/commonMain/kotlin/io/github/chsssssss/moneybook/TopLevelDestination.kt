package io.github.chsssssss.moneybook

import io.github.chsssssss.moneybook.core.navigation.AssetRoute
import io.github.chsssssss.moneybook.core.navigation.CardRoute
import io.github.chsssssss.moneybook.core.navigation.LedgerRoute
import io.github.chsssssss.moneybook.core.navigation.RecurringRoute
import io.github.chsssssss.moneybook.core.navigation.Route
import io.github.chsssssss.moneybook.core.navigation.StatisticsRoute
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.ic_tab_asset
import moneybook.shared.generated.resources.ic_tab_card
import moneybook.shared.generated.resources.ic_tab_ledger
import moneybook.shared.generated.resources.ic_tab_recurring
import moneybook.shared.generated.resources.ic_tab_statistics
import moneybook.shared.generated.resources.tab_asset
import moneybook.shared.generated.resources.tab_card
import moneybook.shared.generated.resources.tab_ledger
import moneybook.shared.generated.resources.tab_recurring
import moneybook.shared.generated.resources.tab_statistics
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource

/** 하단 탭 5개. 순서가 곧 화면 순서다. */
enum class TopLevelDestination(
    val root: Route,
    val label: StringResource,
    val icon: DrawableResource,
) {
    LEDGER(LedgerRoute, Res.string.tab_ledger, Res.drawable.ic_tab_ledger),
    STATISTICS(StatisticsRoute, Res.string.tab_statistics, Res.drawable.ic_tab_statistics),
    ASSET(AssetRoute, Res.string.tab_asset, Res.drawable.ic_tab_asset),
    CARD(CardRoute, Res.string.tab_card, Res.drawable.ic_tab_card),
    RECURRING(RecurringRoute, Res.string.tab_recurring, Res.drawable.ic_tab_recurring),
}
