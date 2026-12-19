# 미리가계부 (moneybook-app)

Kotlin Multiplatform(Android·iOS) Local-first 가계부 앱. 서버·회원가입 없이 기기 안에만 데이터를 저장한다.

- 요구사항: [docs/PROJECT_SPEC.md](docs/PROJECT_SPEC.md)
- 계획·결정: [PLAN.md](PLAN.md), 진행 상황: [PROGRESS.md](PROGRESS.md)
- 구조: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), 설계 결정: [docs/adr/](docs/adr/)
- 작업 규칙(사람·Claude 공통): [CLAUDE.md](CLAUDE.md)

## 개발 환경

| 항목 | 버전 |
|---|---|
| macOS (Apple Silicon) | iOS 빌드에 필요 |
| Xcode | 27.0 이상 (iOS 시뮬레이터 포함) |
| Android Studio | 2026.1.3 이상 + Kotlin Multiplatform 플러그인 |
| Android SDK | compileSdk 37.1 |
| JDK | Gradle 데몬은 JDK 21(`gradle/gradle-daemon-jvm.properties`, 없으면 자동 다운로드) |

버전 결정 근거는 [ADR-0001](docs/adr/0001-tech-versions.md).

## 실행

```bash
./gradlew :androidApp:assembleDebug        # Android 디버그 APK
./gradlew :shared:testAndroidHostTest      # 공통 + Android(JVM) 테스트
./gradlew :shared:iosSimulatorArm64Test    # 공통 + iOS 시뮬레이터 테스트 (macOS)
./gradlew :shared:allTests                 # 위 두 테스트 모두 (macOS)
```

- Android: Android Studio에서 `androidApp` 실행 구성.
- iOS: Xcode로 `iosApp/iosApp.xcodeproj`를 열어 `iosApp` 스킴 실행. 빌드 단계에서 Gradle이 `Shared` 프레임워크를 만든다.
  실기기 실행은 `iosApp/Configuration/Config.xcconfig`의 `TEAM_ID`에 본인 Apple 팀 ID를 넣는다(커밋하지 않음).

## 식별자

- 앱 이름: 미리가계부 (2026-12-19 "머니북"에서 변경. 패키지·applicationId·Bundle ID는 그대로)
- applicationId / Bundle ID: `io.github.chsssssss.moneybook`
- 최소 지원: Android 8.0(API 26), iOS 16.0
