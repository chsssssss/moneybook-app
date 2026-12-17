# ADR-0007: 카드 카탈로그 배포·검증 (C13)

- 상태: 확정 (Phase 6 계획·DB v5 스키마 사용자 승인 2026-12-17). 업데이트 흐름은 다음 PR에서 이 문서에 덧붙인다.
- 관련: PLAN C13, Phase 6, 명세 7.3~7.8, 17.4

## 결정

1. **파일 형식**: 명세 7.4 manifest + 7.5 cards 파일(schemaVersion 1). 명세 예시에 더해
   - 상품마다 `issuerName`(카드사 이름, 필수)을 둔다. 카드사로 검색하려면 이름이 있어야 한다.
   - manifest에 선택 필드 `minAppVersion`(C13)을 둔다. 앱 버전 코드가 이보다 낮으면 그 카탈로그를 받지 않는다.
   - 모르는 키는 무시한다. `cardType`(CREDIT·CHECK)과 `status`(ACTIVE·DISCONTINUED)의 모르는 값은 해석 실패,
     표시용인 `period`·`dateBasis`·혜택 `type`의 모르는 값은 OTHER로 받는다.
   - 실적 제외 항목은 이름 그대로 저장하고, 앱이 모르는 이름은 카드 등록 때 건너뛴다.
2. **확인 순서**(`CatalogVerifier`, 순수 함수): manifest schemaVersion → manifest 해석 → minAppVersion →
   버전 비교(같으면 받지 않음, 낮으면 다운그레이드로 거절) → cards 다운로드 → SHA-256 → schemaVersion →
   해석 → manifest와 버전·상품 수 대조 → 내용 검증. 하나라도 실패하면 기존 데이터를 그대로 둔다.
3. **내용 검증**(`CatalogValidator`): 상품 ID 중복, 필수 문자열, revision ≥ 1, 금액·bp ≥ 0,
   실적 구간 최소 금액이 엄격히 오름차순, 저장된 revision보다 낮아지지 않음.
   지금 카탈로그에 없는 기존 상품은 오류가 아니다(단종 상품 데이터 유지).
4. **SHA-256은 순수 Kotlin으로 구현**(`core/util/Sha256`)한다. 공통 코드에 표준 해시 API가 없고,
   이것 하나 때문에 암호 라이브러리를 추가하지 않는다. NIST 예제와 패딩 경계 값으로 테스트한다.
   보안용(서명)이 아니라 전송 무결성 확인용이다.
5. **JSON 해석은 data 계층**(`JsonCatalogDecoder`, kotlinx-serialization)이 하고, domain은 `CatalogDecoder`
   인터페이스만 안다.
6. **카탈로그 저장소(6.1)는 미룬다**: GitHub Pages에는 공개 저장소가 필요하다. 앱의 배포 주소는 설정값으로 두고,
   저장소가 생기면 채운다. 앱 내장 JSON에는 `sample-` 가상 상품만 넣는다. 실제 카드 데이터는 사용자 주도 트랙(T1)이다.

## 저장 (DB 버전 5)

```
card_product(id PK, issuer_id, issuer_name, name, aliases, kind, status, current_revision, search_key, updated_at)
card_product_revision(id PK = "{product_id}@{revision}", product_id → card_product RESTRICT, revision, catalog_version,
  effective_from, verified_at, source_url, notes, annual_fees(JSON), performance(JSON|NULL), benefits(JSON), created_at)
  UNIQUE(product_id, revision)
catalog_metadata(id PK = 1, schema_version, catalog_version, published_at, source, last_checked_at, updated_at)
```

- 명세 12.1의 card_issuer·card_benefit·card_performance_rule·card_performance_tier(상품용)는 따로 두지 않는다.
  실적·혜택·연회비는 조회 조건으로 쓰지 않고 표시·등록 때만 읽으므로 카탈로그 파일과 같은 모양의 JSON 텍스트로 둔다.
- 카탈로그 테이블은 사용자 테이블과 FK를 걸지 않는다(`user_card.catalog_card_id`는 참조 값만 가진다).
- 저장 규칙: 새 상품은 추가, 기존 상품은 이름·별칭·상태·검색 키를 갱신, revision은 없는 것만 추가(INSERT IGNORE)한다.
  `current_revision`은 낮아지지 않는다. 카탈로그에 빠진 상품은 지우지 않는다. 메타데이터는 같은 트랜잭션 끝에 저장한다.
- 검색 키: 이름·별칭·카드사 이름을 소문자·공백 제거로 정규화해 줄바꿈으로 잇고, 정규화한 검색어로 `LIKE`(`%`·`_` 이스케이프) 검색한다.
