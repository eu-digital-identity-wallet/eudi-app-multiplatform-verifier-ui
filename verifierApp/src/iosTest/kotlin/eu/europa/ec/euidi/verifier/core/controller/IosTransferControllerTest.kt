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

package eu.europa.ec.euidi.verifier.core.controller

import app.cash.turbine.test
import dev.mokkery.answering.returns
import dev.mokkery.every
import dev.mokkery.mock
import eu.europa.ec.euidi.verifier.core.provider.ResourceProvider
import eu.europa.ec.euidi.verifier.domain.config.model.AttestationType
import eu.europa.ec.euidi.verifier.domain.model.RequestedDocumentDomain
import eu.europa.ec.euidi.verifier.testutil.TestData
import eudiverifier.verifierapp.generated.resources.Res
import eudiverifier.verifierapp.generated.resources.transfer_status_screen_error_not_available_on_ios
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IosTransferControllerTest {

    @Test
    fun `Given a transfer that is not available When its permissions are read Then none is required`() {
        // Given
        val controller = IosTransferController(resourceProvider = mock())

        // When
        val permissions = controller.requiredPermissions

        // Then
        assertTrue(permissions.isEmpty())
    }

    @Test
    fun `Given a request When it is sent Then the only answer says that the transfer is not available on iOS yet`() =
        runTest(StandardTestDispatcher()) {
            // Given
            val message = "The transfer is not available on iOS yet"
            val resourceProvider = mock<ResourceProvider> {
                every {
                    getSharedString(Res.string.transfer_status_screen_error_not_available_on_ios)
                } returns message
            }
            val controller = IosTransferController(resourceProvider = resourceProvider)

            // When
            controller.sendRequest(
                requestedDocs = listOf(
                    RequestedDocumentDomain(
                        documentType = AttestationType.Pid,
                        claims = TestData.pidClaims
                    )
                ),
                retainData = false
            ).test {
                // Then
                assertEquals(
                    TransferStatus.Error(message = message, canRetry = false),
                    awaitItem()
                )
                awaitComplete()
            }
        }
}
