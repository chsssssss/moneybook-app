package io.github.chsssssss.moneybook.feature.settings.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.action_ok
import moneybook.shared.generated.resources.ic_chevron_right
import moneybook.shared.generated.resources.settings_licenses
import moneybook.shared.generated.resources.settings_licenses_help
import moneybook.shared.generated.resources.settings_privacy_policy
import moneybook.shared.generated.resources.settings_privacy_policy_help
import moneybook.shared.generated.resources.settings_privacy_policy_open_failed
import moneybook.shared.generated.resources.settings_section_about
import moneybook.shared.generated.resources.settings_version
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** 앱 정보: 버전, 개인정보처리방침, 오픈소스 라이선스. */
@Composable
internal fun AboutSection() {
    val spacing = MoneybookTheme.spacing
    var showLicenses by rememberSaveable { mutableStateOf(false) }
    SettingsSectionHeader(stringResource(Res.string.settings_section_about))
    SettingsCard {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = spacing.lg, vertical = spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SettingsItemTitle(stringResource(Res.string.settings_version), Modifier.weight(1f))
            Text(
                AppInfo.VERSION_NAME,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        PrivacyPolicyRow()
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { showLicenses = true }
                .padding(horizontal = spacing.lg, vertical = spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                SettingsItemTitle(stringResource(Res.string.settings_licenses))
                Text(
                    stringResource(Res.string.settings_licenses_help),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                painter = painterResource(Res.drawable.ic_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (showLicenses) LicensesDialog(onDismiss = { showLicenses = false })
}

/** 개인정보처리방침을 브라우저로 연다. 열 수 있는 앱이 없으면 주소를 보여 준다. */
@Composable
private fun PrivacyPolicyRow() {
    val spacing = MoneybookTheme.spacing
    val uriHandler = LocalUriHandler.current
    var openFailed by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable {
                openFailed = try {
                    uriHandler.openUri(AppInfo.PRIVACY_POLICY_URL)
                    false
                } catch (e: IllegalArgumentException) {
                    true
                }
            }
            .padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            SettingsItemTitle(stringResource(Res.string.settings_privacy_policy))
            Text(
                if (openFailed) {
                    stringResource(Res.string.settings_privacy_policy_open_failed, AppInfo.PRIVACY_POLICY_URL)
                } else {
                    stringResource(Res.string.settings_privacy_policy_help)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            painter = painterResource(Res.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LicensesDialog(onDismiss: () -> Unit) {
    val spacing = MoneybookTheme.spacing
    // 글꼴 라이선스(OFL)는 원문을 함께 배포해야 하므로 앱에 넣은 파일을 그대로 보여 준다.
    val fontLicense by produceState("") { value = Res.readBytes(PRETENDARD_LICENSE_PATH).decodeToString() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.settings_licenses)) },
        text = {
            Column(
                Modifier.heightIn(max = DIALOG_MAX_HEIGHT).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                OPEN_SOURCE_LIBRARIES.forEach { library ->
                    Column {
                        Text(library.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                        Text(
                            library.license,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                HorizontalDivider()
                Text(fontLicense, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_ok)) } },
    )
}

/** 앱 정보 화면에 쓰는 고정값. */
internal object AppInfo {
    /** 앱 버전 표시값. androidApp versionName·iOS MARKETING_VERSION과 같게 올린다. */
    const val VERSION_NAME = "1.0"

    /** 개인정보처리방침 게시 주소. 스토어 등록 주소(`docs/store/listing.md`)와 같게 유지한다. */
    const val PRIVACY_POLICY_URL = "https://app.notion.com/p/43b25d524d6b809e91ddfb5f427170f3"
}

private data class OpenSourceLibrary(val name: String, val license: String)

private const val APACHE_2 = "Apache License 2.0"

/** 앱에 들어가는 오픈소스. 라이브러리를 추가·제거하면 같이 고친다. */
private val OPEN_SOURCE_LIBRARIES = listOf(
    OpenSourceLibrary("Pretendard", "SIL Open Font License 1.1"),
    OpenSourceLibrary("Material Symbols (카테고리 아이콘)", APACHE_2),
    OpenSourceLibrary("Kotlin, kotlinx.coroutines, kotlinx.datetime, kotlinx.serialization", APACHE_2),
    OpenSourceLibrary("Compose Multiplatform", APACHE_2),
    OpenSourceLibrary("AndroidX (Room, SQLite, Lifecycle, Navigation 3, Activity)", APACHE_2),
    OpenSourceLibrary("Koin", APACHE_2),
    OpenSourceLibrary("Ktor", APACHE_2),
    OpenSourceLibrary("OkHttp", APACHE_2),
    OpenSourceLibrary("Google ML Kit (Android 글자 인식)", "ML Kit Terms of Service"),
)

private const val PRETENDARD_LICENSE_PATH = "files/licenses/pretendard_ofl.txt"
private val DIALOG_MAX_HEIGHT = 480.dp
