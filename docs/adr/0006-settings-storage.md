# ADR-0006: 설정 저장소

- 상태: 확정 (PLAN D3, 2026-12-16)
- 관련: PLAN C4, 1.4

## 결정

DataStore를 쓰지 않고, 사용자 설정은 Room의 `app_settings` 테이블에 키-값으로 저장한다.

```
app_settings(
  key        TEXT PRIMARY KEY,
  value      TEXT NOT NULL,
  created_at INTEGER NOT NULL,  -- epoch millis
  updated_at INTEGER NOT NULL
)
```

- 설정 항목마다 열을 추가하지 않는다. 항목이 늘어도 스키마 변경이 필요 없다.
- 값의 해석(타입 변환, 알 수 없는 값의 기본값 처리)은 `feature/settings/data`의 Repository가 맡는다.
  예: `theme_mode` = `SYSTEM` | `LIGHT` | `DARK`, 알 수 없는 값이면 `SYSTEM`.
- 키 문자열은 `SettingKeys`에 모으고, 한 번 배포한 키 이름은 바꾸지 않는다.
- 카탈로그 확인 시각 등 카탈로그 관련 값은 Phase 6의 `catalog_metadata`에 둔다.
- 사용자 데이터와 같은 DB라서 JSON 백업에 자동으로 포함되고, 다른 데이터와 같은 트랜잭션으로 바꿀 수 있다.

## 대안

- DataStore: 저장소가 둘이 되어 백업·트랜잭션 경계가 복잡해진다.
- 설정마다 열을 둔 단일 행 테이블: 타입 안전하지만 설정 추가마다 마이그레이션이 필요하다.
