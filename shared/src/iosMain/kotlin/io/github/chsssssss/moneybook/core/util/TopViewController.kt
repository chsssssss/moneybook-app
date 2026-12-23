package io.github.chsssssss.moneybook.core.util

import platform.UIKit.UIApplication
import platform.UIKit.UIViewController

/** 시스템 선택 화면을 띄울 가장 위 화면. */
internal fun topViewController(): UIViewController? {
    var controller = UIApplication.sharedApplication.keyWindow?.rootViewController
    while (controller?.presentedViewController != null) controller = controller.presentedViewController
    return controller
}
