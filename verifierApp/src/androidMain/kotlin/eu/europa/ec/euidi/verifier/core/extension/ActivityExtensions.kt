/*
 * Copyright (c) 2026 European Commission
 *
 * Licensed under the EUPL, Version 1.2 or - as soon they will be approved by the European
 * Commission - subsequent versions of the EUPL (the "Licence"); You may not use this work
 * except in compliance with the Licence.
 *
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/software/page/eupl
 *
 * Unless required by applicable law or agreed to in writing, software distributed under
 * the Licence is distributed on an "AS IS" basis, WITHOUT WARRANTIES OR CONDITIONS OF
 * ANY KIND, either express or implied. See the Licence for the specific language
 * governing permissions and limitations under the Licence.
 */

package eu.europa.ec.euidi.verifier.core.extension

import android.app.Activity
import android.view.WindowManager

/**
 * Keeps [this] activity's window out of screenshots, screen recordings and the recent-apps preview
 * when [isPrevented] is true, with [WindowManager.LayoutParams.FLAG_SECURE]; dialogs shown over the
 * window inherit it. When false the flag is cleared.
 *
 * @param isPrevented Whether screen capture is prevented, as
 * `ConfigProvider.shouldPreventScreenCapture` sets it.
 */
internal fun Activity.setScreenCapturePrevented(isPrevented: Boolean) {
    if (isPrevented) {
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    } else {
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
}
