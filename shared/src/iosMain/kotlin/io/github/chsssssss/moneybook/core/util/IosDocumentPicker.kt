package io.github.chsssssss.moneybook.core.util

import kotlin.coroutines.resume
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.stringWithContentsOfURL
import platform.Foundation.writeToURL
import platform.UIKit.UIApplication
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIViewController
import platform.UniformTypeIdentifiers.UTType
import platform.UniformTypeIdentifiers.UTTypeCommaSeparatedText
import platform.UniformTypeIdentifiers.UTTypeJSON
import platform.darwin.NSObject

/**
 * UIDocumentPickerViewController로 파일을 저장(내보내기 복사)하고 연다(열기 복사).
 * 복사 방식이라 보안 범위 접근이 필요 없다. 임시 파일은 내보낸 뒤 시스템이 정리한다.
 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
class IosDocumentPicker : DocumentPicker {
    /** UIKit은 delegate를 약하게 잡으므로 끝날 때까지 여기서 붙잡는다. */
    private var activeDelegate: PickerDelegate? = null

    override suspend fun save(fileName: String, type: DocumentType, content: String): SaveDocumentResult =
        withContext(Dispatchers.Main) {
            val url = NSURL.fileURLWithPath(NSTemporaryDirectory() + fileName)
            val written = NSString.create(string = content).writeToURL(url, atomically = true, encoding = NSUTF8StringEncoding, error = null)
            if (!written) return@withContext SaveDocumentResult.Failed
            val picker = UIDocumentPickerViewController(forExportingURLs = listOf(url), asCopy = true)
            val urls = present(picker) ?: return@withContext SaveDocumentResult.Failed
            if (urls.isEmpty()) SaveDocumentResult.Cancelled else SaveDocumentResult.Saved
        }

    override suspend fun open(type: DocumentType): OpenDocumentResult =
        withContext(Dispatchers.Main) {
            val picker = UIDocumentPickerViewController(forOpeningContentTypes = listOf(type.utType), asCopy = true)
            picker.allowsMultipleSelection = false
            val urls = present(picker) ?: return@withContext OpenDocumentResult.Failed
            val url = urls.firstOrNull() ?: return@withContext OpenDocumentResult.Cancelled
            val text = NSString.stringWithContentsOfURL(url, encoding = NSUTF8StringEncoding, error = null)
            if (text == null) OpenDocumentResult.Failed else OpenDocumentResult.Opened(text)
        }

    /** 고른 URL 목록(취소면 빈 목록), 띄울 화면이 없으면 `null`. */
    private suspend fun present(picker: UIDocumentPickerViewController): List<NSURL>? {
        val host = topViewController() ?: return null
        return suspendCancellableCoroutine { continuation ->
            val delegate = PickerDelegate { urls ->
                activeDelegate = null
                if (continuation.isActive) continuation.resume(urls)
            }
            activeDelegate = delegate
            picker.delegate = delegate
            host.presentViewController(picker, animated = true, completion = null)
            continuation.invokeOnCancellation { activeDelegate = null }
        }
    }

    private fun topViewController(): UIViewController? {
        var controller = UIApplication.sharedApplication.keyWindow?.rootViewController
        while (controller?.presentedViewController != null) controller = controller.presentedViewController
        return controller
    }

    private val DocumentType.utType: UTType
        get() = when (this) {
            DocumentType.JSON -> UTTypeJSON
            DocumentType.CSV -> UTTypeCommaSeparatedText
        }

    private class PickerDelegate(private val onFinish: (List<NSURL>) -> Unit) : NSObject(), UIDocumentPickerDelegateProtocol {
        override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) {
            onFinish(didPickDocumentsAtURLs.filterIsInstance<NSURL>())
        }

        override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
            onFinish(emptyList())
        }
    }
}
