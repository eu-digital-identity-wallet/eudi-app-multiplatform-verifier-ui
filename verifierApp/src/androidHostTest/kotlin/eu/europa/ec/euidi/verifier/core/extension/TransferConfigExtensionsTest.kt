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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TransferConfigExtensionsTest {

    //region configureQrOverBle

    @Test
    fun `Given either BLE option switched on When a transfer is configured Then the library receives both of them`() {
        // Given
        val options = listOf(
            true to false,
            false to true,
        )

        // When
        val results = options.map { (useL2Cap, clearBleCache) ->
            TransferConfig {
                configureQrOverBle(useL2Cap = useL2Cap, clearBleCache = clearBleCache)
            }
        }

        // Then
        assertEquals(options, results.map { it.bleUseL2CAP to it.bleClearCache })
    }

    @Test
    fun `Given a transfer When it is configured Then it starts with a QR code and supports both BLE modes`() {
        // When
        val result = TransferConfig {
            configureQrOverBle(useL2Cap = false, clearBleCache = false)
        }

        // Then
        assertEquals(setOf(TransferConfig.EngagementMethod.QR), result.engagementMethods.keys)
        val connectionMethod = result.engagementMethods
            .getValue(TransferConfig.EngagementMethod.QR)
            .single() as MdocConnectionMethodBle
        assertTrue(connectionMethod.supportsPeripheralServerMode)
        assertTrue(connectionMethod.supportsCentralClientMode)
    }

    //endregion
}
