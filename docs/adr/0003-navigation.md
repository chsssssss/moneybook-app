# ADR-0003: 내비게이션 라이브러리

- 상태: 확정 (PLAN D9, 2026-12-16 — 사용자가 "추천대로" 확정)
- 관련: PLAN C3, 1.6, 1.9(d)

## 확인한 사실 (2026-12-16)

- CMP 1.13.0 공식 의존성 표에 `org.jetbrains.androidx.navigation3:navigation3-*:1.2.0`(Jetpack Navigation3 1.2.0 기반)이 있다.
- Maven Central의 `navigation3-ui` 1.2.0은 알파·베타 접미사가 없는 정식 버전이고, iOS arm64·시뮬레이터 arm64 변형을 제공한다.
- `lifecycle-viewmodel-navigation3` 2.11.0(JetBrains)도 정식 버전이다.
- Navigation Compose(`org.jetbrains.androidx.navigation:navigation-compose`) 2.10.0도 정식 버전이라 둘 다 사용 가능했다.

## 결정

**Navigation 3** (`navigation3-ui` 1.2.0 + `lifecycle-viewmodel-navigation3` 2.11.0)을 쓴다.

- 화면 키: `core/navigation/Routes.kt`의 `@Serializable sealed interface Route : NavKey`.
  Android 이외 플랫폼은 리플렉션이 없으므로 새 키는 `navSavedStateConfiguration`의 `polymorphic(NavKey::class)`에 반드시 등록한다.
- 하단 탭 5개(가계부·통계·자산·카드·정기관리)는 **탭마다 백스택 하나**(`rememberNavBackStack`).
  탭 전환·뒤로 가기 규칙은 Compose와 무관한 `TopLevelBackStacks`에 두고 `commonTest`로 검증한다.
  - 탭을 바꿔도 각 탭 백스택 유지, 현재 탭 재선택 시 루트로, 뒤로: 탭 안에서 pop → 탭 루트면 시작 탭(가계부) → 시작 탭 루트면 앱 종료.
- 각 탭의 항목은 `rememberDecoratedNavEntries`로 탭마다 따로 데코레이트한다(`SaveableStateHolder`·`ViewModelStore` 데코레이터).
  보이지 않는 탭의 화면 상태와 ViewModel이 유지된다. 표시용으로 시작 탭 + 현재 탭 항목을 이어 `NavDisplay(entries = ...)`에 넘긴다.
- `NavEntry.contentKey`는 `"<탭>/<키>"`로 만들어 같은 화면(예: 설정)이 여러 탭에 열려도 상태 키가 겹치지 않게 한다.
- 검색·설정은 상단 바 아이콘으로 현재 탭 백스택에 쌓는다.

## 이유

- 백스택이 일반 `MutableList` 상태라 탭·뒤로 가기 로직을 UI 없이 테스트할 수 있다.
- Google·JetBrains가 새 기능(적응형 레이아웃 Scene 등)을 Nav3 쪽에 먼저 붙이고 있다.

## 대가

- 다중 백스택(탭 상태 유지)을 직접 구현했다(`TopLevelBackStacks`, 약 80줄).
- 새 화면 키를 직렬화 모듈에 등록하는 것을 잊으면 iOS에서 상태 저장 시 실패한다.

## 대안

- Navigation Compose 2.10.0: `saveState`/`restoreState` 내장. 앞으로의 기능 추가 방향 때문에 채택하지 않음.
