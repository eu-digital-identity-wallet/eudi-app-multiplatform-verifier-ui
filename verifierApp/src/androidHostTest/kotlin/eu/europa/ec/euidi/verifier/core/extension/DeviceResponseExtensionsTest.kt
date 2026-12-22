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
import eu.europa.ec.eudi.statium.Status
import eu.europa.ec.eudi.verifier.core.response.DeviceResponse
import eu.europa.ec.euidi.verifier.core.provider.ResourceProvider
import eu.europa.ec.euidi.verifier.domain.config.model.AttestationType
import eu.europa.ec.euidi.verifier.domain.config.model.ClaimItem
import eu.europa.ec.euidi.verifier.domain.model.DocumentValidityDomain
import eu.europa.ec.euidi.verifier.domain.model.ReceivedDocumentDomain
import eu.europa.ec.euidi.verifier.domain.model.RevocationStatusDomain
import eu.europa.ec.euidi.verifier.testutil.TestDocument
import eu.europa.ec.euidi.verifier.testutil.deviceResponse
import kotlinx.coroutines.test.runTest
import org.multipaz.cbor.Tstr
import org.multipaz.mdoc.response.DeviceResponseParser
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

    private suspend fun DeviceResponse.toReceivedDocuments(
        atTime: Instant = Instant.parse("2026-06-01T00:00:00Z"),
        isDocumentTrusted: suspend (DeviceResponseParser.Document) -> Boolean = { true },
        resolveStatus: suspend (DeviceResponse) -> List<Result<Status>> = { emptyList() }
    ): List<ReceivedDocumentDomain> = toReceivedDocumentsDomain(
        resourceProvider = resourceProvider,
        atTime = atTime,
        isDocumentTrusted = isDocumentTrusted,
        resolveStatus = resolveStatus
    ).documents

    //region toReceivedDocumentsDomain

    @Test
    fun `Given a response with a correctly signed document When it is mapped Then its claims and its passed checks and its dates are returned`() =
        runTest {
            // Given
            val response = deviceResponse(pid)

            // When
            val result = response.toReceivedDocuments(
                resolveStatus = { listOf(Result.success(Status.Valid)) }
            )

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
                            isWithinValidityPeriod = true,
                            revocationStatus = RevocationStatusDomain.VALID,
                            signed = Instant.parse("2026-01-01T00:00:00Z"),
                            validFrom = Instant.parse("2026-01-02T00:00:00Z"),
                            validUntil = Instant.parse("2027-01-01T00:00:00Z"),
                        )
                    )
                ),
                result
            )
        }

    @Test
    fun `Given a response with a claim altered after signing When it is mapped Then only the data integrity check has failed`() =
        runTest {
            // Given
            val response = deviceResponse(pid.copy(alteredClaim = "given_name"))

            // When
            val result = response.toReceivedDocuments()

            // Then
            val validity = result.single().validity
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
            val result = response.toReceivedDocuments()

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
            val result = response.toReceivedDocuments()

            // Then
            assertEquals(
                listOf<Boolean?>(true, false),
                result.map { it.validity.isDataIntegrityIntact }
            )
            assertEquals(
                listOf("John", "altered"),
                result.map { it.claims.getValue(ClaimItem("given_name")) }
            )
        }

    @Test
    fun `Given a response with a trusted and an untrusted document When it is mapped Then each document has its own answer in the order of the response`() =
        runTest {
            // Given
            val response = deviceResponse(pid, mdl)

            // When
            val result = response.toReceivedDocuments(
                isDocumentTrusted = { document ->
                    document.docType == AttestationType.Mdl.docType
                }
            )

            // Then
            assertEquals(
                listOf(
                    AttestationType.Pid.docType to false,
                    AttestationType.Mdl.docType to true,
                ),
                result.map { it.docType to it.isTrusted }
            )
        }

    @Test
    fun `Given a response without documents When it is mapped Then no document is returned`() =
        runTest {
            // Given
            val response = deviceResponse()

            // When
            val result = response.toReceivedDocuments()

            // Then
            assertTrue(result.isEmpty())
        }

    /**
     * The document of the test is valid from 2 January 2026 until 1 January 2027, both included.
     */
    @Test
    fun `Given times around the validity period of a document When its response is mapped Then only the times inside it and at its ends are within the period`() =
        runTest {
            // Given
            val response = deviceResponse(pid)
            val times = listOf(
                "2026-01-01T23:59:59Z",
                "2026-01-02T00:00:00Z",
                "2027-01-01T00:00:00Z",
                "2027-01-01T00:00:01Z",
            )

            // When
            val results = times.map { time ->
                response.toReceivedDocuments(atTime = Instant.parse(time))
                    .single().validity.isWithinValidityPeriod
            }

            // Then
            assertEquals(listOf(false, true, true, false), results)
        }

    @Test
    fun `Given documents with different statuses When their response is mapped Then each document has its own revocation status`() =
        runTest {
            // Given
            val statuses = listOf(
                Result.success(Status.Valid),
                Result.success(Status.Invalid),
                Result.success(Status.Suspended),
                Result.success(Status(value = 0x03u)),
                Result.failure(IllegalArgumentException("no status list")),
            )
            val response = deviceResponse(*Array(statuses.size) { pid })

            // When
            val result = response.toReceivedDocuments(resolveStatus = { statuses })

            // Then
            assertEquals(
                listOf(
                    RevocationStatusDomain.VALID,
                    RevocationStatusDomain.REVOKED,
                    RevocationStatusDomain.SUSPENDED,
                    RevocationStatusDomain.NOT_KNOWN,
                    RevocationStatusDomain.NOT_KNOWN,
                ),
                result.map { it.validity.revocationStatus }
            )
        }

    @Test
    fun `Given a status check that throws When the response is mapped Then the document is returned and its revocation status is not known`() =
        runTest {
            // Given
            val response = deviceResponse(pid)

            // When
            val result = response.toReceivedDocuments(
                resolveStatus = { throw IllegalStateException("no network") }
            )

            // Then
            assertEquals(
                RevocationStatusDomain.NOT_KNOWN,
                result.single().validity.revocationStatus
            )
        }

    //endregion
}
