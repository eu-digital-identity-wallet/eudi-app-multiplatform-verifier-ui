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

import eu.europa.ec.eudi.statium.Status
import eu.europa.ec.euidi.verifier.testutil.TestDocument
import eu.europa.ec.euidi.verifier.testutil.TestStatusListServer
import eu.europa.ec.euidi.verifier.testutil.deviceResponse
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.coroutines.test.runTest
import org.multipaz.crypto.X509Cert
import org.multipaz.storage.ephemeral.EphemeralStorage
import org.multipaz.trustmanagement.TrustManagerLocal
import org.multipaz.trustmanagement.TrustMetadata
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class TrustManagerExtensionsTest {

    private val server = TestStatusListServer()

    @AfterTest
    fun closeServer() {
        server.close()
    }

    private suspend fun trustManager(vararg certificates: X509Cert): TrustManagerLocal =
        TrustManagerLocal(storage = EphemeralStorage(), identifier = "test").apply {
            certificates.forEach { addX509Cert(it, TrustMetadata()) }
        }

    //region createDocumentStatusResolver

    /**
     * The document whose list does not answer comes first, because the library checks one document
     * after the other. Its check has to end with the time limit set here, not with a limit of the
     * HTTP engine.
     */
    @Test
    fun `Given a document whose status list does not answer and a revoked one When their status is resolved Then the revoked one still has its status`() =
        runTest {
            // Given
            val response = deviceResponse(
                TestDocument(statusListUri = server.silentUri),
                TestDocument(statusListUri = server.revokedUri)
            )
            val resolver = trustManager(server.certificate)
                .createDocumentStatusResolver(revocationCheckTimeout = 3.seconds)

            // When
            val result = resolver.resolveStatus(response)

            // Then
            assertEquals(listOf(null, Status.Invalid), result.map { it.getOrNull() })
            assertTrue(
                generateSequence(result.first().exceptionOrNull()) { it.cause }
                    .any { it is HttpRequestTimeoutException }
            )
        }

    @Test
    fun `Given a status list whose signer is not trusted When the status is resolved Then there is no status`() =
        runTest {
            // Given
            val response = deviceResponse(TestDocument(statusListUri = server.revokedUri))
            val resolver = trustManager().createDocumentStatusResolver(revocationCheckTimeout = 3.seconds)

            // When
            val result = resolver.resolveStatus(response)

            // Then
            assertEquals(listOf(null), result.map { it.getOrNull() })
        }

    //endregion
}
