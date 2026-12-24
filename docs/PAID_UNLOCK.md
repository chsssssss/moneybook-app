# 유료 기능 잠금 계획 (초안)

> 작성: 2026-12-24 · 상태: **계획만 있음. 코드, 라이브러리, DB는 바꾸지 않았다.**
> `[결정 필요]`는 사용자가 정하기 전까지 구현하지 않는다. 정할 항목은 1장에 모았고 PLAN.md 8장의 D10~D14와 같다.
> 출처 번호는 9장에 있다. "판단"은 문서에 직접 답이 없어 고른 의견이다.

## 1. 정할 것

| # | 항목 | 추천 | 상태 |
|---|---|---|---|
| D10 | 잠글 기능 | 위젯, 캡처 입력, 여러 줄 입력을 한 상품으로 묶는다. 나머지는 무료 | `[결정 필요]` |
| D11 | 넣는 시점과 기존 사용자 | 첫 공개 버전부터 넣는다. 테스터에게는 스토어 코드로 무료로 준다 | `[결정 필요]` |
| D12 | 가격 | 6,900원 한 번 결제 | `[결정 필요]` |
| D13 | 결제 라이브러리 | Android는 Play Billing 9.2.1, iOS는 시스템 StoreKit 2 | `[결정 필요]` |
| D14 | 사업자등록과 판매자 정보 공개 | 유료화를 확정하기 전에 먼저 확인한다 | `[결정 필요]` |

**D14가 가장 먼저다.** 한국에 있는 개발자가 App Store에서 유료 상품을 팔려면 사업자등록번호가 필요하고, Google Play에서 수익을 내는 개인 계정은 전체 주소가 공개된다(6장). 이것이 어려우면 나머지 결정은 의미가 없다.

## 2. 무료와 유료 (D10)

2026-12-22 사용자 의견: 유료화하면 내보내기만 무료, 위젯·캡처 입력·이어서 적기는 유료 후보. "이어서 적기"는 여러 줄 입력(#93)으로 읽었다.

| 기능 | 구분 | 메모 |
|---|---|---|
| 한 건씩 입력, 달력, 자산, 카드·실적, 고정 지출, 예적금, 통계, 검색 | 무료 | 가계부의 기본 기능 |
| 백업 만들기, CSV 내보내기 | 무료 | 사용자 의견 |
| 백업 복구 | 무료 | 추천. 복구가 막히면 무료 백업이 쓸모없어진다 |
| 저녁 기록 알림, 연말정산 | 무료 | 추천. 유료 후보로 말한 적이 없다. D10에서 함께 확인한다 |
| 여러 줄 입력 (#93) | 유료 후보 | |
| 캡처로 입력 (#99) | 유료 후보 | 결과가 여러 줄 입력 창으로 들어가므로 여러 줄 입력보다 넓게 열 수 없다 |
| Android 홈 화면 위젯 (#98) | 유료 후보 | iOS 위젯은 아직 없다. iOS 상품 설명에 위젯을 적지 않는다 |

잠금 원칙:

- **기록은 잠그지 않는다.** 유료 기능으로 넣은 거래도 결제 여부와 관계없이 보고, 고치고, 지우고, 내보낼 수 있다.
- 잠긴 버튼은 숨기지 않고, 누르면 무엇이 열리는지와 가격을 보여 준다. 저절로 뜨는 결제 창은 만들지 않는다.
- 잠긴 위젯에는 금액 대신 안내 문구를 보여 주고, 누르면 안내 화면을 연다.

## 3. 결제 방식

상품은 스토어마다 하나이고 한 번 사면 계속 쓴다. Google Play는 소비하지 않는 일회성 제품, App Store는 비소모성 앱 내 구입이다. 앱 안의 기능을 여는 결제에는 App Store의 앱 내 구입을 써야 하고, 자체 라이선스 키로 여는 방식은 금지된다 [1].

- 앱 자체를 유료로 파는 방식은 고르지 않는다. 기본 기능이 무료여야 하고, Google Play에서는 한 번 무료로 낸 앱을 유료로 바꿀 수 없다 [2].
- 구매는 스토어 계정에 묶인다. Android에서 산 사람이 iPhone에서 쓰려면 다시 사야 한다. 회원가입과 서버가 없어 이어 줄 방법이 없으므로 안내 화면에 적는다.
- 가격은 앱에 적어 두지 않고 스토어에서 받은 값을 그대로 보여 준다.

## 4. 서버 없이 구매 확인하기

스토어의 답이 기준이고, 앱이 저장하는 값은 오프라인용 사본이다.

| 상황 | Android (Play Billing) | iOS (StoreKit 2) |
|---|---|---|
| 확인 시점 | 연결됐을 때와 앱이 앞으로 올 때 `queryPurchasesAsync()` [3] | 앱을 켤 때 `Transaction.currentEntitlements`, 켜 있는 동안 `Transaction.updates` [4][5] |
| 구매 직후 | `PURCHASED`일 때만 열고 3일 안에 `acknowledge`. 놓치면 자동 환불되고 권한이 없어진다 [3] | 검증된 거래만 열고 `finish()` 호출 [4] |
| 결제 대기 | `PENDING`이면 열지 않고 "결제 확인 중"으로 표시 [3] | 결과가 대기이면 열지 않고 `updates`를 기다린다 |
| 오프라인 | 공식 문서에 동작 설명이 없다. **앱이 마지막 확인 결과를 저장해 쓴다** | 기기에 저장된 거래를 쓴다. 최신 거래를 받으려면 인터넷이 필요하다 [6] |
| 환불 | 환불 뒤 조회 결과는 문서에 명확하지 않아 실제 계정으로 확인한다 | 환불된 상품은 `currentEntitlements`에서 빠진다 [5] |
| 새 기기·재설치 | 같은 Google 계정이면 다시 조회 | 같은 Apple 계정이면 다시 조회. '구매 복원' 버튼도 둔다(복원 방법 제공은 심사 지침) [1] |

판정 규칙은 domain의 순수 함수 하나로 만든다.

| 스토어 답 | 저장된 값 | 결과 |
|---|---|---|
| 구매 있음 | 무엇이든 | 열림, 사본 저장 |
| 조회 성공, 구매 없음 | 무엇이든 | 잠김, 사본 삭제 |
| 조회 실패(오프라인, 스토어 오류) | 열림 | **열림 유지**, 기간 제한 없음 |
| 조회 실패 | 없음 | 잠김, "인터넷에 연결한 뒤 구매 복원" 안내 |

**사본을 두는 곳.** `app_settings`에 넣지 않는다. 이 테이블은 백업 파일에 들어가므로(ADR-0011) 백업을 다른 사람 기기에서 복구하면 유료 기능까지 열린다. Android는 앱 전용 `SharedPreferences`에 두고 Android 기기 백업에서 뺀다. iOS는 StoreKit이 기기에 보관하므로 따로 저장하지 않는다. DB 스키마는 바뀌지 않는다.

**한계.** Google은 서버에서 구매를 검증하라고 강하게 권한다 [3]. 서버가 없으면 앱을 변조해 잠금을 푸는 것을 완전히 막지 못한다. 막으려고 서버를 두면 local-first 원칙이 깨지므로 이 위험은 받아들이는 쪽을 추천한다(판단).

## 5. 가격과 수수료 (D12)

### 수수료

| 스토어 | 확인한 내용 |
|---|---|
| App Store | 소규모 개발자 프로그램에 **신청하면 15%**. 새 개발자이거나 직전 연도 수익이 100만 달러 이하여야 한다 [7] |
| Google Play, 2026-12-30까지 | 15% 구간에 **등록하면** 연 100만 달러까지 15% [8] |
| Google Play, 한국 2026-12-31부터 | 연 100만 달러까지 10% + Play 결제 수수료. **한국의 결제 수수료율은 도움말에 아직 없다** [9] |

Google Play의 결제 수수료는 이미 시행한 지역에서 5%이고 [9], 한국도 5%라는 언론 보도가 있다 [10]. 공식 발표 전이라 아래 표는 10%와 15%를 함께 적었다. 100만 달러 이하 10% 구간에 따로 등록해야 하는지도 도움말에 없어 Play Console에서 확인해야 한다.

### 선택지

| 가격 | 수수료 10% 뺀 금액 | 수수료 15% 뺀 금액 | 성격 |
|---|---|---|---|
| 4,900원 | 4,410원 | 4,165원 | 부담이 적다 |
| **6,900원 (추천)** | 6,210원 | 5,865원 | 아래 비교 앱의 낮은 쪽 |
| 9,900원 | 8,910원 | 8,415원 | 아래 비교 앱의 중간 |

판매가에 수수료율만 곱한 값이고 부가가치세와 소득세는 빼지 않았다. 한국 구매자에게는 부가세가 포함된 가격을 보여야 하고, 한국 개발자는 Google Play 판매분의 부가세를 직접 처리한다 [11]. 실제 정산액은 이보다 적을 수 있다.

App Store 한국의 가계부 앱(저장된 페이지 기준이라 지금 가격과 다를 수 있다):

| 앱 | 가격 | 페이지 시점 |
|---|---|---|
| 편한가계부 (광고제거) [12] | 앱 9,900원, 구독 별도 | 2026-12-16 |
| 피드 가계부 Pro [13] | 앱 6,900원 | 2026-11-23 |
| 가계부 (At Ease Ltd.) [14] | 평생 29,000원, 구독 별도 | 2026-11-16 |

6,900원은 판단이다. 이 앱은 기본 기능이 모두 무료이고 유료는 편의 기능 세 개라 비교 앱보다 높게 잡을 근거가 없다. 스토어에서 고를 수 있는 금액인지는 상품을 만들 때 확인한다.

## 6. 판매자 준비 (D14, 사용자)

| 항목 | 내용 |
|---|---|
| App Store 사업자등록 | 유료 상품을 팔려면 유료 앱 계약에 동의하고 세금 양식을 내야 한다. **한국 개발자는 사업자등록번호와 90일 안에 발급한 영문 사업자등록증명**이 필요하다(비영리 단체는 고유번호) [15] |
| App Store 공개 정보 | 한국의 개인 개발자는 이메일과 사업자등록번호가 상품 페이지에 보인다 [16] |
| Google Play 공개 정보 | 개인 계정도 수익을 내면 **전체 주소가 공개된다** [17]. 한국 개발자는 연락용 전화번호도 넣어야 한다 [18] |
| Google Play 사업자 정보 | 한국 사업자가 유료 앱이나 인앱 상품을 팔면 사업자등록번호, 통신판매업 신고번호, 신고 기관을 넣는다 [18] |
| 통신판매업 신고 | 직전 연도 거래 50회 미만이거나 간이과세자이면 면제된다고 서울시가 안내한다 [19]. 이 앱의 판매가 어떻게 적용되는지, 면제일 때 Play 양식에 무엇을 적는지는 확인하지 못했다. 구청이나 Google에 물어본다 |

집 주소로 등록하면 그 주소가 공개될 수 있으니 사업자 주소를 먼저 정한다. 세금과 신고 의무는 세무서나 세무사에게 확인한다. 이 문서는 세무 조언이 아니다.

## 7. 시점과 이미 쓰던 사용자 (D11)

앱은 아직 공개되지 않아서 지금 쓰는 사람은 사용자 본인과 앞으로 모집할 테스터뿐이다.

| 안 | 좋은 점 | 어려운 점 |
|---|---|---|
| **A. 첫 공개 버전부터 (추천)** | 쓰던 기능을 빼앗기는 사람이 없고 아래의 예외 처리가 필요 없다 | 사업자등록과 결제 구현이 끝나야 출시할 수 있다 |
| B. 무료로 출시하고 나중에 잠금 | 출시가 빠르고 반응을 보고 정할 수 있다 | 기존 사용자를 가려내야 하고 Android에는 정확한 방법이 없다 |
| C. 유료화하지 않음 | 6장의 준비와 정보 공개가 필요 없다 | 수익이 없다 |

사업자등록이 늦어지면 B로 바꾸고, **B에서는 그전에 설치한 사람에게 세 기능을 계속 무료로 연다.** 가리는 방법은 이렇다.

- **iOS**: `AppTransaction.originalAppVersion`으로 처음 받은 버전을 안다. iOS 16부터 쓸 수 있어 최소 버전과 맞다. iOS에서는 `CFBundleVersion`(지금 1) 값이고 샌드박스에서는 항상 `1.0`이다 [20]. 글자가 아니라 숫자로 비교해야 10이 2보다 작다고 판단하지 않는다.
- **Android**: 같은 역할의 API를 찾지 못했다. 잠금 버전으로 업데이트될 때 기존 기록이 있으면 표시를 남기는 방법이 있지만, 앱을 지우고 다시 깔면 사라진다. 그런 문의에는 프로모션 코드로 대응한다.

테스터 보상: Google Play는 일회성 제품용 프로모션 코드를 앱마다 분기에 500개까지 만들 수 있다 [21]. App Store에는 앱 내 구입용 할인 코드가 있고 무료로도 만들 수 있다. 앱이 배포 준비 상태이고 상품이 승인된 뒤에 쓸 수 있으며, 앱 안에서 코드를 쓰려면 iOS 16.3 이상이어야 한다 [26]. 비소모성 상품에도 되는지는 문서에 분명하지 않아 상품을 만들 때 확인한다.

## 8. 구현할 때

### 라이브러리 (D13)

| 후보 | 버전 (2026-12-24) | 의견 |
|---|---|---|
| **Play Billing + StoreKit 2 직접 연결 (추천)** | `com.android.billingclient:billing` 9.2.1, StoreKit은 iOS에 포함 | 다른 회사 서버를 거치지 않는다. Android 라이브러리 하나만 더한다. minSdk 23이라 앱의 26과 맞다 |
| kmp-iap | 4.6.0 (Apache 2.0) | 공통 코드로 두 스토어를 다룬다. 안에서 Play Billing 9.2.1을 쓴다. 상품이 하나뿐이라 줄어드는 코드가 적고 외부 라이브러리 유지보수에 기대게 된다 |
| RevenueCat | `purchases-kmp` 4.6.0 | 구매 내역이 RevenueCat으로 가고 끌 수 없으며 데이터 보안 양식에 구매 내역 수집을 밝혀야 한다 [22]. 앱의 "외부로 보내지 않음"과 맞지 않아 추천하지 않는다 |

StoreKit 2는 Swift API이고 Kotlin은 순수 Swift 모듈을 직접 부르지 못한다 [23]. 그래서 공통 인터페이스를 Kotlin에 두고 `iosApp`의 Swift 코드가 구현해 시작할 때 Koin으로 넘긴다. Android 구현은 ML Kit과 같이 `androidApp`에 둔다.

### 개인정보와 스토어 양식

| 문서 | 바뀔 점 |
|---|---|
| Play 데이터 보안 (`docs/store/play-data-safety.md`) | Google Play 결제가 사용자에게 직접 받고 앱이 접근하지 않는 결제 정보는 밝히지 않아도 된다 [24]. 앱은 구매 여부를 기기 안에서만 쓰므로 '구매 내역'도 고르지 않는다(판단) |
| 〃 진단 정보 | Play Billing 9.2.1에는 Google로 기록을 보내는 `datatransport` 라이브러리가 들어 있다(배포 파일에서 확인). 무엇을 언제 보내는지 적힌 공식 문서는 찾지 못했다. 지금 답안은 진단 정보를 "캡처를 쓸 때만, 선택"으로 적었으므로 **"필수"로 바꿔야 할 수 있다** |
| 개인정보처리방침 (저장소와 노션) | 결제는 Google과 Apple이 처리하고 개발자는 카드 정보를 받지 않는다는 내용, 구매 여부를 기기에 저장한다는 내용, 스토어가 개발자에게 주는 주문·정산 정보, 위의 진단 정보를 더한다 |
| App Store 개인정보 항목 | "데이터를 수집하지 않음"을 유지한다(판단). 앱 밖에서 입력해 개발자가 볼 수 없는 결제 정보와 Apple이 수집하는 데이터는 밝히지 않아도 된다 [25] |
| `PrivacyInfo.xcprivacy` | iOS에 사본을 저장하지 않으면 그대로다 |
| 스토어 문구 (`docs/store/listing.md`) | 설명과 스크린샷에 나온 기능 중 추가 결제가 필요한 것을 밝힌다(App Store 지침 2.3.2) [1]. 위젯, 캡처, 여러 줄 입력에 "유료" 표시 |
| Android 권한 | `com.android.vending.BILLING`이 자동으로 들어온다. `play-services-location`도 함께 들어오므로 위치 권한이 추가되지 않는지 합쳐진 매니페스트로 확인한다 |

### 작업 순서 (결정 뒤)

1. D10~D14를 확정하고 ADR을 쓴다.
2. 판정 규칙과 `PurchaseStore` 인터페이스를 테스트와 함께 만든다. 라이브러리 추가 없이 할 수 있다.
3. 안내 화면, 잠금 표시, 설정의 '구매 복원'을 만든다. 시안을 먼저 보여 준다.
4. Android에 Play Billing을 붙인다.
5. iOS에 StoreKit 2를 붙인다(맥 필요).
6. 개인정보처리방침, 데이터 보안 답안, 스토어 문구를 고친다.
7. 스토어에 상품을 만들고 테스트 계정으로 확인한다(사용자).

2~4는 맥 없이 할 수 있다. 실제 결제는 스토어 계정에 앱과 상품이 등록되어야 시험할 수 있다.

### 테스트

- 단위 테스트: 4장 판정 표의 모든 줄, 결제 대기에서 완료로 바뀜, 같은 구매가 두 번 전달됨, 조회 실패 뒤 성공, 백업 파일에 구매 상태가 없음, 잠긴 상태에서도 기존 거래의 조회·수정·내보내기가 됨.
- 기기 확인: 구매, 취소, 결제 대기, 비행기 모드로 재시작, 재설치 뒤 복원, 환불 뒤 잠김, 잠긴 위젯.

## 9. 출처

2026-12-24에 확인했다. 일부는 그 전에 저장된 페이지로 읽었으므로 수수료와 가격은 확정 직전에 다시 본다.

1. [App Store 심사 지침 2.3.2, 3.1.1](https://developer.apple.com/app-store/review/guidelines/)
2. [Play: 앱 가격 설정](https://support.google.com/googleplay/android-developer/answer/6334373)
3. [Play Billing 연동](https://developer.android.com/google/play/billing/integrate)
4. [StoreKit Transaction](https://developer.apple.com/documentation/storekit/transaction)
5. [StoreKit currentEntitlements](https://developer.apple.com/documentation/storekit/transaction/currententitlements)
6. [Apple 개발자 포럼: 인터넷 없이 currentEntitlements](https://developer.apple.com/forums/thread/706450) (Apple 직원 답변)
7. [App Store Small Business Program](https://developer.apple.com/kr/app-store/small-business-program/)
8. [Play: 2021년 서비스 수수료 변경](https://support.google.com/googleplay/android-developer/answer/10632485?hl=en)
9. [Play: 낮아진 서비스 수수료](https://support.google.com/googleplay/android-developer/answer/16954621?hl=en)
10. [디지털투데이, 2026-10-15](https://www.digitaltoday.co.kr/en/view/114702/south-korea-google-play-payment-fee-rules-to-change-at-year-end-key-is-real-costs) (언론 보도)
11. [Play: 세율과 부가가치세](https://support.google.com/googleplay/android-developer/answer/138000?hl=en)
12. [편한가계부 (광고제거)](https://apps.apple.com/KR/app/id564730202)
13. [피드 가계부 Pro](https://apps.apple.com/kr/app/id6752629903)
14. [가계부 (At Ease Ltd.)](https://apps.apple.com/KR/app/id6448206280)
15. [App Store Connect: 세금 정보 제공](https://developer.apple.com/help/app-store-connect/manage-tax-information/provide-tax-information/)
16. [App Store Connect: 한국 규정 준수 정보](https://developer.apple.com/help/app-store-connect/manage-compliance-information/manage-korea-compliance-information/)
17. [Play Console 계정에 필요한 정보](https://support.google.com/googleplay/android-developer/answer/13628312?hl=en)
18. [Play: 한국 개발자의 추가 연락처 정보](https://support.google.com/googleplay/android-developer/answer/3255733?hl=en)
19. [서울특별시: 통신판매업 신고 안내](https://news.seoul.go.kr/economy/archives/95)
20. [StoreKit originalAppVersion](https://developer.apple.com/documentation/storekit/apptransaction/originalappversion)
21. [Play Billing 프로모션 코드](https://developer.android.com/google/play/billing/promo)
22. [RevenueCat: Google Play 데이터 보안](https://www.revenuecat.com/docs/platform-resources/google-platform-resources/google-plays-data-safety)
23. [Kotlin: Swift/Objective-C 상호 운용](https://kotlinlang.org/docs/native-objc-interop.html)
24. [Play 데이터 보안 양식 도움말](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en)
25. [App Store 개인정보 항목 안내](https://developer.apple.com/app-store/app-privacy-details/)
26. [App Store Connect: 앱 내 구입 할인 코드](https://developer.apple.com/help/app-store-connect/manage-in-app-purchases/create-offer-codes-for-in-app-purchases/)
