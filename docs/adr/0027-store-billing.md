# ADR-0027: 결제는 두 스토어의 공식 기능을 직접 연결하고, 상품을 등록하기 전에는 켜지 않는다

- 상태: 확정 (사용자 승인 2026-12-26: 출시 가격 4,900원, 결제 연결 계획과 Play Billing 추가)
- 관련: ADR-0022(잠금 규칙과 화면), `docs/PAID_UNLOCK.md` 4·8장, `docs/store/`

## 배경

유료 기능의 잠금 규칙과 화면은 있지만 실제 결제가 없어 모든 기능이 열려 있다. 서버가 없으므로 구매는 기기와 스토어 사이에서만 확인한다.

## 결정

1. **라이브러리**: Android는 `com.android.billingclient:billing` 9.2.1을 `androidApp`에만 넣는다. iOS는 시스템 StoreKit 2를 쓰고 라이브러리를 더하지 않는다.
2. **상품**: 두 스토어에 `unlock_all` 하나. 한 번 사면 계속 쓴다(Google Play의 소비하지 않는 일회성 제품, App Store의 비소모성 상품).
3. **가격**: 출시 4,900원, 나중에 6,900원으로 올린다. 앱에는 적지 않고 스토어가 준 값을 보인다. 가격을 바꿀 때 앱을 업데이트하지 않는다.
4. **판매 스위치**: `PurchaseConfig.IS_ON_SALE_GOOGLE_PLAY`와 `IS_ON_SALE_APP_STORE`. 지금은 둘 다 꺼져 있다. 끄면 스토어 구현을 만들지 않아 모든 기능이 열려 있고 결제 라이브러리도 시작하지 않는다. 상품이 없는데 켜면 살 수 없는 기능이 잠기므로 등록한 스토어만 켠다.
5. **Android**: `PlayPurchaseStore`. 결제가 끝난 구매는 바로 확인(acknowledge)하고, 실패하면 다음 조회 때 다시 한다. 3일 안에 하지 않으면 자동 환불된다.
6. **Android 사본**: `FileUnlockCopy`가 `noBackupFilesDir`에 빈 파일을 둔다. 계획에서는 `SharedPreferences`를 백업에서 빼려 했지만, 이 폴더는 처음부터 기기 백업에 들어가지 않아 매니페스트를 고치지 않아도 된다.
7. **iOS**: StoreKit 2는 Swift 전용이라 `iosApp/StoreKitPurchaseClient.swift`가 부르고, Kotlin 인터페이스 `StoreKitClient`를 거쳐 `StoreKitPurchaseStore`가 받는다. 구매 내역은 StoreKit이 기기에 보관하므로 사본을 두지 않는다.
8. **iOS 승인 대기**: 가족 승인 같은 대기는 조회로 알 수 없어 앱이 켜져 있는 동안만 기억한다. 승인되면 `Transaction.updates`로 열린다.

## 대안

- kmp-iap: 공통 코드로 두 스토어를 다루지만 상품이 하나라 줄어드는 코드가 적고 외부 유지보수에 기댄다.
- RevenueCat: 구매 내역이 다른 회사로 가서 앱의 원칙과 맞지 않는다.

## 영향

- DB 스키마는 바뀌지 않는다. Android 권한은 `com.android.vending.BILLING`만 늘어난다. 함께 들어오는 `play-services-location`은 위치 권한을 더하지 않는다(합쳐진 매니페스트로 확인).
- Play Billing에는 Google로 진단 기록을 보내는 `datatransport`가 들어 있다. 판매를 켠 뒤에는 앱을 켤 때 결제 라이브러리가 시작하므로 개인정보처리방침과 데이터 보안 답안에 적었다. 배포 파일에서 기기 정보, 국가·언어, 통신사 코드, 네트워크 종류, 시간대 항목을 보았지만 실제 전송은 확인하지 못했고 공식 설명도 찾지 못했다.
- 서버 검증이 없어 앱을 변조한 사용자를 완전히 막지 못한다. local-first 원칙을 지키려고 받아들인다.

## 판매를 켜기 전에 할 일

1. 사업자등록과 판매자 정보(D14), 두 스토어에 `unlock_all` 등록.
2. 노션 개인정보처리방침과 Play 데이터 보안 양식 갱신.
3. 테스트 계정으로 구매, 취소, 결제 대기, 비행기 모드 재시작, 재설치 뒤 복원, 환불 뒤 잠김, 잠긴 위젯 확인.
4. 등록한 스토어의 스위치를 켠다.
