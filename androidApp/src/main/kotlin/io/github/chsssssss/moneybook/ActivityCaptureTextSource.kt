package io.github.chsssssss.moneybook

import android.content.Context
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.MlKit
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CaptureLine
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CaptureTextResult
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CaptureTextSource
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * 시스템 사진 선택 화면으로 한 장을 고르고, 앱에 들어 있는 ML Kit 한국어 모델로 글자를 읽는다(ADR-0021).
 * 고른 사진만 읽으므로 사진 권한이 필요 없고, 사진을 복사해 두지 않는다.
 * [MainActivity.onCreate]에서 [attach]로 런처를 등록한다([ActivityDocumentPicker]와 같은 방식).
 */
class ActivityCaptureTextSource(private val context: Context) : CaptureTextSource {
    private var launcher: ActivityResultLauncher<PickVisualMediaRequest>? = null
    private var pending: CompletableDeferred<Uri?>? = null

    // 매니페스트에서 자동 시작을 뺐으므로 이 기능을 처음 쓸 때 한 번만 초기화한다. 쓰지 않으면 ML Kit은 동작하지 않는다.
    private val mlKit by lazy { MlKit.initialize(context) }

    fun attach(activity: ComponentActivity) {
        pending?.complete(null)
        pending = null
        launcher = activity.registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> pending?.complete(uri) }
    }

    override suspend fun pick(): CaptureTextResult {
        val launcher = launcher ?: return CaptureTextResult.Failed
        val uri = pickImage(launcher) ?: return CaptureTextResult.Cancelled
        return withContext(Dispatchers.Default) {
            try {
                CaptureTextResult.Recognized(recognize(uri))
            } catch (e: IOException) {
                CaptureTextResult.Failed
            } catch (e: SecurityException) {
                CaptureTextResult.Failed
            } catch (e: MlKitException) {
                CaptureTextResult.Failed
            }
        }
    }

    private suspend fun recognize(uri: Uri): List<CaptureLine> {
        mlKit
        val image = InputImage.fromFilePath(context, uri)
        return TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build()).use { recognizer ->
            recognizer.process(image).await().toCaptureLines()
        }
    }

    private fun Text.toCaptureLines(): List<CaptureLine> = textBlocks.flatMap { it.lines }.mapNotNull { line ->
        line.boundingBox?.let { CaptureLine(line.text, it.left, it.top, it.right, it.bottom) }
    }

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { continuation.resume(it) }
        addOnFailureListener { continuation.resumeWithException(it) }
        addOnCanceledListener { continuation.cancel() }
    }

    private suspend fun pickImage(launcher: ActivityResultLauncher<PickVisualMediaRequest>): Uri? = withContext(Dispatchers.Main) {
        if (pending != null) return@withContext null
        val deferred = CompletableDeferred<Uri?>()
        pending = deferred
        try {
            launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            deferred.await()
        } finally {
            pending = null
        }
    }
}
