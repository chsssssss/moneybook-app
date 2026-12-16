# ADR-0001: 기술 버전·호환 매트릭스

- 상태: 확정
- 날짜: 2026-12-16
- 관련: PLAN.md 4장, 1.3

## 결정

| 항목 | 버전 | 근거 |
|---|---|---|
| Kotlin | 2.5.0 | Maven Central 최신 안정판. CMP 1.11부터 native 타깃은 Kotlin 2.3.10 이상 필요 |
| Compose Multiplatform | 1.13.0 | 최신 안정판(2026-12-01). 최소 지원: Android API 21, iOS 14 |
| Material3 (CMP) | 1.13.0 | CMP 1.13 의존성 표 기준 |
| Lifecycle (JetBrains) | 2.11.0 | CMP 1.13 의존성 표 기준 |
| AGP | 9.3.3 | 아래 "AGP를 9.5가 아닌 9.3으로 둔 이유" 참고 |
| Gradle | 9.9.3 | KMP 마법사 생성 래퍼 |
| Gradle 데몬 JVM | 21 (Azul, toolchain 자동 다운로드) | `gradle/gradle-daemon-jvm.properties` |
| KSP | 2.3.15 | 최신 안정판(KSP2, Kotlin 버전과 독립 번호) |
| Room 3 / sqlite-bundled | 3.0.3 / 2.7.1 | Room 3.0.x 최신 안정판, room3-runtime 3.0.3이 sqlite 2.7.1에 의존 |
| Koin | 4.2.2 | 최신 안정판(4.3.0은 베타) |
| Ktor | 3.6.2 | 최신 안정판. Phase 6에서 사용 |
| kotlinx-serialization | 1.13.0 | 최신 안정판 |
| kotlinx-datetime | 0.8.0 | 최신 안정판. `Instant`·`Clock`은 `kotlin.time` 사용 |
| kotlinx-coroutines | 1.11.0 | 최신 안정판 |
| androidx activity-compose | 1.13.0 | 최신 안정판 |
| Android compileSdk / targetSdk / minSdk | 37.1 / 37 / 26 | Google Play 요구(targetSdk 36 이상) 충족, minSdk는 D7 |
| iOS 최소 버전 | 16.0 | D7. CMP 1.13 최소(iOS 14)보다 높으므로 문제 없음 |
| 개발 도구(확인 시점) | macOS 26.6.2 (Apple Silicon), Xcode 27.0, Android Studio 2026.1.3, iOS 27.0 시뮬레이터 | 1.1 환경 확인 |

내비게이션 라이브러리는 ADR-0003(1.9 스파이크)에서 정한다.

## AGP를 9.5가 아닌 9.3으로 둔 이유

AGP 최신 안정판은 9.5.3이지만, 현재 설치된 Android Studio 2026.1.3에 번들된 AGP 정보가
`lastStableBuildVersion = 9.3.0`이다. Android Studio는 자기보다 새로운 AGP 프로젝트를 동기화하지 못하므로,
IDE와 맞는 9.3 계열의 최신 패치(9.3.3)를 쓴다. Android Studio를 업데이트하면 AGP를 올리고 이 ADR을 갱신한다.

## 확인 방법

- 각 버전은 2026-12-16에 Maven Central·Google Maven의 `maven-metadata.xml`에서 알파·베타·RC를 제외한 최신 안정판으로 확인했다.
- CMP 최소 플랫폼과 의존성 버전은 kotlinlang.org의 "Compatibility and versions", "What's new in Compose Multiplatform 1.13" 문서로 확인했다.
- `./gradlew :androidApp:assembleDebug :shared:allTests`와 Xcode 시뮬레이터 빌드로 조합이 동작함을 확인했다.

## 대안

- AGP 9.5.3: Android Studio 업데이트가 먼저 필요해 보류.
- Koin 4.3.0-Beta1, Room 3.1.0-alpha: 알파·베타 금지 원칙으로 제외.
