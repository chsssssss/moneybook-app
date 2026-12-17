package io.github.chsssssss.moneybook.feature.settings.data.backup

import io.github.chsssssss.moneybook.feature.settings.domain.model.BACKUP_FORMAT_VERSION
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupError
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupSnapshot
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupTable
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupValue
import io.github.chsssssss.moneybook.feature.settings.domain.repository.BackupCodec
import io.github.chsssssss.moneybook.feature.settings.domain.repository.DecodedBackup
import kotlin.time.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/**
 * 백업 JSON 형식(형식 버전 1):
 * ```
 * {"format":"moneybook-backup","formatVersion":1,"schemaVersion":6,"appVersion":1,
 *  "createdAt":"2026-12-17T09:00:00Z",
 *  "tables":[{"name":"account","columns":["id",...],"rows":[["a1",...],...]}]}
 * ```
 * INTEGER 값은 JSON 정수, TEXT 값은 JSON 문자열, 빈 값은 null. 그 밖의 값(실수·참거짓)은 형식 오류다.
 */
class JsonBackupCodec : BackupCodec {
    private val json = Json { prettyPrint = false }

    override fun encode(snapshot: BackupSnapshot): String {
        val root = buildJsonObject {
            put(KEY_FORMAT, FORMAT_NAME)
            put(KEY_FORMAT_VERSION, snapshot.formatVersion)
            put(KEY_SCHEMA_VERSION, snapshot.schemaVersion)
            put(KEY_APP_VERSION, snapshot.appVersion)
            put(KEY_CREATED_AT, snapshot.createdAt.toString())
            put(
                KEY_TABLES,
                buildJsonArray {
                    snapshot.tables.forEach { table ->
                        add(
                            buildJsonObject {
                                put(KEY_NAME, table.name)
                                put(KEY_COLUMNS, JsonArray(table.columns.map(::JsonPrimitive)))
                                put(KEY_ROWS, JsonArray(table.rows.map { row -> JsonArray(row.map(::encodeValue)) }))
                            },
                        )
                    }
                },
            )
        }
        return json.encodeToString(JsonElement.serializer(), root)
    }

    override fun decode(text: String): DecodedBackup = try {
        val root = json.parseToJsonElement(text).jsonObject
        if (root.string(KEY_FORMAT) != FORMAT_NAME) throw MalformedBackup()
        val formatVersion = root.int(KEY_FORMAT_VERSION)
        if (formatVersion != BACKUP_FORMAT_VERSION) {
            DecodedBackup.Failure(BackupError.UnsupportedFormat(formatVersion))
        } else {
            DecodedBackup.Success(
                BackupSnapshot(
                    formatVersion = formatVersion,
                    schemaVersion = root.int(KEY_SCHEMA_VERSION),
                    appVersion = root.int(KEY_APP_VERSION),
                    createdAt = Instant.parse(root.string(KEY_CREATED_AT)),
                    tables = root.array(KEY_TABLES).map { decodeTable(it.jsonObject) },
                ),
            )
        }
    } catch (e: IllegalArgumentException) {
        // SerializationException·NumberFormatException·잘못된 Instant·jsonObject 캐스트 실패가 모두 여기로 온다.
        DecodedBackup.Failure(BackupError.Malformed)
    }

    private fun decodeTable(obj: JsonObject) = BackupTable(
        name = obj.string(KEY_NAME),
        columns = obj.array(KEY_COLUMNS).map { it.stringValue() },
        rows = obj.array(KEY_ROWS).map { row -> row.jsonArray.map(::decodeValue) },
    )

    private fun encodeValue(value: BackupValue?): JsonElement = when (value) {
        null -> JsonNull
        is BackupValue.Integer -> JsonPrimitive(value.value)
        is BackupValue.Text -> JsonPrimitive(value.value)
    }

    private fun decodeValue(element: JsonElement): BackupValue? {
        if (element is JsonNull) return null
        val primitive = element.jsonPrimitive
        if (primitive.isString) return BackupValue.Text(primitive.content)
        return BackupValue.Integer(primitive.longOrNull ?: throw MalformedBackup())
    }

    private fun JsonObject.string(key: String): String = (this[key] ?: throw MalformedBackup()).stringValue()

    private fun JsonObject.int(key: String): Int {
        val primitive = (this[key] ?: throw MalformedBackup()).jsonPrimitive
        if (primitive.isString) throw MalformedBackup()
        return primitive.intOrNull ?: throw MalformedBackup()
    }

    private fun JsonObject.array(key: String): JsonArray = (this[key] ?: throw MalformedBackup()).jsonArray

    private fun JsonElement.stringValue(): String {
        val primitive = jsonPrimitive
        if (!primitive.isString) throw MalformedBackup()
        return primitive.content
    }

    private class MalformedBackup : IllegalArgumentException()

    private companion object {
        const val FORMAT_NAME = "moneybook-backup"
        const val KEY_FORMAT = "format"
        const val KEY_FORMAT_VERSION = "formatVersion"
        const val KEY_SCHEMA_VERSION = "schemaVersion"
        const val KEY_APP_VERSION = "appVersion"
        const val KEY_CREATED_AT = "createdAt"
        const val KEY_TABLES = "tables"
        const val KEY_NAME = "name"
        const val KEY_COLUMNS = "columns"
        const val KEY_ROWS = "rows"
    }
}
