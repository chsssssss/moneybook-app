package io.github.chsssssss.moneybook.feature.ledger.data.capture

import io.github.chsssssss.moneybook.core.util.topViewController
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CaptureLine
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CaptureTextResult
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CaptureTextSource
import kotlin.coroutines.resume
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.Foundation.NSData
import platform.PhotosUI.PHPickerConfiguration
import platform.PhotosUI.PHPickerFilter
import platform.PhotosUI.PHPickerResult
import platform.PhotosUI.PHPickerViewController
import platform.PhotosUI.PHPickerViewControllerDelegateProtocol
import platform.UIKit.UIAdaptivePresentationControllerDelegateProtocol
import platform.UIKit.UIPresentationController
import platform.UIKit.presentationController
import platform.UniformTypeIdentifiers.UTTypeImage
import platform.Vision.VNImageRequestHandler
import platform.Vision.VNRecognizeTextRequest
import platform.Vision.VNRecognizedText
import platform.Vision.VNRecognizedTextObservation
import platform.Vision.VNRequestTextRecognitionLevelAccurate
import platform.darwin.NSObject

/**
 * PHPicker로 사진 한 장을 고르고 Vision으로 기기 안에서 글자를 읽는다(ADR-0021).
 * PHPicker는 고른 사진만 앱에 넘기므로 사진 권한과 Info.plist 문구가 필요 없다.
 */
@OptIn(ExperimentalForeignApi::class)
class IosCaptureTextSource : CaptureTextSource {
    /** UIKit은 delegate를 약하게 잡으므로 끝날 때까지 여기서 붙잡는다. */
    private var activeDelegate: PickerDelegate? = null

    override suspend fun pick(): CaptureTextResult {
        val picked = withContext(Dispatchers.Main) { present() } ?: return CaptureTextResult.Failed
        val result = picked.firstOrNull() ?: return CaptureTextResult.Cancelled
        val data = load(result) ?: return CaptureTextResult.Failed
        val lines = withContext(Dispatchers.Default) { recognize(data) } ?: return CaptureTextResult.Failed
        return CaptureTextResult.Recognized(lines)
    }

    /** 고른 사진(취소면 빈 목록), 띄울 화면이 없으면 `null`. */
    private suspend fun present(): List<PHPickerResult>? {
        val host = topViewController() ?: return null
        val configuration = PHPickerConfiguration().apply {
            filter = PHPickerFilter.imagesFilter
            selectionLimit = 1
        }
        val picker = PHPickerViewController(configuration)
        return suspendCancellableCoroutine { continuation ->
            val delegate = PickerDelegate { results ->
                activeDelegate = null
                if (continuation.isActive) continuation.resume(results)
            }
            activeDelegate = delegate
            picker.delegate = delegate
            // 아래로 쓸어내려 닫은 경우도 취소로 받는다.
            picker.presentationController?.delegate = delegate
            host.presentViewController(picker, animated = true, completion = null)
            continuation.invokeOnCancellation { activeDelegate = null }
        }
    }

    private suspend fun load(result: PHPickerResult): NSData? = suspendCancellableCoroutine { continuation ->
        result.itemProvider.loadDataRepresentationForTypeIdentifier(UTTypeImage.identifier) { data, _ ->
            if (continuation.isActive) continuation.resume(data)
        }
    }

    private fun recognize(data: NSData): List<CaptureLine>? {
        val request = VNRecognizeTextRequest().apply {
            recognitionLevel = VNRequestTextRecognitionLevelAccurate
            recognitionLanguages = listOf("ko-KR", "en-US")
            // 가게 이름과 금액을 다른 낱말로 바꾸지 않게 한다.
            usesLanguageCorrection = false
        }
        val handler = VNImageRequestHandler(data = data, options = emptyMap<Any?, Any?>())
        if (!handler.performRequests(listOf(request), error = null)) return null
        return request.results.orEmpty().filterIsInstance<VNRecognizedTextObservation>().mapNotNull { observation ->
            val text = (observation.topCandidates(1u).firstOrNull() as? VNRecognizedText)?.string ?: return@mapNotNull null
            // Vision의 좌표는 0~1이고 왼쪽 아래가 0이다.
            observation.boundingBox.useContents {
                CaptureLine(
                    text = text,
                    left = (origin.x * SCALE).toInt(),
                    top = ((1 - origin.y - size.height) * SCALE).toInt(),
                    right = ((origin.x + size.width) * SCALE).toInt(),
                    bottom = ((1 - origin.y) * SCALE).toInt(),
                )
            }
        }
    }

    private class PickerDelegate(private val onFinish: (List<PHPickerResult>) -> Unit) :
        NSObject(), PHPickerViewControllerDelegateProtocol, UIAdaptivePresentationControllerDelegateProtocol {
        override fun picker(picker: PHPickerViewController, didFinishPicking: List<*>) {
            picker.dismissViewControllerAnimated(true, completion = null)
            onFinish(didFinishPicking.filterIsInstance<PHPickerResult>())
        }

        override fun presentationControllerDidDismiss(presentationController: UIPresentationController) {
            onFinish(emptyList())
        }
    }

    private companion object {
        const val SCALE = 10_000
    }
}
