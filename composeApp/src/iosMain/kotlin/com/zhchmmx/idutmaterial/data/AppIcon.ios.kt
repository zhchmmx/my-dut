package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.PlatformContext
import platform.Foundation.NSError
import platform.UIKit.UIApplication
import platform.UIKit.alternateIconName
import platform.UIKit.setAlternateIconName
import platform.UIKit.supportsAlternateIcons
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_async

actual object AppIconService {
    private fun alternateName(choice: AppIconChoice): String? {
        if (choice.style == AppIconStyle.Glyph && choice.color == AppIconColor.Blue) return null
        return "AppIcon${choice.style.pascalKey()}${choice.color.pascalKey()}"
    }

    actual fun current(context: PlatformContext): AppIconChoice {
        val name = UIApplication.sharedApplication.alternateIconName ?: return AppIconChoice()
        for (style in AppIconStyle.entries) {
            for (color in AppIconColor.entries) {
                val choice = AppIconChoice(style, color)
                if (alternateName(choice) == name) return choice
            }
        }
        return AppIconChoice()
    }

    actual fun apply(
        context: PlatformContext,
        choice: AppIconChoice,
        onResult: (Boolean) -> Unit
    ) {
        dispatch_async(dispatch_get_main_queue()) {
            val app = UIApplication.sharedApplication
            if (!app.supportsAlternateIcons) {
                onResult(false)
                return@dispatch_async
            }
            val target = alternateName(choice)
            if (app.alternateIconName == target) {
                onResult(true)
                return@dispatch_async
            }
            app.setAlternateIconName(target, completionHandler = { error: NSError? ->
                dispatch_async(dispatch_get_main_queue()) {
                    onResult(error == null)
                }
            })
        }
    }
}
