package io.github.chsssssss.moneybook.di

import io.github.chsssssss.moneybook.AppViewModel
import io.github.chsssssss.moneybook.core.database.AppDatabase
import io.github.chsssssss.moneybook.core.database.RoomTransactionRunner
import io.github.chsssssss.moneybook.core.database.createAppDatabase
import io.github.chsssssss.moneybook.core.datetime.CurrentDate
import io.github.chsssssss.moneybook.core.navigation.NewEntryRequests
import io.github.chsssssss.moneybook.core.navigation.UnlockRequests
import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.core.util.TransactionRunner
import io.github.chsssssss.moneybook.core.util.UuidIdGenerator
import io.github.chsssssss.moneybook.feature.asset.data.repository.RoomAccountRepository
import io.github.chsssssss.moneybook.feature.asset.domain.repository.AccountRepository
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.AdjustBalanceUseCase
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.GetAccountUseCase
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.ObserveAccountDetailUseCase
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.ObserveAccountOverviewUseCase
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.ObserveAssetSummaryUseCase
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.ObserveMonthlyFlowUseCase
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.SaveAccountUseCase
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.SetAccountActiveUseCase
import io.github.chsssssss.moneybook.feature.asset.presentation.AssetViewModel
import io.github.chsssssss.moneybook.feature.asset.presentation.detail.AccountDetailArgs
import io.github.chsssssss.moneybook.feature.asset.presentation.detail.AccountDetailViewModel
import io.github.chsssssss.moneybook.feature.asset.presentation.edit.AccountEditArgs
import io.github.chsssssss.moneybook.feature.asset.presentation.edit.AccountEditViewModel
import io.github.chsssssss.moneybook.feature.card.data.repository.CardPaymentSource
import io.github.chsssssss.moneybook.feature.catalog.data.local.ResourceBundledCatalogSource
import io.github.chsssssss.moneybook.feature.catalog.data.remote.CatalogConfig
import io.github.chsssssss.moneybook.feature.catalog.data.remote.JsonCatalogDecoder
import io.github.chsssssss.moneybook.feature.catalog.data.remote.KtorCatalogRemoteSource
import io.github.chsssssss.moneybook.feature.catalog.domain.repository.BundledCatalogSource
import io.github.chsssssss.moneybook.feature.catalog.domain.repository.CatalogRemoteSource
import io.github.chsssssss.moneybook.feature.catalog.domain.service.CatalogVerifier
import io.github.chsssssss.moneybook.feature.catalog.domain.usecase.CheckCatalogUpdateUseCase
import io.github.chsssssss.moneybook.feature.catalog.domain.usecase.GetCatalogCardUseCase
import io.github.chsssssss.moneybook.feature.catalog.domain.usecase.ObserveCatalogSearchAvailableUseCase
import io.github.chsssssss.moneybook.feature.catalog.domain.usecase.SearchCatalogUseCase
import io.github.chsssssss.moneybook.feature.catalog.presentation.CatalogSearchViewModel
import io.github.chsssssss.moneybook.feature.catalog.domain.usecase.LoadBundledCatalogUseCase
import io.github.chsssssss.moneybook.feature.catalog.domain.usecase.ObserveCatalogMetadataUseCase
import io.github.chsssssss.moneybook.feature.statistics.presentation.category.CategoryHistoryArgs
import io.github.chsssssss.moneybook.feature.statistics.presentation.category.CategoryHistoryViewModel
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.github.chsssssss.moneybook.feature.catalog.data.repository.RoomCatalogRepository
import io.github.chsssssss.moneybook.feature.catalog.domain.repository.CatalogDecoder
import io.github.chsssssss.moneybook.feature.catalog.domain.repository.CatalogRepository
import io.github.chsssssss.moneybook.feature.card.data.repository.RoomCardRepository
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.RecurringSavingsPaymentRules
import io.github.chsssssss.moneybook.feature.savings.data.repository.RoomSavingsRepository
import io.github.chsssssss.moneybook.feature.savings.domain.repository.SavingsPaymentRules
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.CloseSavingsUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.EstimateSavingsUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.ObserveSavingsAccountOptionsUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.ObserveSavingsSummariesUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.ObserveSavingsSummaryUseCase
import io.github.chsssssss.moneybook.feature.savings.presentation.close.SavingsCloseArgs
import io.github.chsssssss.moneybook.feature.savings.presentation.close.SavingsCloseViewModel
import io.github.chsssssss.moneybook.feature.savings.presentation.detail.SavingsDetailArgs
import io.github.chsssssss.moneybook.feature.savings.presentation.detail.SavingsDetailViewModel
import io.github.chsssssss.moneybook.feature.savings.presentation.edit.SavingsEditViewModel
import io.github.chsssssss.moneybook.feature.savings.presentation.list.SavingsListViewModel
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.GetSavingsProductUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.ObserveSavingsProductsUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.RegisterSavingsUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.repository.SavingsRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.PaymentCardSource
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetNextDayStartUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetPerformanceTagUseCase
import io.github.chsssssss.moneybook.feature.card.domain.repository.CardRepository
import io.github.chsssssss.moneybook.feature.card.domain.usecase.AddPerformanceAdjustmentUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.DeletePerformanceAdjustmentUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.GetCardUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.ObserveCardAccountsUseCase
import io.github.chsssssss.moneybook.feature.card.presentation.CardViewModel
import io.github.chsssssss.moneybook.feature.card.presentation.detail.CardDetailArgs
import io.github.chsssssss.moneybook.feature.card.presentation.detail.CardDetailViewModel
import io.github.chsssssss.moneybook.feature.card.presentation.policy.CardPolicyArgs
import io.github.chsssssss.moneybook.feature.card.presentation.policy.CardPolicyViewModel
import io.github.chsssssss.moneybook.feature.card.domain.usecase.GetCardPoliciesUseCase
import io.github.chsssssss.moneybook.feature.card.presentation.edit.CardEditArgs
import io.github.chsssssss.moneybook.feature.card.presentation.edit.CardEditViewModel
import io.github.chsssssss.moneybook.feature.card.domain.usecase.ObserveCardDetailUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SuggestCardPaymentUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CardPaymentSuggestions
import io.github.chsssssss.moneybook.feature.card.domain.usecase.ObserveCardOverviewUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SaveCardPolicyUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SaveCardUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.EnsureDefaultCardsUseCase
import io.github.chsssssss.moneybook.feature.card.domain.model.DefaultCardNames
import io.github.chsssssss.moneybook.feature.card.presentation.ResourceDefaultCardNames
import io.github.chsssssss.moneybook.feature.card.domain.usecase.RecordDueCardPaymentsUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SetCardActiveUseCase
import io.github.chsssssss.moneybook.feature.ledger.data.repository.RoomCategoryRepository
import io.github.chsssssss.moneybook.feature.ledger.data.repository.RoomTransactionRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.model.DefaultCategoryNames
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CategoryRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.TransactionRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.DeleteTransactionUseCase
import io.github.chsssssss.moneybook.feature.yearend.data.repository.RoomYearEndTaxRepository
import io.github.chsssssss.moneybook.feature.yearend.domain.repository.YearEndTaxRepository
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.GetYearEndTaxSettingUseCase
import io.github.chsssssss.moneybook.feature.yearend.domain.repository.TaxPurposeReaderSource
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.ObserveTaxPurposeReaderUseCase
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.ObserveTaxReviewUseCase
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.SaveTaxReceiptUseCase
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.SaveTaxReviewUseCase
import io.github.chsssssss.moneybook.feature.yearend.presentation.review.TaxReviewArgs
import io.github.chsssssss.moneybook.feature.yearend.presentation.review.TaxReviewViewModel
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.ObserveTaxClassificationUseCase
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.ObserveYearEndTaxUseCase
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.SaveYearEndTaxSettingUseCase
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.SetCategoryTaxRuleUseCase
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.SetSubscriptionAccountUseCase
import io.github.chsssssss.moneybook.feature.yearend.presentation.YearEndTaxArgs
import io.github.chsssssss.moneybook.feature.yearend.presentation.YearEndTaxViewModel
import io.github.chsssssss.moneybook.feature.yearend.presentation.classify.TaxClassifyViewModel
import io.github.chsssssss.moneybook.feature.yearend.presentation.setting.YearEndTaxSettingArgs
import io.github.chsssssss.moneybook.feature.yearend.presentation.setting.YearEndTaxSettingViewModel
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.EnsureDefaultCategoriesUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetRefundableAmountUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetTodayUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetTransactionUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerReferenceDataUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.MoveCategoryUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveCategoriesUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerMonthUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveRecordedPeriodsUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SaveCategoryUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SetCategoryActiveUseCase
import io.github.chsssssss.moneybook.feature.ledger.presentation.category.CategoryManageViewModel
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveSpendingSummaryUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveTransactionHistoryUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ReadCaptureUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SaveTransactionUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveMultiEntryReaderUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SubmitTransactionUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SubmitTransactionsUseCase
import io.github.chsssssss.moneybook.feature.ledger.presentation.multi.MultiEntryViewModel
import io.github.chsssssss.moneybook.feature.ledger.presentation.LedgerViewModel
import io.github.chsssssss.moneybook.feature.ledger.presentation.edit.TransactionEditArgs
import io.github.chsssssss.moneybook.feature.ledger.presentation.edit.TransactionEditViewModel
import io.github.chsssssss.moneybook.feature.ledger.presentation.ResourceDefaultCategoryNames
import io.github.chsssssss.moneybook.feature.settings.data.backup.JsonBackupCodec
import io.github.chsssssss.moneybook.feature.settings.data.backup.RoomBackupStore
import io.github.chsssssss.moneybook.feature.settings.data.repository.RoomSettingsRepository
import io.github.chsssssss.moneybook.feature.settings.domain.repository.BackupCodec
import io.github.chsssssss.moneybook.feature.settings.domain.repository.BackupStore
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.CreateBackupUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.CsvLabelProvider
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ExportBackupFileUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ExportTransactionsCsvUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ImportBackupFileUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.RestoreBackupUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.repository.EntryReminderTextProvider
import io.github.chsssssss.moneybook.feature.settings.domain.repository.SettingsRepository
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.IsEntryReminderDueUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.IsNotificationPermittedUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ObserveEntryReminderUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ObserveMonthStartDayUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ObserveThemeModeUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.SetEntryReminderEnabledUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.SetEntryReminderTimeUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.SetMonthStartDayUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.SetThemeModeUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.SyncEntryReminderUseCase
import io.github.chsssssss.moneybook.feature.settings.presentation.DataViewModel
import io.github.chsssssss.moneybook.feature.settings.presentation.ResourceCsvLabels
import io.github.chsssssss.moneybook.feature.settings.presentation.ResourceEntryReminderText
import io.github.chsssssss.moneybook.feature.settings.presentation.SettingsViewModel
import kotlin.time.Clock
import kotlinx.datetime.TimeZone
import io.github.chsssssss.moneybook.feature.search.domain.usecase.SearchTransactionsUseCase
import io.github.chsssssss.moneybook.feature.search.presentation.SearchViewModel
import io.github.chsssssss.moneybook.feature.statistics.domain.usecase.ObserveExpenseOriginsUseCase
import io.github.chsssssss.moneybook.feature.statistics.domain.usecase.ObserveMonthlyStatisticsUseCase
import io.github.chsssssss.moneybook.feature.statistics.domain.usecase.ObserveYearlyStatisticsUseCase
import io.github.chsssssss.moneybook.feature.statistics.presentation.StatisticsViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.module.dsl.viewModel
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.LinkedScheduleReleaser
import io.github.chsssssss.moneybook.feature.purchase.data.NoPurchaseStore
import io.github.chsssssss.moneybook.feature.purchase.data.NoUnlockCopy
import io.github.chsssssss.moneybook.feature.purchase.domain.repository.PurchaseStore
import io.github.chsssssss.moneybook.feature.purchase.domain.repository.UnlockCopy
import io.github.chsssssss.moneybook.feature.purchase.domain.service.UnlockTracker
import io.github.chsssssss.moneybook.feature.purchase.domain.usecase.GetPurchaseOfferUseCase
import io.github.chsssssss.moneybook.feature.purchase.domain.usecase.ObserveUnlockStatusUseCase
import io.github.chsssssss.moneybook.feature.purchase.domain.usecase.PurchaseUnlockUseCase
import io.github.chsssssss.moneybook.feature.purchase.domain.usecase.RefreshUnlockUseCase
import io.github.chsssssss.moneybook.feature.purchase.domain.usecase.RestorePurchaseUseCase
import io.github.chsssssss.moneybook.feature.purchase.presentation.UnlockViewModel
import io.github.chsssssss.moneybook.feature.recurring.data.repository.RoomRecurringRepository
import io.github.chsssssss.moneybook.feature.recurring.domain.repository.RecurringRepository
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.CatchUpSchedulesUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ConfirmScheduledUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.EditOccurrenceUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.GetRecurringRuleUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ObserveRecurringOverviewUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ObserveScheduledPeriodUseCase
import io.github.chsssssss.moneybook.feature.recurring.presentation.RecurringViewModel
import io.github.chsssssss.moneybook.feature.recurring.presentation.edit.RecurringEditArgs
import io.github.chsssssss.moneybook.feature.recurring.presentation.edit.RecurringEditViewModel
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ObserveRecurringRulesUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.SaveRecurringRuleUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.SetRuleStatusUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.SkipScheduledUseCase
import org.koin.dsl.bind
import org.koin.dsl.binds
import org.koin.dsl.module

/** Clock.System·현재 시간대는 여기서만 만든다(테스트에서 고정 가능하게). */
val coreModule = module {
    single<Clock> { Clock.System }
    factory<TimeZone> { TimeZone.currentSystemDefault() }
    single { CurrentDate(get()) { get<TimeZone>() } }
    single<IdGenerator> { UuidIdGenerator() }
}

/** 플랫폼 모듈이 제공하는 `RoomDatabase.Builder<AppDatabase>`로 DB를 만든다. */
val databaseModule = module {
    single<AppDatabase> { createAppDatabase(get()) }
    single { get<AppDatabase>().appSettingsDao() }
    single { get<AppDatabase>().accountDao() }
    single { get<AppDatabase>().categoryDao() }
    single { get<AppDatabase>().ledgerTransactionDao() }
    single { get<AppDatabase>().recurringRuleDao() }
    single { get<AppDatabase>().scheduledTransactionDao() }
    single { get<AppDatabase>().userCardDao() }
    single { get<AppDatabase>().cardPerformanceDao() }
    single { get<AppDatabase>().catalogDao() }
    single { get<AppDatabase>().savingsProductDao() }
    single { get<AppDatabase>().yearEndTaxDao() }
    singleOf(::RoomTransactionRunner) bind TransactionRunner::class
}

val assetModule = module {
    singleOf(::RoomAccountRepository) bind AccountRepository::class
    factoryOf(::ObserveAssetSummaryUseCase)
    factoryOf(::ObserveAccountOverviewUseCase)
    factoryOf(::ObserveMonthlyFlowUseCase)
    factoryOf(::GetAccountUseCase)
    factoryOf(::SaveAccountUseCase)
    factoryOf(::SetAccountActiveUseCase)
    viewModelOf(::AssetViewModel)
    factoryOf(::ObserveAccountDetailUseCase)
    factoryOf(::AdjustBalanceUseCase)
    viewModel { (args: AccountDetailArgs) -> AccountDetailViewModel(args, get(), get(), get(), get(), get()) }
    viewModel { (args: AccountEditArgs) -> AccountEditViewModel(args.accountId, get(), get(), get(), get()) }
}

val ledgerModule = module {
    singleOf(::RoomCategoryRepository) bind CategoryRepository::class
    singleOf(::RoomTransactionRepository) bind TransactionRepository::class
    single<DefaultCategoryNames> { ResourceDefaultCategoryNames() }
    factory {
        val cards = get<CardRepository>()
        SaveTransactionUseCase(get(), get(), get(), get()) { cards.getCards().map { it.toRef() } }
    }
    factoryOf(::GetPerformanceTagUseCase)
    factoryOf(::DeleteTransactionUseCase)
    factoryOf(::EnsureDefaultCategoriesUseCase)
    factoryOf(::SubmitTransactionUseCase)
    factoryOf(::GetTodayUseCase)
    factoryOf(::GetTransactionUseCase)
    factoryOf(::GetRefundableAmountUseCase)
    factoryOf(::ObserveLedgerReferenceDataUseCase)
    factoryOf(::ObserveLedgerMonthUseCase)
    factoryOf(::ObserveRecordedPeriodsUseCase)
    factoryOf(::ObserveTransactionHistoryUseCase)
    // 시간대는 부를 때마다 새로 읽는다(앱이 켜진 채 시간대가 바뀔 수 있다).
    factory { ObserveSpendingSummaryUseCase(get(), get(), get(), timeZone = { get() }) }
    factory { GetNextDayStartUseCase(get(), timeZone = { get() }) }
    factoryOf(::ObserveMultiEntryReaderUseCase)
    factoryOf(::SubmitTransactionsUseCase)
    factoryOf(::ReadCaptureUseCase)
    viewModelOf(::MultiEntryViewModel)
    viewModelOf(::LedgerViewModel)
    factoryOf(::ObserveCategoriesUseCase)
    factoryOf(::SaveCategoryUseCase)
    factoryOf(::SetCategoryActiveUseCase)
    factoryOf(::MoveCategoryUseCase)
    viewModelOf(::CategoryManageViewModel)
    viewModel { (args: TransactionEditArgs) ->
        TransactionEditViewModel(args, get(), get(), get(), get(), get(), get(), get(), get(), get(), get())
    }
}

val recurringModule = module {
    singleOf(::RoomRecurringRepository) binds arrayOf(RecurringRepository::class, LinkedScheduleReleaser::class)
    factoryOf(::ObserveRecurringRulesUseCase)
    factoryOf(::SaveRecurringRuleUseCase)
    factoryOf(::SetRuleStatusUseCase)
    factoryOf(::ConfirmScheduledUseCase)
    factoryOf(::SkipScheduledUseCase)
    factoryOf(::EditOccurrenceUseCase)
    factoryOf(::CatchUpSchedulesUseCase)
    factoryOf(::ObserveRecurringOverviewUseCase)
    factoryOf(::ObserveScheduledPeriodUseCase)
    factoryOf(::GetRecurringRuleUseCase)
    viewModelOf(::RecurringViewModel)
    viewModel { (args: RecurringEditArgs) -> RecurringEditViewModel(args, get(), get(), get(), get(), get(), get(), get()) }
}

val catalogModule = module {
    singleOf(::RoomCatalogRepository) bind CatalogRepository::class
    single<CatalogDecoder> { JsonCatalogDecoder() }
    single { HttpClient { install(HttpTimeout) { requestTimeoutMillis = 20_000 } } }
    single<CatalogRemoteSource> { KtorCatalogRemoteSource(get()) }
    single<BundledCatalogSource> { ResourceBundledCatalogSource() }
    factory { CatalogVerifier(get(), CatalogConfig.APP_VERSION) }
    factoryOf(::LoadBundledCatalogUseCase)
    factoryOf(::CheckCatalogUpdateUseCase)
    factoryOf(::ObserveCatalogMetadataUseCase)
    factoryOf(::SearchCatalogUseCase)
    factoryOf(::ObserveCatalogSearchAvailableUseCase)
    factoryOf(::GetCatalogCardUseCase)
    viewModelOf(::CatalogSearchViewModel)
}

val cardModule = module {
    singleOf(::RoomCardRepository) bind CardRepository::class
    singleOf(::CardPaymentSource) bind PaymentCardSource::class
    factoryOf(::SaveCardUseCase)
    single<DefaultCardNames> { ResourceDefaultCardNames() }
    factoryOf(::EnsureDefaultCardsUseCase)
    factoryOf(::SetCardActiveUseCase)
    factoryOf(::RecordDueCardPaymentsUseCase)
    factoryOf(::SaveCardPolicyUseCase)
    factoryOf(::AddPerformanceAdjustmentUseCase)
    factoryOf(::DeletePerformanceAdjustmentUseCase)
    factoryOf(::ObserveCardOverviewUseCase)
    factoryOf(::ObserveCardDetailUseCase)
    factoryOf(::SuggestCardPaymentUseCase) bind CardPaymentSuggestions::class
    factoryOf(::GetCardUseCase)
    factoryOf(::ObserveCardAccountsUseCase)
    viewModelOf(::CardViewModel)
    viewModel { (args: CardEditArgs) -> CardEditViewModel(args, get(), get(), get(), get(), get()) }
    factoryOf(::GetCardPoliciesUseCase)
    viewModel { (args: CardDetailArgs) -> CardDetailViewModel(args, get(), get(), get(), get(), get(), get()) }
    viewModel { (args: CardPolicyArgs) -> CardPolicyViewModel(args, get(), get(), get()) }
}

val savingsModule = module {
    singleOf(::RoomSavingsRepository) bind SavingsRepository::class
    factory<SavingsPaymentRules> { RecurringSavingsPaymentRules(get(), get(), get(), get()) }
    factoryOf(::ObserveSavingsProductsUseCase)
    factoryOf(::GetSavingsProductUseCase)
    factoryOf(::RegisterSavingsUseCase)
    factoryOf(::CloseSavingsUseCase)
    factoryOf(::ObserveSavingsSummariesUseCase)
    factoryOf(::ObserveSavingsSummaryUseCase)
    factoryOf(::EstimateSavingsUseCase)
    factoryOf(::ObserveSavingsAccountOptionsUseCase)
    viewModelOf(::SavingsListViewModel)
    viewModelOf(::SavingsEditViewModel)
    viewModel { (args: SavingsDetailArgs) -> SavingsDetailViewModel(args, get()) }
    viewModel { (args: SavingsCloseArgs) -> SavingsCloseViewModel(args, get(), get(), get(), get()) }
}

val statisticsModule = module {
    factoryOf(::ObserveExpenseOriginsUseCase)
    factoryOf(::ObserveMonthlyStatisticsUseCase)
    factoryOf(::ObserveYearlyStatisticsUseCase)
    viewModelOf(::StatisticsViewModel)
    viewModel { (args: CategoryHistoryArgs) -> CategoryHistoryViewModel(args, get(), get()) }
}

val yearEndTaxModule = module {
    singleOf(::RoomYearEndTaxRepository) bind YearEndTaxRepository::class
    factoryOf(::ObserveYearEndTaxUseCase)
    factoryOf(::ObserveTaxClassificationUseCase)
    factoryOf(::ObserveTaxPurposeReaderUseCase) bind TaxPurposeReaderSource::class
    factoryOf(::ObserveTaxReviewUseCase)
    factoryOf(::SaveTaxReviewUseCase)
    factoryOf(::GetYearEndTaxSettingUseCase)
    factoryOf(::SaveYearEndTaxSettingUseCase)
    factoryOf(::SaveTaxReceiptUseCase)
    factoryOf(::SetCategoryTaxRuleUseCase)
    factoryOf(::SetSubscriptionAccountUseCase)
    viewModelOf(::TaxClassifyViewModel)
    viewModel { (args: YearEndTaxArgs) -> YearEndTaxViewModel(args, get(), get(), get(), get()) }
    viewModel { (args: TaxReviewArgs) -> TaxReviewViewModel(args, get(), get(), get()) }
    viewModel { (args: YearEndTaxSettingArgs) -> YearEndTaxSettingViewModel(args, get(), get()) }
}

val searchModule = module {
    factoryOf(::SearchTransactionsUseCase)
    viewModelOf(::SearchViewModel)
}

val settingsModule = module {
    singleOf(::RoomSettingsRepository) bind SettingsRepository::class
    factoryOf(::ObserveThemeModeUseCase)
    factoryOf(::SetThemeModeUseCase)
    factoryOf(::ObserveMonthStartDayUseCase)
    factoryOf(::SetMonthStartDayUseCase)
    factoryOf(::ObserveEntryReminderUseCase)
    factoryOf(::SetEntryReminderEnabledUseCase)
    factoryOf(::SetEntryReminderTimeUseCase)
    factoryOf(::IsNotificationPermittedUseCase)
    factoryOf(::IsEntryReminderDueUseCase)
    // 예약을 한 번에 하나만 바꾸도록 앱에 하나만 둔다. 시간대는 부를 때마다 새로 읽는다.
    single { SyncEntryReminderUseCase(get(), get(), get(), get(), timeZone = { get() }) }
    single<EntryReminderTextProvider> { ResourceEntryReminderText() }
    singleOf(::RoomBackupStore) bind BackupStore::class
    single<BackupCodec> { JsonBackupCodec() }
    factory { CreateBackupUseCase(get(), get(), get(), CatalogConfig.APP_VERSION) }
    factoryOf(::RestoreBackupUseCase)
    single<CsvLabelProvider> { ResourceCsvLabels() }
    factoryOf(::ExportBackupFileUseCase)
    factoryOf(::ImportBackupFileUseCase)
    factoryOf(::ExportTransactionsCsvUseCase)
    viewModelOf(::SettingsViewModel)
    viewModelOf(::DataViewModel)
}

/** 스토어에서 판매를 켜면(`PurchaseConfig`) 앱 모듈이 나중에 등록한 [PurchaseStore]와 [UnlockCopy]가 아래 기본 구현을 대신한다(ADR-0027). */
val purchaseModule = module {
    single<PurchaseStore> { NoPurchaseStore() }
    single<UnlockCopy> { NoUnlockCopy() }
    singleOf(::UnlockTracker)
    factoryOf(::ObserveUnlockStatusUseCase)
    factoryOf(::RefreshUnlockUseCase)
    factoryOf(::RestorePurchaseUseCase)
    factoryOf(::PurchaseUnlockUseCase)
    factoryOf(::GetPurchaseOfferUseCase)
    viewModelOf(::UnlockViewModel)
}

val appModule = module {
    single { UnlockRequests() }
    single { NewEntryRequests() }
    viewModelOf(::AppViewModel)
}

/** 플랫폼 모듈(`RoomDatabase.Builder<AppDatabase>` 등)을 받아 전체 모듈 목록을 만든다. */
fun appModules(platformModule: Module): List<Module> =
    listOf(platformModule, coreModule, databaseModule, assetModule, ledgerModule, recurringModule, cardModule, catalogModule, savingsModule, statisticsModule, yearEndTaxModule, searchModule, settingsModule, purchaseModule, appModule)
