package io.github.chsssssss.moneybook

import android.content.Context
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import io.github.chsssssss.moneybook.core.util.DocumentPicker
import io.github.chsssssss.moneybook.core.util.DocumentType
import io.github.chsssssss.moneybook.core.util.OpenDocumentResult
import io.github.chsssssss.moneybook.core.util.SaveDocumentResult
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Storage Access Framework로 파일을 저장·연다. [MainActivity.onCreate]에서 [attach]로 런처를 등록한다
 * (런처는 액티비티가 STARTED 되기 전에 등록해야 한다). 액티비티가 다시 만들어지면 다시 등록된다.
 * 진행 중에 액티비티가 다시 만들어지면 결과를 받지 못하고 취소로 처리된다.
 */
class ActivityDocumentPicker(private val context: Context) : DocumentPicker {
    private var createLaunchers: Map<DocumentType, ActivityResultLauncher<String>> = emptyMap()
    private var openLauncher: ActivityResultLauncher<Array<String>>? = null
    private var pending: CompletableDeferred<Uri?>? = null

    fun attach(activity: ComponentActivity) {
        pending?.complete(null)
        pending = null
        createLaunchers = DocumentType.entries.associateWith { type ->
            activity.registerForActivityResult(ActivityResultContracts.CreateDocument(type.mimeType)) { uri -> pending?.complete(uri) }
        }
        openLauncher = activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> pending?.complete(uri) }
    }

    override suspend fun save(fileName: String, type: DocumentType, content: String): SaveDocumentResult {
        val launcher = createLaunchers[type] ?: return SaveDocumentResult.Failed
        val uri = pick { launcher.launch(fileName) } ?: return SaveDocumentResult.Cancelled
        return withContext(Dispatchers.IO) {
            try {
                val stream = context.contentResolver.openOutputStream(uri, "wt") ?: return@withContext SaveDocumentResult.Failed
                stream.use { it.write(content.encodeToByteArray()) }
                SaveDocumentResult.Saved
            } catch (e: IOException) {
                SaveDocumentResult.Failed
            } catch (e: SecurityException) {
                SaveDocumentResult.Failed
            }
        }
    }

    override suspend fun open(type: DocumentType): OpenDocumentResult {
        val launcher = openLauncher ?: return OpenDocumentResult.Failed
        // 일부 파일 관리자는 .json을 application/octet-stream으로 알려 주므로 함께 허용한다. 내용은 복구 전에 검증한다.
        val uri = pick { launcher.launch(arrayOf(type.mimeType, "application/octet-stream", "text/plain")) }
            ?: return OpenDocumentResult.Cancelled
        return withContext(Dispatchers.IO) {
            try {
                val stream = context.contentResolver.openInputStream(uri) ?: return@withContext OpenDocumentResult.Failed
                OpenDocumentResult.Opened(stream.use { it.readBytes().decodeToString(throwOnInvalidSequence = true) })
            } catch (e: IOException) {
                OpenDocumentResult.Failed
            } catch (e: SecurityException) {
                OpenDocumentResult.Failed
            } catch (e: CharacterCodingException) {
                OpenDocumentResult.Failed
            }
        }
    }

    private suspend fun pick(launch: () -> Unit): Uri? = withContext(Dispatchers.Main) {
        if (pending != null) return@withContext null
        val deferred = CompletableDeferred<Uri?>()
        pending = deferred
        try {
            launch()
            deferred.await()
        } finally {
            pending = null
        }
    }
}
