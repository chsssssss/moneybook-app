# ADR-0015 카테고리 아이콘

- 상태: 확정 (2026-12-20, 사용자 승인 "DB v8 + Material Symbols")
- 관련: PROJECT_SPEC 5장(카테고리), ADR-0004, `core/model/CategoryIcon.kt`, `core/database/Migrations.kt`(MIGRATION_7_8)

## 배경

사용자 피드백(2026-12-19): "카테고리에 아이콘이었으면 좋겠어", "카테고리도 추가할 수 있었으면 좋겠어".
카테고리는 이름 첫 글자로만 표시해 같은 글자(교통·교육)가 겹쳤고, 추가는 설정 → 카테고리 관리에만 있었다.

## 결정

- `category.icon` TEXT NULL 열을 추가한다(DB v8). 값은 `CategoryIcon.key`(소문자 고정 문자열). null이면 첫 글자로 표시한다.
- 마이그레이션 7→8은 테이블을 새로 만들어 옮긴다(ADD COLUMN은 저장된 CREATE 문이 Room 스키마와 달라짐, v7과 같은 방식).
  기본 카테고리(고정 ID)는 마이그레이션 당시 표로 아이콘을 채운다. 사용자 카테고리는 null로 둔다.
- 그림은 Google Material Symbols Outlined(Apache License 2.0) 32개를 Android 벡터 파일로 앱에 넣는다
  (`composeResources/drawable/ic_cat_*.xml`, 파일마다 출처·라이선스 주석, 앱 정보 라이선스 목록에 표기). 라이브러리는 추가하지 않는다.
- 키 ↔ 그림 짝은 presentation(`CategoryVisuals.kt`)에서만 정한다. domain은 키 enum만 안다.
- 입력 화면 카테고리 목록 끝에 '+ 추가' 칸을 두어 이름·아이콘을 넣고 바로 고른다(`SaveCategoryUseCase` 재사용).
- 백업 형식은 그대로(열을 이름으로 읽고 씀), `SCHEMA_VERSION` = 8. ADR-0011대로 같은 DB 버전 백업만 복구한다.

## 대안

- 아이콘 폰트·아이콘 라이브러리: 의존성이 늘고 크기가 크다. 32개면 벡터 파일로 충분하다.
- 이모지 저장: 플랫폼마다 모양이 달라 디자인 시스템과 맞지 않는다.
- 이름 키워드로 아이콘 추측(스키마 변경 없음): 사용자 카테고리에 맞지 않고 사용자가 고를 수 없다.

## 영향

- v7 백업 파일은 v8 앱에서 복구할 수 없다(기존 정책과 같음). 출시 전이라 영향 작다.
- 아이콘 키는 바꾸지 않는다. 그림을 바꾸려면 `drawable` 매핑만 바꾼다.
