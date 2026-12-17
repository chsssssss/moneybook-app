package io.github.chsssssss.moneybook.feature.catalog.data.remote

/** 카탈로그 배포 설정(ADR-0007). */
object CatalogConfig {
    /**
     * 카탈로그 저장소의 GitHub Pages 주소(끝에 `/` 없이). 저장소가 아직 없어 비워 둔다.
     * 비어 있으면 업데이트 확인을 하지 않고 앱 내장 카탈로그만 쓴다.
     */
    const val BASE_URL: String = ""

    /** manifest의 minAppVersion과 비교하는 앱 버전 코드. androidApp versionCode·iOS CURRENT_PROJECT_VERSION과 같게 올린다. */
    const val APP_VERSION: Int = 1

    /** 앱 내장 cards 파일(composeResources/files). */
    const val BUNDLED_CARDS_PATH = "files/catalog/cards.json"
}
