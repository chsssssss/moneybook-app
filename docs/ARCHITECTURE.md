# 아키텍처

> 규칙의 원본은 [CLAUDE.md](../CLAUDE.md)의 "아키텍처 규칙"·"금융 데이터 불변식"이다. 이 문서는 현재 구조를 설명한다.

## 모듈

```
androidApp/  Android 진입점: MoneybookApplication(Koin 시작), MainActivity(setContent { App() })
iosApp/      iOS 진입점: iOSApp(init에서 IosKoinKt.doInitKoin()), ContentView → MainViewController()
shared/      KMP 라이브러리(com.android.kotlin.multiplatform.library). UI·도메인·데이터 전부
```

Gradle 모듈은 이 셋뿐이고, 기능은 `shared` 안에서 패키지로 나눈다.

## shared 패키지 (`io.github.chsssssss.moneybook`)

```
App.kt, AppViewModel.kt        루트 컴포저블(테마 적용) + 앱 전역 상태
AppNavigation.kt               Scaffold(상단 바·하단 탭) + Navigation 3 NavDisplay
TopLevelDestination.kt         하단 탭 5개 정의
core/
  database/    AppDatabase(Room 3), DateTimeConverters, createAppDatabase(); 플랫폼별 appDatabaseBuilder()
  designsystem/ theme(MoneybookTheme, MoneyColors, Spacing, AmountTextStyles), component(AmountText, PlaceholderContent)
  navigation/  Route(NavKey) 정의, navSavedStateConfiguration, TopLevelBackStacks(탭별 백스택 로직)
  util/        MoneyFormatter
  model/, datetime/, network/  (이후 Phase)
feature/<기능>/
  data/        local(Entity·DAO), remote(DTO), mapper, repository(구현)
  domain/      model, repository(인터페이스), service(엔진), usecase
  presentation/ 화면별 Screen + ViewModel(UiState·UiEvent)
di/            CommonModules.kt(공통 모듈), 플랫폼별 initKoin()
```

기능 패키지: ledger, asset, savings, card, catalog, recurring, statistics, search, settings.

## 데이터 흐름

```
Screen ──onEvent──▶ ViewModel ──▶ UseCase ──▶ Repository(인터페이스, domain)
   ▲                    │                          ▲
   └──StateFlow<UiState>┘                 RoomXxxRepository(data) ──▶ DAO ──▶ Room(AppDatabase)
```

- ViewModel은 UseCase만 호출한다. 상태는 `StateFlow<XxxUiState>`, 입력은 `onEvent(XxxUiEvent)`.
- domain은 Room·Compose·Ktor를 import하지 않는다.
- 현재 시각은 주입받은 `kotlin.time.Clock`. `Clock.System`은 `coreModule`에서만 만든다.

예: 설정 화면 테마 변경 → `SettingsViewModel.onEvent(ThemeModeSelected)` → `SetThemeModeUseCase` →
`RoomSettingsRepository.setThemeMode` → `AppSettingsDao.put` → `app_settings` 갱신 → `observeValue` Flow →
`AppViewModel.uiState` → `MoneybookTheme(darkTheme)`.

## DI (Koin)

- 공통: `coreModule`(Clock, TimeZone), `databaseModule`(AppDatabase, DAO), 기능별 모듈(`settingsModule` …), `appModule`(AppViewModel).
- 플랫폼: `RoomDatabase.Builder<AppDatabase>`를 제공한다(Android는 Context 필요).
- 시작: Android `MoneybookApplication.onCreate` → `initKoin(context)`, iOS `iOSApp.init` → `initKoin()`.
- ViewModel은 `viewModelOf(::XxxViewModel)`로 등록하고 화면에서 `koinViewModel()`로 받는다.
  Navigation 3의 ViewModelStore 데코레이터 덕분에 화면(백스택 항목)마다 범위가 잡힌다.

## 데이터베이스

- Room 3 + 번들 SQLite. 파일: Android `databases/moneybook.db`, iOS `Application Support/moneybook.db`.
- 스키마 JSON: `shared/schemas/` (커밋 대상). 현재 version 1: `app_settings`.
- 저장 형식: [ADR-0008](adr/0008-storage-formats.md). 설정 저장: [ADR-0006](adr/0006-settings-storage.md).

## 내비게이션

[ADR-0003](adr/0003-navigation.md). 탭마다 백스택, 탭 전환 시 상태 유지, 검색·설정은 현재 탭 위에 쌓는다.

## 테스트

| 종류 | 위치 | 실행 |
|---|---|---|
| 순수 로직(엔진·포매터·내비게이션 규칙) | `commonTest` | JVM 호스트·iOS 시뮬레이터 둘 다 |
| DAO·Repository | `commonTest` + 플랫폼별 `inMemoryDatabaseBuilder()` | JVM 호스트(`sqlite-bundled-jvm`), iOS 시뮬레이터 |

자세한 DAO 테스트 방식: [ADR-0002](adr/0002-room3.md).

## CI

`.github/workflows/ci.yml`

- 모든 PR: Linux에서 `:shared:testAndroidHostTest` + `:androidApp:assembleDebug`
- main push·수동 실행: 위 + macOS에서 `:shared:iosSimulatorArm64Test` + Xcode 시뮬레이터 빌드
