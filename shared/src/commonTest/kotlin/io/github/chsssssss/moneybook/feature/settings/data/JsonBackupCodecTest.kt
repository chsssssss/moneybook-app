package io.github.chsssssss.moneybook.feature.settings.data

import io.github.chsssssss.moneybook.feature.settings.data.backup.JsonBackupCodec
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupError
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupSnapshot
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupTable
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupValue
import io.github.chsssssss.moneybook.feature.settings.domain.repository.DecodedBackup
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class JsonBackupCodecTest {
    private val codec = JsonBackupCodec()

    private val snapshot = BackupSnapshot(
        formatVersion = 1,
        schemaVersion = 6,
        appVersion = 3,
        createdAt = Instant.parse("2026-12-17T09:00:00Z"),
        tables = listOf(
            BackupTable(
                "ledger_transaction",
                listOf("id", "amount", "memo", "original_transaction_id"),
                listOf(
                    listOf(BackupValue.Text("t1"), BackupValue.Integer(Long.MAX_VALUE), BackupValue.Text("점심 \"김밥\"\n"), null),
                    listOf(BackupValue.Text("123"), BackupValue.Integer(-1), BackupValue.Text(""), BackupValue.Text("t1")),
                ),
            ),
            BackupTable("category", listOf("id"), emptyList()),
        ),
    )

    @Test
    fun roundTripKeepsTypesAndValues() {
        assertEquals(DecodedBackup.Success(snapshot), codec.decode(codec.encode(snapshot)))
    }

    @Test
    fun textThatLooksNumericStaysText() {
        val decoded = codec.decode(codec.encode(snapshot)) as DecodedBackup.Success
        assertEquals(BackupValue.Text("123"), decoded.snapshot.tables[0].rows[1][0])
    }

    @Test
    fun unknownFormatVersionIsReported() {
        val text = codec.encode(snapshot).replace("\"formatVersion\":1", "\"formatVersion\":2")
        assertEquals(DecodedBackup.Failure(BackupError.UnsupportedFormat(2)), codec.decode(text))
    }

    @Test
    fun malformedInputsAreRejected() {
        val good = codec.encode(snapshot)
        listOf(
            "",
            "not json",
            "[]",
            good.replace("moneybook-backup", "other-app"),
            good.replace("\"schemaVersion\":6", "\"schemaVersion\":\"6\""),
            good.replace("2026-12-17T09:00:00Z", "yesterday"),
            good.replace("9223372036854775807", "1.5"),
            good.replace("9223372036854775807", "true"),
            good.replace("9223372036854775807", "99999999999999999999"),
            good.replace("\"tables\":", "\"tablez\":"),
        ).forEach { text ->
            assertEquals(DecodedBackup.Failure(BackupError.Malformed), codec.decode(text), text)
        }
    }
}
