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

import eu.europa.ec.eudi.verifier.core.statium.DocumentStatusResolver
import eu.europa.ec.eudi.verifier.core.statium.VerifyStatusListTokenSignatureX5c
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import org.multipaz.trustmanagement.TrustManager
import kotlin.time.Duration

/**
 * Creates the resolver that reads the status of the received documents from the status lists of
 * their issuers. It accepts only a list whose signature one of the trust anchors vouches for.
 *
 * @param revocationCheckTimeout How long to wait for one status list. The limit applies to each list on its
 * own, so that a list that does not answer leaves the other documents with their status.
 */
internal fun TrustManager.createDocumentStatusResolver(
    revocationCheckTimeout: Duration
): DocumentStatusResolver = DocumentStatusResolver(
    verifySignature = VerifyStatusListTokenSignatureX5c(this),
    ktorHttpClient = HttpClient {
        install(HttpTimeout) {
            requestTimeoutMillis = revocationCheckTimeout.inWholeMilliseconds
        }
    }
)
