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

import dev.mokkery.mock
import eu.europa.ec.euidi.verifier.core.provider.ResourceProvider
import eu.europa.ec.euidi.verifier.domain.config.model.AttestationType
import eu.europa.ec.euidi.verifier.domain.config.model.ClaimItem
import eu.europa.ec.euidi.verifier.domain.model.DocumentValidityDomain
import eu.europa.ec.euidi.verifier.domain.model.ReceivedDocumentDomain
import eu.europa.ec.euidi.verifier.testutil.TestDocument
import eu.europa.ec.euidi.verifier.testutil.deviceResponse
import kotlinx.coroutines.test.runTest
import org.multipaz.cbor.Tstr
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

class DeviceResponseExtensionsTest {

    private val resourceProvider = mock<ResourceProvider>()

    private val pid = TestDocument()

    private val mdl = TestDocument(
        docType = AttestationType.Mdl.docType,
        claims = mapOf(
            AttestationType.Mdl.namespace to mapOf("family_name" to Tstr("Doe"))
        )
    )

    //region toReceivedDocumentsDomain

    @Test
    fun `Given a response with a correctly signed document When it is mapped Then its claims and its passed checks and its dates are returned`() =
        runTest {
            // Given
            val response = deviceResponse(pid)

            // When
            val result = response.toReceivedDocumentsDomain(resourceProvider) { true }

            // Then
            assertEquals(
                listOf(
                    ReceivedDocumentDomain(
                        isTrusted = true,
                        docType = AttestationType.Pid.docType,
                        claims = mapOf(ClaimItem("given_name") to "John"),
                        validity = DocumentValidityDomain(
                            isDeviceSignatureValid = true,
                            isIssuerSignatureValid = true,
                            isDataIntegrityIntact = true,
                            signed = Instant.parse("2026-01-01T00:00:00Z"),
                            validFrom = Instant.parse("2026-01-02T00:00:00Z"),
                            validUntil = Instant.parse("2027-01-01T00:00:00Z"),
                        )
                    )
                ),
                result.documents
            )
        }

    @Test
    fun `Given a response with a claim altered after signing When it is mapped Then only the data integrity check has failed`() =
        runTest {
            // Given
            val response = deviceResponse(pid.copy(alteredClaim = "given_name"))

            // When
            val result = response.toReceivedDocumentsDomain(resourceProvider) { true }

            // Then
            val validity = result.documents.single().validity
            assertEquals(false, validity.isDataIntegrityIntact)
            assertEquals(true, validity.isDeviceSignatureValid)
            assertEquals(true, validity.isIssuerSignatureValid)
        }

    @Test
    fun `Given a document with a wrong issuer signature and one with a wrong device signature When they are mapped Then only that check of each has failed`() =
        runTest {
            // Given
            val response = deviceResponse(
                pid.copy(hasValidIssuerSignature = false),
                mdl.copy(hasValidDeviceSignature = false)
            )

            // When
            val result = response.toReceivedDocumentsDomain(resourceProvider) { true }.documents

            // Then
            assertEquals(
                listOf<Boolean?>(false, true),
                result.map { it.validity.isIssuerSignatureValid }
            )
            assertEquals(
                listOf<Boolean?>(true, false),
                result.map { it.validity.isDeviceSignatureValid }
            )
            assertEquals(
                listOf<Boolean?>(true, true),
                result.map { it.validity.isDataIntegrityIntact }
            )
        }

    @Test
    fun `Given two documents of the same type and only the second one altered When they are mapped Then each has its own claims and the result of its own checks`() =
        runTest {
            // Given
            val response = deviceResponse(pid, pid.copy(alteredClaim = "given_name"))

            // When
            val result = response.toReceivedDocumentsDomain(resourceProvider) { true }

            // Then
            assertEquals(
                listOf<Boolean?>(true, false),
                result.documents.map { it.validity.isDataIntegrityIntact }
            )
            assertEquals(
                listOf("John", "altered"),
                result.documents.map { it.claims.getValue(ClaimItem("given_name")) }
            )
        }

    @Test
    fun `Given a response with a trusted and an untrusted document When it is mapped Then each document has its own answer in the order of the response`() =
        runTest {
            // Given
            val response = deviceResponse(pid, mdl)

            // When
            val result = response.toReceivedDocumentsDomain(resourceProvider) { document ->
                document.docType == AttestationType.Mdl.docType
            }

            // Then
            assertEquals(
                listOf(
                    AttestationType.Pid.docType to false,
                    AttestationType.Mdl.docType to true,
                ),
                result.documents.map { it.docType to it.isTrusted }
            )
        }

    @Test
    fun `Given a response without documents When it is mapped Then no document is returned`() =
        runTest {
            // Given
            val response = deviceResponse()

            // When
            val result = response.toReceivedDocumentsDomain(resourceProvider) { true }

            // Then
            assertTrue(result.documents.isEmpty())
        }

    //endregion
}
