가계부 애플리케이션 프로젝트 명세서

1. 프로젝트 개요

1.1 프로젝트 목적

위플 가계부의 직관적이고 편리한 가계부 작성 경험을 기반으로, 개인 자산 관리, 예적금 관리, 카드 실적 관리, 정기 금융 일정 관리 기능을 통합한 모바일 애플리케이션을 개발한다.

단순히 발생한 수입과 지출을 기록하는 것을 넘어, 반복적으로 발생하는 금융 거래를 자동으로 생성하여 사용자의 가계부 작성 부담을 줄이는 것을 목표로 한다.

1.2 핵심 서비스 방향

* 간편하고 직관적인 달력형 가계부
* 월별 수입 및 지출 관리
* 계좌 및 예적금 관리
* 신용카드 및 체크카드 관리
* 카드 상품 정보 및 혜택 자동 조회
* 카드별 전월 실적 및 이번 달 실적 관리
* 구독 서비스 및 고정 지출 관리
* 예정된 수입·지출·이체 내역 자동 생성
* 모든 금융 데이터의 유기적인 연동
* 인터넷 연결 없이도 사용할 수 있는 Local-first 서비스

1.3 개발 대상

* Android
* iOS
* 개인 사용자를 대상으로 하는 모바일 애플리케이션
* 장기적으로 Google Play 및 App Store 출시를 목표로 한다.

1.4 개발 범위에서 제외하는 기능

다음 기능은 프로젝트의 핵심 목적과 맞지 않으므로 초기 개발 범위에서 제외한다.

* AI 기반 소비 분석
* 소비 만족도 및 후회 소비 평가
* 하루 사용 가능 금액 계산
* 월말 예상 잔액 예측
* 소비 절약 유도 및 코칭
* 저축 목표 설정
* 공동 가계부
* 커뮤니티
* 금융 마이데이터 연동
* 은행 및 카드사의 실제 거래 내역 자동 수집
* 초기 백엔드 서버 및 회원가입

⸻

2. 기술 스택

구분	기술
Language	Kotlin
Multiplatform	Kotlin Multiplatform(KMP)
UI	Compose Multiplatform(CMP)
Architecture	Clean Architecture + MVVM
State Management	StateFlow + UiState
Asynchronous	Kotlin Coroutines + Flow
Dependency Injection	Koin
Local Database	Room KMP + SQLite
HTTP Client	Ktor Client
Serialization	Kotlinx Serialization
Date & Time	Kotlinx Datetime 및 Kotlin 표준 시간 API
Navigation	Navigation Compose
Preferences	DataStore
Chart	Compose Canvas
Testing	Kotlin Test
Card Data Hosting	GitHub 기반 JSON 배포
CI/CD	GitHub Actions
Backend	초기 버전에서는 사용하지 않음

구체적인 라이브러리 버전은 프로젝트 생성 시점의 안정 버전 및 상호 호환성을 확인한 후 결정한다.

2.1 멀티플랫폼 개발 전략

Android 앱을 먼저 완성한 후 iOS로 이전하는 방식이 아니라, 초기부터 KMP 기반으로 개발한다.

공통 코드(commonMain)에 다음 요소를 구현한다.

* Compose UI
* ViewModel
* UiState 및 UiEvent
* Domain Model
* UseCase
* Repository Interface
* Repository Implementation
* Room Entity 및 DAO
* 카드 상품 JSON 파싱
* 카드 실적 계산 엔진
* 반복 거래 생성 엔진
* 자산 잔액 계산
* 통계 계산
* 예적금 이자 계산

플랫폼에 종속적인 기능은 androidMain, iosMain 또는 네이티브 진입점에서 구현한다.

* 데이터베이스 경로 설정
* HTTP Client Engine
* 파일 저장 및 공유
* 시스템 알림
* 생체 인증
* 홈 화면 위젯
* 플랫폼별 백업 및 복구
* 앱 생명주기 연동

⸻

3. 시스템 아키텍처

3.1 기본 구조

Android App / iOS App
          |
Compose Multiplatform UI
          |
Presentation Layer
          |
Domain Layer
          |
Data Layer
          |
    +-----------+
    |           |
 Room KMP    Ktor Client
    |           |
 SQLite     GitHub JSON

3.2 Local-first 정책

* 모든 개인 금융 데이터는 기기 내부에 저장한다.
* 회원가입과 로그인 없이 애플리케이션을 사용할 수 있어야 한다.
* 인터넷 연결이 없어도 카드 검색을 포함한 대부분의 기능을 사용할 수 있어야 한다.
* 카드 상품 정보는 로컬 데이터베이스에 캐싱한다.
* 외부 네트워크는 카드 상품 정보 업데이트에 사용한다.
* 카드 번호 전체, CVC, 계좌 비밀번호 등의 민감한 인증 정보는 수집하지 않는다.
* 사용자의 거래 내역과 금융 정보는 외부 서버로 전송하지 않는다.
* 향후 서버 기반 동기화를 추가할 수 있도록 Repository Interface를 설계한다.

3.3 핵심 도메인 엔진

프로젝트의 핵심 비즈니스 로직을 다음 네 가지 엔진으로 구성한다.

1. Asset Accounting Engine
    * 계좌 잔액 계산
    * 자산 간 이체
    * 예적금 납입 및 만기 처리
    * 신용카드 부채 관리
    * 수입·지출 집계
2. Recurring Transaction Engine
    * 반복 일정 계산
    * 예정 거래 생성
    * 반복 거래 수정 및 취소
    * 예정 거래 확정
    * 누락된 일정 처리
3. Card Catalog Engine
    * 카드 상품 JSON 다운로드
    * 데이터 버전 관리
    * 유효성 검증
    * 로컬 캐싱
    * 카드 상품 검색
4. Card Performance Engine
    * 카드별 실적 인정 여부 판단
    * 실적 제외 규칙 적용
    * 월별 실적 계산
    * 실적 구간 계산
    * 예정 거래 기반 실적 계산
    * 취소 및 환불 처리

각 엔진은 UI와 독립적으로 동작하고 단위 테스트가 가능하도록 설계한다.

⸻

4. 화면 구성

4.1 하단 네비게이션

총 5개의 메인 탭으로 구성한다.

탭	주요 화면
가계부	달력, 일별 내역, 전체 거래 내역
통계	월간 통계, 연간 통계, 카테고리별 통계
자산	계좌, 현금, 예금, 적금, 전체 자산
카드	보유 카드, 카드 실적, 혜택, 결제 일정
정기관리	정기 수입, 고정 지출, 구독, 자동이체

검색 및 설정은 상단 메뉴에서 접근한다.

4.2 UI/UX 설계 원칙

* 위플 가계부처럼 직관적인 달력 중심 인터페이스를 지향한다.
* 위플의 디자인과 브랜드를 그대로 복제하지 않고 독자적인 UI를 구성한다.
* 매일 사용하는 서비스이므로 화려한 디자인보다 입력 편의성과 가독성을 우선한다.
* 금액 입력부터 거래 저장까지 필요한 터치 횟수를 최소화한다.
* 복잡한 설정은 초기 등록 시 처리하고 일상적인 가계부 작성 과정에서는 최소화한다.
* 수입, 지출, 저축, 예정 거래를 시각적으로 구분한다.
* 확정 거래와 예정 거래는 색상뿐 아니라 상태 표시로 구분한다.
* 라이트 모드와 다크 모드를 지원한다.

⸻

5. 상세 기능 명세

5.1 가계부

주요 기능

* 월간 달력형 가계부
* 날짜별 수입·지출·저축 금액 표시
* 일별 거래 내역 조회
* 전체 거래 내역 조회
* 거래 등록, 수정, 삭제
* 수입, 지출, 이체 구분
* 카테고리 관리
* 결제수단 관리
* 예정 거래 표시
* 예정 거래 확정
* 기존 거래 복사
* 최근 사용 카테고리 및 결제수단 제공
* 거래 검색 및 필터링
* 월 시작일 설정

거래 등록 항목

* 거래 유형
* 거래 금액
* 거래 날짜
* 거래 내용
* 카테고리
* 계좌 또는 결제 카드
* 메모
* 카드 실적 인정 여부
* 이체 대상 계좌
* 반복 거래 설정 여부

거래 유형에 따라 필요한 입력 항목만 표시한다.

달력 표시 정책

* 수입: 파란색 계열
* 지출: 빨간색 계열
* 저축: 초록색 계열
* 예정 거래: 연한 색상 및 예정 상태 표시
* 확정 거래: 일반 거래 스타일

예정된 월급, 적금 납입, 구독 결제, 고정 지출 등이 미래 달력에 미리 표시되어야 한다.

5.2 월간 수입 관리

* 월급 등록
* 부수입 등록
* 기타 수입 등록
* 정기 수입 등록
* 실제 입금된 수입 조회
* 입금 예정 수입 조회
* 월별 전체 수입 합계
* 수입 항목별 통계

정기 수입은 반복 거래 엔진을 활용하여 미래 가계부에 자동으로 생성한다.

5.3 자산 관리

지원 자산 유형

* 현금
* 입출금 계좌
* 정기예금
* 정기적금
* 자유적금
* 기타 금융자산

신용카드 미결제 대금은 금융자산이 아닌 부채로 관리한다.

주요 기능

* 자산 등록, 수정, 비활성화
* 초기 잔액 설정
* 계좌별 거래 내역 조회
* 계좌별 잔액 계산
* 전체 금융자산 조회
* 카드 부채 조회
* 순자산 계산
* 계좌 간 이체
* 실제 계좌 잔액과의 차이 보정
* 자산 유형별 구성 비율 표시

자산 계산 정책

계좌 잔액
= 초기 잔액
+ 입금
- 출금
+ 이체 입금
- 이체 출금
+ 잔액 보정
순자산
= 전체 금융자산 - 전체 부채

확정된 거래만 실제 자산 잔액 계산에 반영한다.

계좌 간 이체는 전체 자산의 증감으로 계산하지 않는다.

5.4 예적금 관리

등록 정보

* 상품명
* 금융기관
* 상품 유형
* 최초 가입 금액
* 현재 납입 원금
* 월 납입 금액
* 납입일
* 가입일
* 만기일
* 연이율
* 이자 계산 방식
* 과세 유형
* 출금 계좌
* 만기 입금 계좌

주요 기능

* 예적금 상품 등록 및 관리
* 월별 납입 내역 조회
* 누적 납입 금액
* 납입 회차 관리
* 다음 납입 예정일
* 만기일 관리
* 예상 세전·세후 이자 계산
* 예상 만기 수령액 계산
* 납입 예정 거래 자동 생성
* 만기 예정 거래 생성
* 중도 해지 처리

예상 이자와 만기 수령액은 사용자가 등록한 상품 조건에 따라 계산하며, 실제 금융기관의 지급액과 차이가 발생할 수 있음을 표시한다.

중요 정책

적금 납입은 소비 지출이 아닌 자산 간 이체로 처리한다.

예를 들어 입출금 계좌에서 적금 계좌로 500,000원을 납입한 경우:

입출금 계좌: -500,000원
적금 계좌: +500,000원
소비 지출: 변동 없음
전체 금융자산: 변동 없음
월간 저축액: +500,000원

만기 시 원금은 계좌 간 이체로 처리하고 실제 지급된 이자는 별도 수입으로 처리한다.

⸻

6. 정기 거래 및 금융 일정 관리

6.1 정기 거래 유형

* 정기 수입
* 고정 지출
* 구독 서비스
* 정기 계좌 이체
* 적금 납입
* 기타 반복 거래

6.2 구독 관리

등록 정보

* 구독 서비스명
* 구독 금액
* 결제 주기
* 시작일
* 다음 결제일
* 결제수단
* 무료 체험 종료일
* 종료일
* 메모
* 활성 상태

주요 기능

* 월간 및 연간 구독 등록
* 다음 결제 예정일 확인
* 월간 구독 비용 확인
* 연간 환산 구독 비용 확인
* 무료 체험 종료일 관리
* 구독 일시정지
* 구독 해지
* 구독 결제 예정 거래 자동 생성

구독료가 변경되더라도 과거 확정 거래의 금액은 변경하지 않는다.

6.3 고정 지출 관리

다음과 같은 반복 지출을 관리한다.

* 월세
* 관리비
* 보험료
* 통신비
* 교통비 정기 결제
* 공과금
* 기타 자동 결제

매월 동일한 금액과 매월 달라지는 금액을 구분한다.

금액이 달라지는 거래는 예상 금액으로 생성하고 실제 금액을 확인한 후 확정한다.

6.4 반복 거래 등록 항목

* 거래명
* 거래 유형
* 반복 거래 분류
* 금액
* 고정 금액 또는 변동 금액 여부
* 반복 주기
* 반복 간격
* 시작일
* 종료일
* 지정 요일 또는 날짜
* 카테고리
* 출금 계좌
* 입금 계좌
* 결제 카드
* 자동 확정 여부
* 알림 여부
* 활성 상태

6.5 반복 주기

* 매일
* 매주
* 매월
* 매년
* N일, N주, N개월 간격

6.6 예정 거래 생성 방식

RecurringRule
    |
    v
RecurringTransactionGenerator
    |
    v
ScheduledTransaction
    |
    v
Transaction

1. 사용자가 반복 거래 규칙을 등록한다.
2. 반복 거래 엔진이 미래 일정을 계산한다.
3. 계산된 날짜별 예정 거래를 생성한다.
4. 예정 거래를 가계부 달력 및 금융 일정에 표시한다.
5. 결제 예정일이 도래하면 사용자 확인 또는 자동 확정을 처리한다.
6. 확정 시 실제 Transaction을 생성한다.
7. 자산 잔액, 통계, 카드 실적을 갱신한다.

6.7 예정 거래 상태

enum class ScheduleStatus {
    PENDING,
    CONFIRMED,
    SKIPPED,
    CANCELED
}

6.8 반복 거래 처리 정책

* 현재 월과 향후 12개월의 예정 거래를 생성한다.
* 앱 실행 및 화면 재진입 시 누락된 일정을 확인한다.
* 반복 규칙 등록 또는 수정 시 관련 예정 거래를 갱신한다.
* 반복 규칙 ID와 회차 식별자에 UNIQUE 제약조건을 적용한다.
* 동일한 예정 거래가 중복 생성되지 않아야 한다.
* 매월 31일로 설정한 경우 해당 날짜가 없는 달에는 월말로 조정한다.
* 윤년을 고려한다.
* 특정 회차만 수정할 수 있어야 한다.
* 이번 회차만 건너뛸 수 있어야 한다.
* 전체 반복 규칙 변경 시 기존 확정 거래는 변경하지 않는다.
* 반복 규칙 종료 및 구독 해지 시 미래 예정 거래를 취소한다.
* 자동 확정은 사용자가 명시적으로 활성화한 경우에만 적용한다.
* 변동 금액 거래는 기본적으로 수동 확정한다.
* 예정 거래 확정과 실제 거래 생성은 하나의 DB 트랜잭션으로 처리한다.

Android 및 iOS에서 백그라운드 작업의 정확한 실행 시간이 항상 보장되지 않으므로 앱 재실행 시 누락된 일정을 처리하는 구조를 기본으로 한다.

자동 확정은 실제 금융기관의 결제 성공 여부를 검증한 것이 아닌 사용자가 설정한 규칙에 따른 자동 장부 기록이다.

⸻

7. 카드 상품 정보 관리

7.1 기능 목적

사용자가 카드 이름을 검색하여 등록하면 해당 카드의 혜택과 실적 조건을 자동으로 불러오도록 한다.

초기에는 유료 금융 데이터 API나 자체 백엔드 서버를 사용하지 않고 GitHub에 카드 상품 정보를 JSON 형식으로 배포한다.

7.2 카드 상품 데이터 제공 항목

* 카드 상품 ID
* 카드사
* 카드 상품명
* 검색용 별칭
* 신용카드 또는 체크카드 구분
* 상품 상태
* 연회비
* 전월 실적 조건
* 실적 구간
* 실적 인정 및 제외 항목
* 실적 집계 기준
* 할인 혜택
* 적립 혜택
* 혜택별 조건
* 혜택별 월간 한도
* 통합 할인 한도
* 신규 발급 실적 유예 조건
* 상품 설명서 링크
* 정보 적용일
* 정보 확인일
* 상품 데이터 버전
* 카드 이미지 URL(이용 권한 확인 후 선택 적용)

7.3 GitHub 저장소 구조

애플리케이션 저장소와 카드 상품 데이터 저장소를 분리한다.

moneybook-app/
├── androidApp/
├── iosApp/
├── shared/
├── gradle/
└── README.md
moneybook-card-catalog/
├── manifest.json
├── schema/
│   ├── manifest.schema.json
│   └── card-product.schema.json
├── releases/
│   └── 1/
│       ├── cards.json
│       └── changelog.json
├── scripts/
│   └── validate/
├── .github/
│   └── workflows/
│       └── validate-and-release.yml
└── README.md

초기에는 모든 카드 상품을 하나의 JSON 파일로 제공한다.

서비스 규모가 증가하면 카드사별 파일, 분할 다운로드 또는 별도의 API 서버로 확장할 수 있도록 한다.

7.4 Manifest JSON

{
  "schemaVersion": 1,
  "catalogVersion": 1,
  "publishedAt": "2026-12-16T00:00:00Z",
  "cardCount": 1,
  "files": {
    "cards": {
      "path": "releases/1/cards.json",
      "sha256": "REPLACE_WITH_ACTUAL_SHA256"
    },
    "changelog": {
      "path": "releases/1/changelog.json"
    }
  }
}

* schemaVersion: JSON 데이터 구조 버전
* catalogVersion: 카드 상품 데이터 배포 버전
* publishedAt: 데이터 배포 시각
* cardCount: 등록 상품 수
* sha256: 다운로드 파일 무결성 검증값

schemaVersion과 catalogVersion을 분리하여 관리한다.

7.5 카드 상품 JSON 예시

아래 데이터는 특정 실제 카드가 아닌 가상의 상품 예시이다.

{
  "schemaVersion": 1,
  "catalogVersion": 1,
  "cards": [
    {
      "id": "sample-card-001",
      "revision": 1,
      "issuerId": "sample",
      "name": "샘플 생활카드",
      "aliases": [
        "생활카드",
        "Sample Life"
      ],
      "cardType": "CREDIT",
      "status": "ACTIVE",
      "annualFees": [
        {
          "brand": "DOMESTIC",
          "amount": 15000
        }
      ],
      "performance": {
        "period": "PREVIOUS_CALENDAR_MONTH",
        "dateBasis": "APPROVAL_DATE",
        "tiers": [
          {
            "minimumAmount": 300000,
            "totalBenefitLimit": 10000
          },
          {
            "minimumAmount": 600000,
            "totalBenefitLimit": 20000
          },
          {
            "minimumAmount": 1000000,
            "totalBenefitLimit": 40000
          }
        ],
        "exclusions": [
          "GIFT_CARD",
          "TAX",
          "ANNUAL_FEE",
          "APARTMENT_FEE"
        ]
      },
      "benefits": [
        {
          "id": "coffee-discount",
          "name": "카페 할인",
          "type": "DISCOUNT",
          "category": "CAFE",
          "rateBasisPoints": 1000,
          "minimumPayment": 5000,
          "requiredPerformance": 300000,
          "monthlyLimit": 5000,
          "monthlyCountLimit": 5
        }
      ],
      "effectiveFrom": "2026-12-01",
      "verifiedAt": "2026-12-16",
      "sourceUrl": null,
      "notes": "가상 상품 예시"
    }
  ]
}

할인율과 금리는 가능한 한 정수 기반 단위를 사용한다.

예를 들어 Basis Point 기준:

* 100bp = 1%
* 500bp = 5%
* 1000bp = 10%

복잡한 카드 혜택 조건을 초기 JSON Schema에서 모두 표현할 필요는 없다.

자동 계산할 수 없는 조건은 notes 필드 및 공식 상품 설명서 링크를 활용한다.

7.6 카드 상품 업데이트 절차

앱 실행
    |
로컬 카드 상품 데이터 로드
    |
manifest.json 조회
    |
catalogVersion 비교
    |
새로운 버전 존재 여부 확인
    |
cards.json 다운로드
    |
해시 및 JSON 검증
    |
Room Database 업데이트
    |
메타데이터 갱신

7.7 업데이트 정책

* 최초 설치 시 앱에 포함된 기본 카드 JSON 데이터를 사용한다.
* 앱 실행 시 마지막 확인 후 24시간 이상 경과했으면 업데이트를 확인한다.
* 설정 화면에서 수동 업데이트를 지원한다.
* 동일 버전은 재다운로드하지 않는다.
* 지원하지 않는 schemaVersion이면 기존 데이터를 유지한다.
* JSON 파싱 및 데이터 검증 실패 시 기존 데이터를 유지한다.
* 상품 데이터 업데이트는 원자적으로 처리한다.
* 업데이트 과정에서 사용자 금융 데이터를 변경하지 않는다.
* 이전 catalogVersion으로 임의 다운그레이드하지 않는다.
* 카드 상품 데이터와 버전 정보를 동일한 DB 트랜잭션에서 갱신한다.
* 네트워크 오류가 발생해도 가계부의 기본 기능은 정상적으로 동작해야 한다.

7.8 카드 상품 데이터 운영 정책

* 카드 상품 ID는 변경하지 않는다.
* 상품 정보 변경 시 revision을 증가시킨다.
* 카드명 변경 시 기존 ID를 유지하고 별칭을 추가한다.
* 신규 발급 중단 카드는 DISCONTINUED 상태로 변경한다.
* 단종된 카드도 기존 보유 사용자를 위해 데이터를 유지한다.
* 과거 실적 계산에 필요한 상품 정책 버전을 보존한다.
* 상품별 혜택 변경 적용일을 관리한다.
* 기존 사용자의 사용자 지정 설정은 자동으로 덮어쓰지 않는다.
* 상품 정보의 출처와 확인 날짜를 기록한다.
* 실제 카드 데이터는 카드사의 공식 상품 설명서 등을 기준으로 검증한다.
* 확인되지 않은 정보는 임의로 생성하지 않는다.
* 카드 이미지 및 설명문 사용 시 이용 권한을 확인한다.

초기에는 주요 카드 상품 20~50개를 목표로 하되, 실제 지원 개수보다 데이터 정확성을 우선한다.

⸻

8. 사용자 카드 관리

8.1 카드 등록

상품 검색 등록

1. 사용자가 카드 이름 또는 카드사를 검색한다.
2. 로컬 카드 상품 데이터베이스에서 검색한다.
3. 카드 상품을 선택한다.
4. 혜택 및 실적 조건을 자동으로 불러온다.
5. 사용자별 카드 설정을 입력한다.
6. 보유 카드 목록에 등록한다.

사용자 입력 항목

* 카드 별칭
* 목표 실적 구간
* 카드 결제일
* 출금 계좌
* 카드 발급일(선택)
* 사용자 지정 실적 규칙(선택)

직접 등록

카드 상품 데이터베이스에 존재하지 않는 경우 사용자가 다음 정보를 직접 등록할 수 있어야 한다.

* 카드명
* 카드사
* 카드 유형
* 목표 실적
* 실적 제외 항목
* 결제일
* 출금 계좌
* 혜택 메모

8.2 상품 정보와 보유 카드 분리

CardProduct는 카드사의 상품 정보이고 UserCard는 사용자가 실제 보유한 카드이다.

동일한 CardProduct에 여러 UserCard가 연결될 수 있다.

CardProduct가 업데이트되더라도 UserCard 및 과거 거래 내역은 유지되어야 한다.

8.3 카드 목록 화면

카드별로 다음 정보를 표시한다.

* 카드 이름 및 별칭
* 이번 달 인정 예상 실적
* 목표 실적
* 실적 달성률
* 목표 달성까지 남은 금액
* 예정 거래 중 실적 인정 예상 금액
* 예정 거래 반영 후 부족한 실적
* 전월 실적
* 다음 결제 예정일
* 예상 청구 금액

8.4 카드 상세 화면

* 월별 실적 조회
* 총 카드 이용 금액
* 실적 인정 금액
* 실적 제외 금액
* 실적 판단이 불가능한 금액
* 예정 실적
* 목표 실적 변경
* 실적 구간별 달성 여부
* 전월 실적에 따른 현재 적용 예상 혜택
* 카드 혜택 정보
* 실적 제외 조건
* 카드 거래 내역
* 예정된 카드 결제 거래
* 카드 실적 수동 보정
* 카드 상품 정보 출처 및 확인일

⸻

9. 카드 실적 계산 엔진

9.1 계산 목적

가계부에 기록된 카드 이용 내역을 기반으로 카드별 실적을 자동 계산한다.

실제 카드사의 실적 데이터와 직접 연동하지 않으므로 계산 결과는 예상 실적으로 표시한다.

9.2 실적 처리 방식

카드 거래 조회
    |
실적 집계 기간 확인
    |
실적 대상 거래 유형 확인
    |
사용자 수동 설정 확인
    |
카드 상품 실적 규칙 적용
    |
실적 인정 / 제외 / 미확인 분류
    |
취소 및 환불 반영
    |
실적 합계 및 달성 구간 계산

9.3 실적 제외 항목

초기 지원 항목은 다음과 같다.

enum class ExclusionType {
    GIFT_CARD,
    PREPAID_CARD,
    TAX,
    UTILITY_BILL,
    APARTMENT_FEE,
    ANNUAL_FEE,
    INTEREST_FREE_INSTALLMENT,
    DISCOUNTED_TRANSACTION,
    PUBLIC_TRANSPORT
}

제외 항목은 카드 상품별로 다르게 적용한다.

가계부 카테고리만으로 판단하기 어려운 경우 별도의 거래 태그 또는 사용자 확인을 활용한다.

9.4 실적 인정 설정

enum class PerformanceOverride {
    AUTO,
    INCLUDE,
    EXCLUDE
}

* AUTO: 카드 상품의 실적 규칙으로 판단
* INCLUDE: 사용자가 실적 포함으로 지정
* EXCLUDE: 사용자가 실적 제외로 지정

카드 대금 상환, 수입, 일반 계좌 이체 등 실적 대상이 아닌 거래에는 INCLUDE를 허용하지 않는다.

환불은 원본 거래와 연결하고 해당 거래의 실적 인정 여부 및 취소 정책을 고려한다.

9.5 계산 결과 모델

data class CardPerformance(
    val cardId: String,
    val year: Int,
    val month: Int,
    val totalAmount: Long,
    val eligibleAmount: Long,
    val excludedAmount: Long,
    val unknownAmount: Long,
    val scheduledEligibleAmount: Long,
    val adjustmentAmount: Long,
    val targetAmount: Long,
    val achievedTier: PerformanceTier?,
    val nextTier: PerformanceTier?
) {
    val currentAmount: Long
        get() = eligibleAmount + adjustmentAmount
    val remainingAmount: Long
        get() = (targetAmount - currentAmount)
            .coerceAtLeast(0L)
    val expectedAmount: Long
        get() = currentAmount + scheduledEligibleAmount
    val expectedRemainingAmount: Long
        get() = (targetAmount - expectedAmount)
            .coerceAtLeast(0L)
    val isAchieved: Boolean
        get() = currentAmount >= targetAmount
}

9.6 실적 계산 예시

목표 실적: 600,000원
총 카드 이용 금액: 485,000원
실적 제외 금액: 60,000원
현재 인정 예상 실적: 425,000원
예정 인정 실적: 78,000원
현재 부족 실적: 175,000원
예정 거래 반영 후 실적: 503,000원
예정 거래 반영 후 부족 실적: 97,000원

9.7 전월 실적과 이번 달 실적

* 전월 실적: 이번 달 적용 가능한 혜택 조건 판단
* 이번 달 실적: 다음 달 혜택 조건 달성 여부 판단

두 실적을 구분하여 표시한다.

신규 카드 발급에 따른 실적 유예 혜택은 일반적인 실적 충족 여부와 별도로 관리한다.

9.8 예외 처리

* 결제 취소
* 부분 취소
* 전월 거래의 당월 취소
* 할부 결제
* 무이자 할부
* 신규 카드 발급 혜택
* 매입일 기준 실적
* 후불 교통비
* 상품 정책 변경
* 복잡한 실적 인정 조건
* 수동 실적 보정

카드 상품별 취소 및 할부 처리 방식이 서로 다를 수 있으므로 단일 정책으로 강제하지 않는다.

자동 판단에 필요한 데이터가 없는 경우 실적을 확정하지 않고 미확인 상태로 분류한다.

9.9 실적 데이터 저장 정책

카드 실적 합계를 원본 데이터로 직접 저장하고 증감시키는 방식은 지양한다.

거래 내역과 상품 실적 규칙을 기반으로 계산하며, 필요할 경우 계산 결과를 캐싱한다.

거래의 추가, 수정, 삭제가 발생하면 관련 실적을 다시 계산한다.

⸻

10. 카드 결제일 및 할부 관리

카드 결제 관리의 기본 구조는 초기 설계에 포함하고, 상세 청구 및 할부 계산은 기본 기능 구현 이후 확장한다.

주요 기능

* 카드별 결제일 설정
* 결제 계좌 설정
* 다음 카드 결제 예정일
* 예상 청구 금액
* 카드 미상환 부채
* 일시불 및 할부 내역
* 남은 할부 회차
* 남은 할부 원금
* 카드 대금 상환 내역

카드 거래 처리 정책

신용카드 사용일과 카드 대금 출금일을 분리한다.

예를 들어 12월 16일에 신용카드로 100,000원을 결제하고 1월 14일에 카드 대금이 출금되는 경우:

12월 16일
- 소비 지출: 100,000원
- 카드 부채: +100,000원
- 은행 계좌: 변동 없음
1월 14일
- 소비 지출: 변동 없음
- 카드 부채: -100,000원
- 은행 계좌: -100,000원

카드 대금 출금 시 동일한 소비가 중복 집계되지 않아야 한다.

체크카드 사용은 연결 계좌에서 직접 출금되는 지출로 처리한다.

카드사별 청구 기간, 실제 매입일, 할부 수수료 등에 따라 예상 청구 금액과 실제 청구 금액이 다를 수 있으므로 사용자 수정 및 보정 기능을 제공한다.

⸻

11. 통계 기능

11.1 월간 통계

* 월간 총수입
* 월간 총지출
* 월간 저축액
* 수입 대비 지출 및 저축 비율
* 카테고리별 지출
* 결제수단별 지출
* 정기 지출 합계
* 구독 비용 합계
* 비정기 지출 합계
* 전월 대비 수입·지출 변화
* 예정 거래와 확정 거래 비교

11.2 연간 통계

* 월별 수입
* 월별 지출
* 월별 저축
* 연간 수입 합계
* 연간 지출 합계
* 연간 저축 합계
* 카테고리별 연간 지출
* 자산 변화 추이
* 연간 구독 비용

11.3 통계 정책

* 확정 거래만 실제 통계에 반영한다.
* 예정 거래는 별도 항목으로 표시한다.
* 계좌 간 이체는 소비 지출 및 수입에 포함하지 않는다.
* 적금 납입은 저축 통계에 별도로 반영한다.
* 카드 대금 상환은 소비 지출에 중복 반영하지 않는다.
* 환불 및 취소 내역을 반영한다.
* 통계 계산은 원본 거래를 기준으로 수행한다.

⸻

12. 데이터베이스 설계

Room KMP 기반 관계형 데이터베이스를 사용한다.

12.1 주요 테이블

테이블	역할
account	현금, 계좌, 예적금 등 금융자산
category	수입 및 지출 카테고리
ledger_transaction	확정된 거래 내역
recurring_rule	반복 거래 규칙
scheduled_transaction	예정 거래
savings_product	예적금 상세 정보
card_issuer	카드사 정보
card_product	카드 상품 기본 정보
card_product_revision	카드 상품 정책 버전
card_performance_tier	실적 구간
card_performance_rule	실적 인정 및 제외 규칙
card_benefit	카드 혜택
user_card	사용자 보유 카드
user_card_performance_override	사용자 카드별 실적 규칙 변경
card_performance_adjustment	월별 실적 보정
installment_plan	할부 거래 정보
card_billing	카드 결제 및 청구 정보
catalog_metadata	카드 상품 JSON 버전
app_settings	애플리케이션 설정

12.2 주요 Entity 관계

CardIssuer
    └── CardProduct
          ├── CardProductRevision
          │     ├── CardPerformanceTier
          │     ├── CardPerformanceRule
          │     └── CardBenefit
          └── UserCard
                ├── LedgerTransaction
                ├── PerformanceAdjustment
                └── InstallmentPlan
Account
    ├── LedgerTransaction
    ├── SavingsProduct
    └── UserCard
Category
    └── LedgerTransaction
RecurringRule
    └── ScheduledTransaction
          └── LedgerTransaction

12.3 데이터베이스 설계 원칙

* 금액은 Long으로 저장한다.
* 원화 기준 정수 금액을 사용한다.
* ID는 UUID 기반으로 설계한다.
* 생성 시각과 수정 시각을 분리한다.
* 거래 발생 날짜와 생성 시각을 분리한다.
* 실제 거래와 예정 거래를 분리한다.
* 상품 데이터와 사용자 데이터를 분리한다.
* Foreign Key 및 UNIQUE 제약조건을 적극적으로 활용한다.
* 자주 조회하는 날짜, 카드 ID, 계좌 ID 등에 적절한 Index를 적용한다.
* 여러 금융 데이터 변경이 필요한 작업은 DB 트랜잭션으로 처리한다.
* 카테고리, 계좌, 카드의 비활성화 시 기존 거래 내역을 보존한다.
* 데이터베이스 마이그레이션을 지원한다.
* 파괴적 마이그레이션을 기본 정책으로 사용하지 않는다.

⸻

13. 핵심 도메인 모델

다음 모델은 초기 설계안이며 실제 구현 전 데이터 정합성과 도메인 요구사항을 기준으로 구체화한다.

13.1 TransactionType

enum class TransactionType {
    INCOME,
    EXPENSE,
    TRANSFER,
    REFUND,
    CARD_PAYMENT,
    BALANCE_ADJUSTMENT
}

13.2 AccountType

enum class AccountType {
    CASH,
    BANK,
    FIXED_DEPOSIT,
    INSTALLMENT_SAVINGS,
    FLEXIBLE_SAVINGS,
    OTHER
}

13.3 Transaction

data class Transaction(
    val id: String,
    val type: TransactionType,
    val amount: Long,
    val date: LocalDate,
    val postingDate: LocalDate?,
    val accountId: String?,
    val destinationAccountId: String?,
    val cardId: String?,
    val categoryId: String?,
    val description: String,
    val memo: String,
    val performanceTags: Set<ExclusionType>,
    val performanceOverride: PerformanceOverride,
    val originalTransactionId: String?,
    val createdAt: Instant,
    val updatedAt: Instant
)

거래 유형별 필수 필드 및 허용 필드를 검증한다.

복잡한 거래 유형을 하나의 모델로 표현하기 어려운 경우 sealed interface 등의 타입 기반 설계를 검토한다.

13.4 RecurringType

enum class RecurringType {
    SALARY,
    SUBSCRIPTION,
    FIXED_EXPENSE,
    SAVINGS,
    TRANSFER,
    OTHER
}

13.5 CardProduct

data class CardProduct(
    val id: String,
    val revision: Int,
    val issuerId: String,
    val name: String,
    val aliases: List<String>,
    val cardType: CardType,
    val status: CardStatus,
    val performance: PerformancePolicy,
    val benefits: List<CardBenefit>,
    val effectiveFrom: LocalDate,
    val verifiedAt: LocalDate,
    val sourceUrl: String?
)

13.6 UserCard

data class UserCard(
    val id: String,
    val productId: String?,
    val productRevision: Int?,
    val nickname: String,
    val cardType: CardType,
    val targetPerformance: Long,
    val paymentDay: Int?,
    val paymentAccountId: String?,
    val issuedDate: LocalDate?,
    val isActive: Boolean
)

13.7 PerformancePolicy

data class PerformancePolicy(
    val tiers: List<PerformanceTier>,
    val exclusions: Set<ExclusionType>,
    val period: PerformancePeriod,
    val dateBasis: PerformanceDateBasis
)
data class PerformanceTier(
    val minimumAmount: Long,
    val totalBenefitLimit: Long?
)

복잡한 실적 인정 조건은 향후 규칙 모델을 확장하여 처리한다.

⸻

14. 프로젝트 패키지 구조

초기에는 과도한 Gradle 멀티 모듈 구성을 지양하고 Feature 단위 패키지 구조를 사용한다.

MoneyBook/
├── androidApp/
├── iosApp/
├── shared/
│   └── src/
│       ├── commonMain/
│       │   ├── kotlin/
│       │   │   ├── core/
│       │   │   │   ├── database/
│       │   │   │   ├── network/
│       │   │   │   ├── designsystem/
│       │   │   │   ├── navigation/
│       │   │   │   ├── model/
│       │   │   │   ├── datetime/
│       │   │   │   └── util/
│       │   │   ├── feature/
│       │   │   │   ├── ledger/
│       │   │   │   ├── asset/
│       │   │   │   ├── savings/
│       │   │   │   ├── card/
│       │   │   │   ├── catalog/
│       │   │   │   ├── recurring/
│       │   │   │   ├── statistics/
│       │   │   │   ├── search/
│       │   │   │   └── settings/
│       │   │   ├── di/
│       │   │   └── App.kt
│       │   └── composeResources/
│       │       └── files/
│       │           ├── manifest.json
│       │           └── cards.json
│       ├── commonTest/
│       ├── androidMain/
│       └── iosMain/
├── gradle/
│   └── libs.versions.toml
├── settings.gradle.kts
└── README.md

Feature 내부 구조

feature/card/
├── data/
│   ├── local/
│   ├── remote/
│   ├── mapper/
│   └── repository/
├── domain/
│   ├── model/
│   ├── repository/
│   ├── service/
│   └── usecase/
└── presentation/
    ├── list/
    ├── detail/
    ├── register/
    └── component/

아키텍처 의존성 규칙

Presentation -> Domain
Data -> Domain

* Domain은 Presentation과 Data 구현체에 의존하지 않는다.
* Domain Model에 Room Entity 또는 네트워크 DTO를 직접 사용하지 않는다.
* Entity, DTO, Domain Model을 필요한 경우 Mapper로 변환한다.
* ViewModel이 DAO에 직접 접근하지 않는다.
* 복잡한 비즈니스 로직을 ViewModel에서 처리하지 않는다.
* Feature 간 직접적인 구현 의존성을 최소화한다.
* 공통 금융 모델 및 도메인 엔진은 여러 Feature에서 재사용할 수 있도록 구성한다.

⸻

15. 기능 간 연동 시나리오

15.1 구독 서비스 등록

사용자가 다음 구독을 등록한다.

서비스: 넷플릭스
금액: 13,500원
결제일: 매월 20일
결제수단: 생활비 신용카드

시스템 동작:

1. RecurringRule 생성
2. 미래 ScheduledTransaction 생성
3. 가계부 달력에 구독 결제 예정 내역 표시
4. 정기관리 화면에 다음 결제일 표시
5. 카드 실적 인정 조건에 따라 예정 실적에 반영
6. 결제 확정 시 Transaction 생성
7. 월간 지출 통계 갱신
8. 카드 실적 갱신
9. 카드 미상환 부채 갱신
10. 예상 카드 청구 금액 갱신

15.2 적금 등록

상품명: 정기적금
납입액: 500,000원
납입일: 매월 5일
출금 계좌: 월급 통장

시스템 동작:

1. 적금 계좌 및 SavingsProduct 생성
2. 정기 이체 규칙 생성
3. 미래 납입 예정 거래 생성
4. 가계부 달력에 저축 예정 표시
5. 납입 확정 시 계좌 간 이체 처리
6. 적금 잔액 증가
7. 출금 계좌 잔액 감소
8. 월간 저축 통계 갱신
9. 전체 금융자산 유지

15.3 신용카드 거래 등록

거래명: 저녁 식사
금액: 45,000원
결제수단: 생활비 신용카드

시스템 동작:

1. 지출 거래 생성
2. 카드 부채 갱신
3. 가계부 및 월간 지출 통계 갱신
4. 카드 상품 실적 규칙 검사
5. 카드 실적 갱신
6. 예상 청구 금액 갱신

모든 화면은 동일한 원본 거래 데이터를 기반으로 동작해야 한다.

기능별로 동일한 금융 거래를 중복 저장하지 않는다.

⸻

16. 백업 및 데이터 관리

초기 필수 기능

* 전체 사용자 데이터 백업
* 백업 파일 복구
* CSV 거래 내역 내보내기
* JSON 기반 전체 데이터 내보내기
* 백업 데이터 버전 관리
* 복구 전 유효성 검증
* 복구 실패 시 기존 데이터 유지

백업 파일에는 개인 금융 정보가 포함되므로 암호화 및 안전한 파일 공유 방식을 고려한다.

백업 및 복구 과정에서도 데이터 정합성을 유지한다.

위플 가계부의 내보내기 형식이 확인되고 데이터 이용이 가능한 경우 기존 거래 내역 가져오기 기능을 추가로 검토한다.

⸻

17. 테스트 전략

금융 데이터의 정확성이 프로젝트의 핵심 품질 기준이다.

UI 테스트보다 핵심 도메인 로직에 대한 테스트를 우선적으로 작성한다.

17.1 거래 및 자산 테스트

* 수입 등록 시 잔액 증가
* 지출 등록 시 잔액 감소
* 거래 수정 및 삭제 후 잔액 재계산
* 계좌 간 이체 시 전체 자산 유지
* 적금 납입이 소비 지출에 포함되지 않음
* 예적금 만기 원금과 이자 분리
* 신용카드 사용 시 카드 부채 증가
* 신용카드 대금 상환 시 소비 중복 집계 방지
* 체크카드 사용 시 연결 계좌 잔액 감소
* 환불 및 부분 환불 처리

17.2 반복 거래 테스트

* 매일, 매주, 매월, 매년 반복
* 반복 간격 계산
* 월말 처리
* 윤년 처리
* 시작일 및 종료일 검증
* 동일 거래 중복 생성 방지
* 특정 회차 변경
* 특정 회차 건너뛰기
* 반복 규칙 일시정지
* 반복 규칙 종료
* 과거 확정 거래 보존
* 예정 거래 중복 확정 방지
* 앱 재실행 시 누락 일정 처리

17.3 카드 실적 테스트

* 일반 카드 지출 실적 포함
* 실적 제외 항목 적용
* 거래별 수동 인정 및 제외
* 실적 미확인 거래 처리
* 실적 구간 경계값 계산
* 전월과 이번 달 실적 분리
* 예정 실적과 실제 실적 분리
* 취소 및 부분 취소 처리
* 월별 실적 보정
* 상품 정책 변경에 따른 적용 버전 검증
* 카드 대금 상환 실적 제외

17.4 카드 상품 업데이트 테스트

* 최초 설치 시 내장 JSON 로드
* 동일 버전 다운로드 생략
* 새로운 버전 업데이트
* 잘못된 JSON 파싱 실패
* 지원하지 않는 Schema Version
* 파일 해시 불일치
* 카드 상품 ID 중복
* 업데이트 실패 후 기존 데이터 유지
* 업데이트 과정에서 앱 종료
* 단종 카드 데이터 유지
* 사용자 설정 보존
* 과거 상품 Revision 유지

17.5 통계 및 백업 테스트

* 월간 및 연간 집계
* 사용자 지정 월 시작일
* 확정 거래와 예정 거래 분리
* 이체 및 카드 대금 중복 집계 방지
* 백업 및 복구 후 데이터 일치
* 잘못된 백업 데이터 처리
* DB Migration 후 기존 데이터 유지

⸻

18. 개발 우선순위

Phase 1. 프로젝트 초기 설정

* KMP 프로젝트 생성
* Android 및 iOS 실행 환경 구성
* Compose Multiplatform 설정
* Room KMP 설정
* Koin 설정
* Navigation 설정
* 디자인 시스템 구성
* 공통 테스트 환경 구성

Phase 2. 핵심 금융 도메인

* Transaction 모델 설계
* Account 모델 설계
* Category 모델 설계
* 금융 거래 처리 정책 정의
* Asset Accounting Engine 구현
* 계좌 이체 및 잔액 계산
* 단위 테스트 작성

Phase 3. 기본 가계부

* 달력 UI
* 거래 등록
* 거래 수정 및 삭제
* 일별 거래 내역
* 카테고리 관리
* 결제수단 선택
* 자산 목록 및 상세 화면

Phase 4. 카드 상품 카탈로그

* JSON Schema 설계
* GitHub 데이터 저장소 구성
* 카드 상품 데이터 구축
* JSON 검증 스크립트
* 내장 카드 상품 데이터
* Manifest 조회
* 카드 상품 업데이트
* 로컬 카드 상품 검색

Phase 5. 카드 관리

* 상품 검색 기반 카드 등록
* 직접 카드 등록
* 카드별 목표 실적
* Card Performance Engine 구현
* 실적 제외 조건
* 실적 구간 계산
* 카드 혜택 조회
* 실적 보정

Phase 6. 반복 거래

* RecurringRule 설계
* ScheduledTransaction 설계
* Recurring Transaction Engine 구현
* 정기 수입
* 고정 지출
* 구독 관리
* 자동이체
* 미래 가계부 표시
* 예정 거래 확정

Phase 7. 예적금 관리

* 예적금 상품 등록
* 납입 일정 생성
* 납입 내역 및 회차 관리
* 예상 이자 계산
* 만기 관리
* 중도 해지

Phase 8. 기능 통합

* 예정 거래와 카드 실적 연동
* 정기 거래와 자산 연동
* 월별 및 연도별 통계
* 검색 및 필터링
* 사용자 경험 개선

Phase 9. 안정화 및 초기 출시

* 백업 및 복구
* CSV 내보내기
* 라이트 및 다크 모드
* 데이터베이스 Migration
* 도메인 테스트
* Android 및 iOS 실기기 테스트
* 앱스토어 배포 준비

Phase 10. 추가 기능

* 상세 카드 청구 및 할부 관리
* 결제 예정일 알림
* 예적금 만기 알림
* 카드 실적 마감 알림
* 홈 화면 위젯
* 카드 혜택별 할인 한도 계산
* 클라우드 동기화
* 카드 상품 정보 API 서버 전환 검토

⸻

19. 개발 원칙 및 Claude 협업 지침

Claude는 본 프로젝트의 Kotlin Multiplatform 개발 파트너로서 동작한다.

19.1 코드 작성 원칙

* Kotlin의 언어적 특성과 관용적인 작성 방식을 활용한다.
* 객체지향 설계 및 함수형 프로그래밍의 장점을 적절히 활용한다.
* SOLID 원칙을 고려하되 과도한 추상화를 피한다.
* 불변 데이터 모델을 우선적으로 사용한다.
* 가능한 경우 순수 함수로 계산 로직을 구현한다.
* ViewModel과 UI에 비즈니스 로직을 집중시키지 않는다.
* 테스트 가능한 구조를 우선한다.
* 불필요한 외부 라이브러리 의존성을 지양한다.
* 금액 계산에 Float 또는 Double을 사용하지 않는다.
* 플랫폼 종속 API를 commonMain에서 직접 사용하지 않는다.
* 예외 상황과 데이터 정합성을 중요하게 고려한다.

19.2 설계 및 구현 방식

새로운 기능을 개발할 때 다음 순서로 진행한다.

1. 요구사항 분석
2. 기존 코드 및 데이터 구조 확인
3. 도메인 모델과 책임 정의
4. 데이터 흐름 설계
5. 예외 상황 분석
6. 인터페이스 및 구현 설계
7. 핵심 테스트 케이스 정의
8. 기능 구현
9. 테스트 및 검증
10. 구현 결과와 설계 의도 설명

단순히 동작하는 코드를 작성하는 것이 아니라 해당 구조를 선택한 이유를 설명한다.

19.3 협업 시 준수 사항

* 기존 프로젝트 구조와 코드 컨벤션을 먼저 확인한다.
* 사용자의 명시적인 요청 없이 전체 프로젝트 구조를 변경하지 않는다.
* 불필요한 기능을 임의로 추가하지 않는다.
* 이미 제외하기로 한 기능을 반복적으로 제안하지 않는다.
* 새로운 라이브러리를 추가할 때 도입 목적과 대안을 설명한다.
* 최신 라이브러리 API 및 KMP 지원 여부는 공식 문서를 확인한다.
* 존재하지 않는 API 또는 라이브러리를 임의로 생성하지 않는다.
* 금융 상품의 실제 혜택이나 실적 조건을 추측하여 작성하지 않는다.
* 코드 예시와 실제 운영 데이터를 구분한다.
* 데이터 손실을 유발할 수 있는 변경은 사전에 설명한다.
* 기능 단위로 구현 범위를 작게 나누어 진행한다.
* 중요한 아키텍처 변경 사항은 사용자와 합의한 후 적용한다.
* 코드 변경 시 관련 테스트 및 문서 변경을 함께 고려한다.
* 구현 및 테스트하지 않은 기능을 완료되었다고 표현하지 않는다.

19.4 문서 관리

프로젝트 진행에 따라 다음 문서를 유지한다.

docs/
├── PROJECT_SPEC.md
├── ARCHITECTURE.md
├── DATABASE.md
├── CARD_CATALOG.md
├── CARD_PERFORMANCE.md
├── RECURRING_TRANSACTION.md
├── ACCOUNTING_RULES.md
├── TEST_STRATEGY.md
├── ROADMAP.md
└── adr/

주요 기술 및 설계 결정은 ADR(Architecture Decision Record)로 관리한다.

⸻

20. 최종 프로젝트 목표

위플 가계부처럼 편리하게 수입과 지출을 기록할 수 있으면서 다음 기능을 하나의 서비스에서 관리하는 것을 목표로 한다.

* 가계부
* 월간 수입
* 개인 금융자산
* 예금 및 적금
* 카드 혜택 및 실적
* 카드 결제 예정일
* 구독 서비스
* 고정 지출
* 정기 금융 일정
* 미래 가계부 자동 작성

프로젝트의 핵심 차별화 요소는 기능의 개수가 아니라 기능 간의 유기적인 연결이다.

사용자가 금융 거래를 한 번만 등록하면 가계부, 자산, 카드 실적, 통계, 금융 일정에 자동으로 반영되어야 한다.

초기 버전은 서버 없이 동작하며 카드 상품 정보만 GitHub JSON 배포 방식을 활용한다.

사용자가 기존 가계부 앱을 대체하여 실제 일상생활에서 지속적으로 사용할 수 있는 수준의 편의성과 데이터 정확성을 확보하는 것을 최종 목표로 한다.