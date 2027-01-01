package io.github.chsssssss.moneybook

import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import io.github.chsssssss.moneybook.core.navigation.AccountDetailRoute
import io.github.chsssssss.moneybook.core.navigation.AccountEditRoute
import io.github.chsssssss.moneybook.core.navigation.AssetRoute
import io.github.chsssssss.moneybook.core.navigation.CardDetailRoute
import io.github.chsssssss.moneybook.core.navigation.CardEditRoute
import io.github.chsssssss.moneybook.core.navigation.CardPolicyRoute
import io.github.chsssssss.moneybook.core.navigation.CardRoute
import io.github.chsssssss.moneybook.core.navigation.CatalogSearchRoute
import io.github.chsssssss.moneybook.core.navigation.CategoryHistoryRoute
import io.github.chsssssss.moneybook.core.navigation.CategoryManageRoute
import io.github.chsssssss.moneybook.core.navigation.LedgerRoute
import io.github.chsssssss.moneybook.core.navigation.LocalCatalogSearchAvailable
import io.github.chsssssss.moneybook.core.navigation.LocalPaidLocked
import io.github.chsssssss.moneybook.core.navigation.LocalTopBarActions
import io.github.chsssssss.moneybook.core.navigation.RecurringEditRoute
import io.github.chsssssss.moneybook.core.navigation.RecurringRoute
import io.github.chsssssss.moneybook.core.navigation.Route
import io.github.chsssssss.moneybook.core.navigation.SavingsCloseRoute
import io.github.chsssssss.moneybook.core.navigation.SavingsDetailRoute
import io.github.chsssssss.moneybook.core.navigation.SavingsEditRoute
import io.github.chsssssss.moneybook.core.navigation.SavingsRoute
import io.github.chsssssss.moneybook.core.navigation.SearchRoute
import io.github.chsssssss.moneybook.core.navigation.SettingsRoute
import io.github.chsssssss.moneybook.core.navigation.StatisticsRoute
import io.github.chsssssss.moneybook.core.navigation.TaxClassifyRoute
import io.github.chsssssss.moneybook.core.navigation.TaxReviewRoute
import io.github.chsssssss.moneybook.core.navigation.TopBarActionsState
import io.github.chsssssss.moneybook.core.navigation.TopLevelBackStacks
import io.github.chsssssss.moneybook.core.navigation.TransactionEditRoute
import io.github.chsssssss.moneybook.core.navigation.UnlockRoute
import io.github.chsssssss.moneybook.core.navigation.YearEndTaxRoute
import io.github.chsssssss.moneybook.core.navigation.YearEndTaxSettingRoute
import io.github.chsssssss.moneybook.core.navigation.BackGuardState
import io.github.chsssssss.moneybook.core.navigation.LocalBackGuard
import io.github.chsssssss.moneybook.core.navigation.navSavedStateConfiguration
import io.github.chsssssss.moneybook.feature.asset.presentation.AssetScreen
import io.github.chsssssss.moneybook.feature.asset.presentation.detail.AccountDetailScreen
import io.github.chsssssss.moneybook.feature.asset.presentation.edit.AccountEditScreen
import io.github.chsssssss.moneybook.feature.card.presentation.CardScreen
import io.github.chsssssss.moneybook.feature.card.presentation.detail.CardDetailScreen
import io.github.chsssssss.moneybook.feature.card.presentation.edit.CardEditScreen
import io.github.chsssssss.moneybook.feature.card.presentation.policy.CardPolicyScreen
import io.github.chsssssss.moneybook.feature.catalog.presentation.CatalogSearchScreen
import io.github.chsssssss.moneybook.feature.ledger.presentation.LedgerScreen
import io.github.chsssssss.moneybook.feature.ledger.presentation.category.CategoryManageScreen
import io.github.chsssssss.moneybook.feature.ledger.presentation.edit.EntryType
import io.github.chsssssss.moneybook.feature.ledger.presentation.edit.TransactionEditArgs
import io.github.chsssssss.moneybook.feature.ledger.presentation.edit.TransactionEditScreen
import io.github.chsssssss.moneybook.feature.purchase.presentation.UnlockScreen
import io.github.chsssssss.moneybook.feature.recurring.presentation.RecurringScreen
import io.github.chsssssss.moneybook.feature.recurring.presentation.edit.RecurringEditScreen
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.SavingsCloseKind
import io.github.chsssssss.moneybook.feature.savings.presentation.close.SavingsCloseScreen
import io.github.chsssssss.moneybook.feature.savings.presentation.detail.SavingsDetailScreen
import io.github.chsssssss.moneybook.feature.savings.presentation.edit.SavingsEditScreen
import io.github.chsssssss.moneybook.feature.savings.presentation.list.SavingsListScreen
import io.github.chsssssss.moneybook.feature.search.presentation.SearchScreen
import io.github.chsssssss.moneybook.feature.settings.presentation.SettingsScreen
import io.github.chsssssss.moneybook.feature.statistics.presentation.StatisticsScreen
import io.github.chsssssss.moneybook.feature.statistics.presentation.category.CategoryHistoryArgs
import io.github.chsssssss.moneybook.feature.statistics.presentation.category.CategoryHistoryScreen
import io.github.chsssssss.moneybook.feature.yearend.presentation.YearEndTaxScreen
import io.github.chsssssss.moneybook.feature.yearend.presentation.classify.TaxClassifyScreen
import io.github.chsssssss.moneybook.feature.yearend.presentation.review.TaxReviewScreen
import io.github.chsssssss.moneybook.feature.yearend.presentation.setting.YearEndTaxSettingScreen
import kotlinx.datetime.LocalDate
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.action_back
import moneybook.shared.generated.resources.action_search
import moneybook.shared.generated.resources.action_settings
import moneybook.shared.generated.resources.ic_arrow_back
import moneybook.shared.generated.resources.ic_search
import moneybook.shared.generated.resources.ic_settings
import moneybook.shared.generated.resources.title_account_add
import moneybook.shared.generated.resources.title_account_detail
import moneybook.shared.generated.resources.title_account_edit
import moneybook.shared.generated.resources.title_card_add
import moneybook.shared.generated.resources.title_card_detail
import moneybook.shared.generated.resources.title_card_edit
import moneybook.shared.generated.resources.title_card_payment_add
import moneybook.shared.generated.resources.title_card_policy
import moneybook.shared.generated.resources.title_catalog_search
import moneybook.shared.generated.resources.title_categories
import moneybook.shared.generated.resources.title_category_history
import moneybook.shared.generated.resources.title_recurring_add
import moneybook.shared.generated.resources.title_recurring_edit
import moneybook.shared.generated.resources.title_refund_add
import moneybook.shared.generated.resources.title_savings
import moneybook.shared.generated.resources.title_savings_add
import moneybook.shared.generated.resources.title_savings_detail
import moneybook.shared.generated.resources.title_savings_maturity
import moneybook.shared.generated.resources.title_savings_termination
import moneybook.shared.generated.resources.title_search
import moneybook.shared.generated.resources.title_settings
import moneybook.shared.generated.resources.title_transaction_add
import moneybook.shared.generated.resources.title_transaction_edit
import moneybook.shared.generated.resources.title_unlock
import moneybook.shared.generated.resources.title_tax_review
import moneybook.shared.generated.resources.title_year_end_tax
import moneybook.shared.generated.resources.title_year_end_tax_classify
import moneybook.shared.generated.resources.title_year_end_tax_setting
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * 앱 골격: 상단 바(검색·설정) + 하단 탭 5개 + 탭별 백스택(Navigation 3, ADR-0003).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoneybookNavigation(
    newEntryRequested: Boolean,
    onNewEntryOpened: () -> Unit,
    unlockRequested: Boolean,
    onUnlockOpened: () -> Unit,
    /** 유료 기능이 잠겨 있는지(ADR-0022). */
    isPaidLocked: Boolean,
    /** 찾을 수 있는 실제 카드 상품이 있는지. */
    isCatalogSearchAvailable: Boolean,
    modifier: Modifier = Modifier,
) {
    var currentTabName by rememberSaveable { mutableStateOf(TopLevelDestination.LEDGER.name) }

    // 탭 수가 고정이므로 같은 순서로 항상 호출된다.
    val backStacks: Map<TopLevelDestination, NavBackStack<NavKey>> =
        TopLevelDestination.entries.associateWith { tab ->
            rememberNavBackStack(navSavedStateConfiguration, tab.root)
        }
    val navigator = remember(backStacks) {
        TopLevelBackStacks(
            stacks = backStacks,
            startTab = TopLevelDestination.LEDGER,
            currentTabProvider = { TopLevelDestination.valueOf(currentTabName) },
            onTabChange = { currentTabName = it.name },
        )
    }

    // 기록 알림을 누르면 보던 화면 위에 새 거래 입력을 연다(뒤로 가면 보던 화면으로).
    LaunchedEffect(newEntryRequested) {
        if (newEntryRequested) {
            navigator.navigateIfAbsent(TransactionEditRoute())
            onNewEntryOpened()
        }
    }

    LaunchedEffect(unlockRequested) {
        if (unlockRequested) {
            navigator.navigateIfAbsent(UnlockRoute)
            onUnlockOpened()
        }
    }

    // 탭마다 데코레이터(상태 저장소·ViewModel 저장소)를 따로 두어, 보이지 않는 탭의 화면 상태도 유지한다.
    val entriesByTab: Map<TopLevelDestination, List<NavEntry<NavKey>>> =
        TopLevelDestination.entries.associateWith { tab ->
            val saveableDecorator = rememberSaveableStateHolderNavEntryDecorator<NavKey>(rememberSaveableStateHolder())
            val viewModelDecorator = rememberViewModelStoreNavEntryDecorator<NavKey>()
            rememberDecoratedNavEntries(
                backStack = backStacks.getValue(tab),
                // 목록을 매번 새로 만들면 NavDisplay가 화면이 바뀐 줄 알고 전환을 다시 시작하므로 기억해 둔다.
                entryDecorators = remember(saveableDecorator, viewModelDecorator) {
                    listOf(OpaqueScreenDecorator, saveableDecorator, viewModelDecorator)
                },
                entryProvider = moneybookEntryProvider(tab, navigator),
            )
        }

    val currentTab = navigator.currentTab
    val currentKey = navigator.currentStack.last()
    val isTabRoot = navigator.currentStack.size == 1

    val topBarActions = remember { TopBarActionsState() }
    val backGuard = remember { BackGuardState() }
    // 입력 중인 화면이 가로채면(버릴까요? 확인) 닫지 않는다.
    val goBack: () -> Unit = { if (!backGuard.intercept(currentKey)) navigator.goBack() }

    CompositionLocalProvider(
        LocalTopBarActions provides topBarActions,
        LocalBackGuard provides backGuard,
        LocalPaidLocked provides isPaidLocked,
        LocalCatalogSearchAvailable provides isCatalogSearchAvailable,
    ) {
        Scaffold(
            modifier = modifier,
            topBar = {
                CenterAlignedTopAppBar(
                    title = { Text(stringResource(titleOf(if (isPaidLocked && isPaidRoute(currentKey)) UnlockRoute else currentKey, currentTab))) },
                    navigationIcon = {
                        if (!isTabRoot) {
                            IconButton(onClick = goBack) {
                                Icon(painterResource(Res.drawable.ic_arrow_back), stringResource(Res.string.action_back))
                            }
                        }
                    },
                    actions = {
                        if (!isTabRoot && topBarActions.owner == currentKey) {
                            topBarActions.content?.invoke(this)
                        }
                        if (isTabRoot) {
                            IconButton(onClick = { navigator.navigate(SearchRoute) }) {
                                Icon(painterResource(Res.drawable.ic_search), stringResource(Res.string.action_search))
                            }
                            IconButton(onClick = { navigator.navigate(SettingsRoute) }) {
                                Icon(painterResource(Res.drawable.ic_settings), stringResource(Res.string.action_settings))
                            }
                        }
                    },
                )
            },
            bottomBar = {
                // 입력·수정 화면에서는 탭바를 숨겨 키패드·폼 자리를 넓힌다(뒤로 가기로 돌아간다).
                if (!isFormRoute(currentKey)) {
                    // 기본 높이(80dp)는 iOS 홈 표시줄 여백까지 더해지면 두꺼워 보여 줄인다. 아래 여백 부분도 같은 색으로 칠한다.
                    Surface(color = NavigationBarDefaults.containerColor) {
                        NavigationBar(
                            windowInsets = WindowInsets(0, 0, 0, 0),
                            modifier = Modifier.navigationBarsPadding().height(NAVIGATION_BAR_HEIGHT),
                        ) {
                            TopLevelDestination.entries.forEach { tab ->
                                NavigationBarItem(
                                    selected = tab == currentTab,
                                    onClick = { navigator.selectTab(tab) },
                                    icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                                    label = {
                                        // 탭바 높이가 고정이라 아주 큰 글씨(시스템 200%)에서는 이름이 두 줄로 넘쳐 아이콘을 덮는다.
                                        // 탭 이름만 글씨 배율을 NAVIGATION_LABEL_MAX_FONT_SCALE까지로 묶고 한 줄로 둔다.
                                        val density = LocalDensity.current
                                        CompositionLocalProvider(
                                            LocalDensity provides Density(
                                                density.density,
                                                density.fontScale.coerceAtMost(NAVIGATION_LABEL_MAX_FONT_SCALE),
                                            ),
                                        ) {
                                            Text(stringResource(tab.label), maxLines = 1, softWrap = false)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Box(Modifier.fillMaxSize().padding(innerPadding)) {
                NavDisplay(
                    entries = navigator.visibleTabs.flatMap { entriesByTab.getValue(it) },
                    onBack = goBack,
                )
            }
        }
    }
}

/**
 * 모든 화면에 불투명한 바탕을 깐다. 화면 전환 중에는 이전 화면과 새 화면이 함께 그려지는데(iOS는 이전 화면이 왼쪽에 남는다)
 * 바탕이 없으면 이전 화면이 비쳐 글자가 겹친다. [Surface]는 아래 화면으로 터치가 새는 것도 막는다.
 */
private val OpaqueScreenDecorator = NavEntryDecorator<NavKey> { entry ->
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        // Surface는 최소 크기를 안쪽에 넘기므로 Box로 한 번 감싸 화면 배치가 바뀌지 않게 한다.
        Box { entry.Content() }
    }
}

/** 탭 이름을 contentKey에 넣어, 같은 화면(예: 설정)이 여러 탭에 열려도 상태 키가 겹치지 않게 한다. */
private fun moneybookEntryProvider(
    tab: TopLevelDestination,
    navigator: TopLevelBackStacks<TopLevelDestination, NavKey>,
): (NavKey) -> NavEntry<NavKey> =
    entryProvider {
        val key: (NavKey) -> Any = { "${tab.name}/$it" }
        val openUnlock = { navigator.navigate(UnlockRoute) }
        entry<LedgerRoute>(clazzContentKey = key) {
            LedgerScreen(
                onAddTransaction = { date -> navigator.navigate(TransactionEditRoute(date = date?.toString())) },
                onTransactionClick = { navigator.navigate(TransactionEditRoute(transactionId = it)) },
                isPaidLocked = LocalPaidLocked.current,
                onOpenUnlock = openUnlock,
            )
        }
        entry<StatisticsRoute>(clazzContentKey = key) {
            StatisticsScreen(
                onOpenYearEndTax = { navigator.navigate(YearEndTaxRoute(it)) },
                onOpenCategory = { id, from, to -> navigator.navigate(CategoryHistoryRoute(id, from.toString(), to.toString())) },
                isPaidLocked = LocalPaidLocked.current,
            )
        }
        entry<CategoryHistoryRoute>(clazzContentKey = key) { route ->
            CategoryHistoryScreen(
                args = CategoryHistoryArgs(route.categoryId, LocalDate.parse(route.from), LocalDate.parse(route.to)),
                onTransactionClick = { navigator.navigate(TransactionEditRoute(transactionId = it)) },
            )
        }
        entry<YearEndTaxRoute>(clazzContentKey = key) { route ->
            PaidScreen {
                YearEndTaxScreen(
                    year = route.year,
                    onOpenSetting = { navigator.navigate(YearEndTaxSettingRoute(it)) },
                    onOpenClassify = { navigator.navigate(TaxClassifyRoute) },
                    onOpenReview = { navigator.navigate(TaxReviewRoute(it)) },
                    onDiscard = { navigator.goBack() },
                    topBarKey = route,
                )
            }
        }
        entry<YearEndTaxSettingRoute>(clazzContentKey = key) { route ->
            PaidScreen { YearEndTaxSettingScreen(year = route.year, onDone = { navigator.goBack() }, topBarKey = route) }
        }
        entry<TaxClassifyRoute>(clazzContentKey = key) { PaidScreen { TaxClassifyScreen() } }
        entry<TaxReviewRoute>(clazzContentKey = key) { route ->
            PaidScreen { TaxReviewScreen(year = route.year, onDone = { navigator.goBack() }) }
        }
        entry<AssetRoute>(clazzContentKey = key) {
            AssetScreen(
                onAccountClick = { navigator.navigate(AccountDetailRoute(it)) },
                onAddAccount = { navigator.navigate(AccountEditRoute()) },
                onSetBalance = { navigator.navigate(AccountDetailRoute(it, openAdjust = true)) },
                onOpenSavings = { navigator.navigate(SavingsRoute) },
                isPaidLocked = LocalPaidLocked.current,
            )
        }
        entry<SavingsRoute>(clazzContentKey = key) {
            PaidScreen {
                SavingsListScreen(
                    onSavingsClick = { navigator.navigate(SavingsDetailRoute(it)) },
                    onAddSavings = { navigator.navigate(SavingsEditRoute) },
                )
            }
        }
        entry<SavingsEditRoute>(clazzContentKey = key) {
            PaidScreen { SavingsEditScreen(onDone = { navigator.goBack() }) }
        }
        // 이미 등록한 예적금은 기록이라 잠겨도 상세와 만기·해지를 열어 둔다(자산 탭의 계좌에서 들어온다).
        entry<SavingsDetailRoute>(clazzContentKey = key) { route ->
            SavingsDetailScreen(
                productId = route.productId,
                onMature = { navigator.navigate(SavingsCloseRoute(route.productId, SavingsCloseKind.MATURITY.name)) },
                onTerminate = {
                    navigator.navigate(SavingsCloseRoute(route.productId, SavingsCloseKind.EARLY_TERMINATION.name))
                },
            )
        }
        entry<SavingsCloseRoute>(clazzContentKey = key) { route ->
            SavingsCloseScreen(
                productId = route.productId,
                kind = SavingsCloseKind.valueOf(route.kind),
                onDone = { navigator.goBack() },
            )
        }
        entry<CardRoute>(clazzContentKey = key) {
            val isPaidLocked = LocalPaidLocked.current
            val cardAddRoute = cardAddRoute(isPaidLocked, LocalCatalogSearchAvailable.current)
            CardScreen(
                onCardClick = { navigator.navigate(CardDetailRoute(it)) },
                onAddCard = { navigator.navigate(cardAddRoute) },
                isPaidLocked = isPaidLocked,
                onOpenUnlock = openUnlock,
            )
        }
        entry<CardDetailRoute>(clazzContentKey = key) { route ->
            CardDetailScreen(
                cardId = route.cardId,
                onEdit = { navigator.navigate(CardEditRoute(route.cardId)) },
                onEditPolicy = { navigator.navigate(CardPolicyRoute(route.cardId)) },
                onPay = { navigator.navigate(TransactionEditRoute(payCardId = route.cardId)) },
                onTransactionClick = { navigator.navigate(TransactionEditRoute(transactionId = it)) },
                onDone = { navigator.goBack() },
                topBarKey = route,
                isPaidLocked = LocalPaidLocked.current,
                onOpenUnlock = openUnlock,
            )
        }
        entry<CardPolicyRoute>(clazzContentKey = key) { route ->
            PaidScreen { CardPolicyScreen(cardId = route.cardId, onDone = { navigator.goBack() }) }
        }
        entry<CardEditRoute>(clazzContentKey = key) { route ->
            CardEditScreen(cardId = route.cardId, catalogProductId = route.catalogProductId, onDone = { navigator.goBack() })
        }
        entry<CatalogSearchRoute>(clazzContentKey = key) {
            PaidScreen {
                CatalogSearchScreen(
                    onSelect = { navigator.replace(CardEditRoute(catalogProductId = it)) },
                    onDirect = { navigator.replace(CardEditRoute()) },
                )
            }
        }
        entry<RecurringRoute>(clazzContentKey = key) {
            RecurringScreen(
                onRuleClick = { navigator.navigate(RecurringEditRoute(it)) },
                onAddRule = { navigator.navigate(RecurringEditRoute()) },
            )
        }
        entry<RecurringEditRoute>(clazzContentKey = key) { route ->
            RecurringEditScreen(ruleId = route.ruleId, onDone = { navigator.goBack() }, topBarKey = route)
        }
        entry<SearchRoute>(clazzContentKey = key) {
            PaidScreen { SearchScreen(onTransactionClick = { navigator.navigate(TransactionEditRoute(transactionId = it)) }) }
        }
        entry<SettingsRoute>(clazzContentKey = key) {
            SettingsScreen(onManageCategories = { navigator.navigate(CategoryManageRoute) }, onOpenUnlock = openUnlock)
        }
        entry<UnlockRoute>(clazzContentKey = key) { UnlockScreen() }
        entry<CategoryManageRoute>(clazzContentKey = key) { CategoryManageScreen() }
        entry<TransactionEditRoute>(clazzContentKey = key) { route ->
            val isPaidLocked = LocalPaidLocked.current
            val cardAddRoute = cardAddRoute(isPaidLocked, LocalCatalogSearchAvailable.current)
            TransactionEditScreen(
                args = TransactionEditArgs(
                    transactionId = route.transactionId,
                    copyFromId = route.copyFromId,
                    refundOfId = route.refundOfId,
                    payCardId = route.payCardId,
                    date = route.date?.let(LocalDate::parse),
                    presetType = route.presetType?.let { name -> EntryType.entries.firstOrNull { it.name == name } },
                    presetAccountId = route.presetAccountId,
                ),
                onDone = { navigator.goBack() },
                // 복사·환불은 지금 화면을 닫고 새 입력 화면을 연다(뒤로 가면 목록으로).
                onCopy = {
                    navigator.goBack()
                    navigator.navigate(TransactionEditRoute(copyFromId = it))
                },
                onRefund = {
                    navigator.goBack()
                    navigator.navigate(TransactionEditRoute(refundOfId = it))
                },
                onAddAccount = { navigator.navigate(AccountEditRoute()) },
                onAddCard = { navigator.navigate(cardAddRoute) },
                topBarKey = route,
            )
        }
        entry<AccountDetailRoute>(clazzContentKey = key) { route ->
            AccountDetailScreen(
                accountId = route.accountId,
                openAdjust = route.openAdjust,
                onEdit = { navigator.navigate(AccountEditRoute(route.accountId)) },
                onTransfer = {
                    navigator.navigate(
                        TransactionEditRoute(presetType = EntryType.TRANSFER.name, presetAccountId = route.accountId),
                    )
                },
                onTransactionClick = { navigator.navigate(TransactionEditRoute(transactionId = it)) },
                onOpenSavings = { navigator.navigate(SavingsDetailRoute(it)) },
            )
        }
        entry<AccountEditRoute>(clazzContentKey = key) { route ->
            AccountEditScreen(accountId = route.accountId, onDone = { navigator.goBack() })
        }
    }

/** 유료 화면. 잠겨 있으면 같은 자리에 결제 안내를 보여 주고, 결제하면 바로 [content]로 바뀐다. */
@Composable
private fun PaidScreen(content: @Composable () -> Unit) {
    if (LocalPaidLocked.current) UnlockScreen() else content()
}

/** 통째로 유료인 화면. [PaidScreen]으로 감싼 화면과 같게 유지한다. */
private fun isPaidRoute(key: NavKey): Boolean = when (key) {
    SearchRoute, SavingsRoute, SavingsEditRoute, CatalogSearchRoute, is CardPolicyRoute,
    is YearEndTaxRoute, is YearEndTaxSettingRoute, TaxClassifyRoute, is TaxReviewRoute,
    -> true
    else -> false
}

/** 카드 상품 검색은 유료라 잠겨 있으면 직접 등록으로 바로 간다. 찾을 상품이 없을 때도 같다. */
private fun cardAddRoute(isPaidLocked: Boolean, isCatalogSearchAvailable: Boolean): Route =
    if (isPaidLocked || !isCatalogSearchAvailable) CardEditRoute() else CatalogSearchRoute

/** 탭바를 숨기는 입력·수정 화면. */
private fun isFormRoute(key: NavKey): Boolean = when (key) {
    is TransactionEditRoute, is AccountEditRoute, is CardEditRoute, is RecurringEditRoute,
    SavingsEditRoute, is SavingsCloseRoute, is YearEndTaxSettingRoute, is TaxReviewRoute,
    -> true
    else -> false
}

private fun titleOf(key: NavKey, tab: TopLevelDestination): StringResource = when (val route = key as Route) {
    SearchRoute -> Res.string.title_search
    is CategoryHistoryRoute -> Res.string.title_category_history
    CategoryManageRoute -> Res.string.title_categories
    is AccountDetailRoute -> Res.string.title_account_detail
    is TransactionEditRoute -> when {
        route.transactionId != null -> Res.string.title_transaction_edit
        route.refundOfId != null -> Res.string.title_refund_add
        route.payCardId != null -> Res.string.title_card_payment_add
        else -> Res.string.title_transaction_add
    }
    is AccountEditRoute -> if (route.accountId == null) Res.string.title_account_add else Res.string.title_account_edit
    is CardDetailRoute -> Res.string.title_card_detail
    is CardPolicyRoute -> Res.string.title_card_policy
    is CardEditRoute -> if (route.cardId == null) Res.string.title_card_add else Res.string.title_card_edit
    CatalogSearchRoute -> Res.string.title_catalog_search
    is RecurringEditRoute -> if (route.ruleId == null) Res.string.title_recurring_add else Res.string.title_recurring_edit
    SavingsRoute -> Res.string.title_savings
    SavingsEditRoute -> Res.string.title_savings_add
    is SavingsDetailRoute -> Res.string.title_savings_detail
    is SavingsCloseRoute -> when (route.kind) {
        SavingsCloseKind.EARLY_TERMINATION.name -> Res.string.title_savings_termination
        else -> Res.string.title_savings_maturity
    }
    is YearEndTaxRoute -> Res.string.title_year_end_tax
    is YearEndTaxSettingRoute -> Res.string.title_year_end_tax_setting
    TaxClassifyRoute -> Res.string.title_year_end_tax_classify
    is TaxReviewRoute -> Res.string.title_tax_review
    SettingsRoute -> Res.string.title_settings
    UnlockRoute -> Res.string.title_unlock
    LedgerRoute, StatisticsRoute, AssetRoute, CardRoute, RecurringRoute -> tab.label
}

private const val NAVIGATION_LABEL_MAX_FONT_SCALE = 1.3f
private val NAVIGATION_BAR_HEIGHT = 68.dp
