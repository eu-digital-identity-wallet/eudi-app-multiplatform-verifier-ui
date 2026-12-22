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

import eu.europa.ec.eudi.verifier.core.transfer.TransferConfig
import org.multipaz.mdoc.connectionmethod.MdocConnectionMethodBle
import org.multipaz.util.UUID

/**
 * Configures a transfer that starts with a QR code and continues over Bluetooth Low Energy.
 *
 * Both BLE modes are supported. The wallet's QR code tells which one the transfer uses.
 *
 * @param useL2Cap Whether L2CAP is used when the wallet supports it.
 * @param clearBleCache Whether the cached BLE services are cleared before those of the wallet are
 * read.
 */
internal fun TransferConfig.Builder.configureQrOverBle(
    useL2Cap: Boolean,
    clearBleCache: Boolean
) {
    addEngagementMethod(
        TransferConfig.EngagementMethod.QR,
        MdocConnectionMethodBle(
            supportsPeripheralServerMode = true,
            supportsCentralClientMode = true,
            peripheralServerModeUuid = UUID.randomUUID(),
            centralClientModeUuid = UUID.randomUUID()
        )
    )
    useBleL2CAP(useL2Cap)
    clearBleCacheOnDisconnect(clearBleCache)
}
