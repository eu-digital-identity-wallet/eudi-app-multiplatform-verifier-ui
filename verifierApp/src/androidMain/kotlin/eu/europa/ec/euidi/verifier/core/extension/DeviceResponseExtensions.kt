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

import eu.europa.ec.eudi.verifier.core.response.DeviceResponse
import eu.europa.ec.euidi.verifier.core.provider.ResourceProvider
import eu.europa.ec.euidi.verifier.domain.model.DocumentValidityDomain
import eu.europa.ec.euidi.verifier.domain.model.ReceivedDocumentDomain
import eu.europa.ec.euidi.verifier.domain.model.ReceivedDocumentsDomain
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.multipaz.mdoc.response.DeviceResponseParser

/**
 * Maps the wallet's response to the documents that the app shows.
 *
 * A response can hold several documents of the same type, so each document is matched with its
 * claims and its checks by position. The library lists all three in the same order.
 *
 * @param resourceProvider Provides the texts for the values of the claims.
 * @param isDocumentTrusted Tells whether the issuer of the given document is trusted.
 */
internal suspend fun DeviceResponse.toReceivedDocumentsDomain(
    resourceProvider: ResourceProvider,
    isDocumentTrusted: suspend (document: DeviceResponseParser.Document) -> Boolean
): ReceivedDocumentsDomain = coroutineScope {
    val receivedDocuments = deviceResponse.documents
        .mapIndexed { index, document ->
            async {
                val validity = documentsValidity[index]

                ReceivedDocumentDomain(
                    isTrusted = isDocumentTrusted(document),
                    docType = document.docType,
                    claims = documentsClaims[index].flattenedClaims(resourceProvider),
                    validity = DocumentValidityDomain(
                        isDeviceSignatureValid = validity.isDeviceSignatureValid,
                        isIssuerSignatureValid = validity.isIssuerSignatureValid,
                        isDataIntegrityIntact = validity.isDataIntegrityIntact,
                        signed = validity.msoValidity.signed,
                        validFrom = validity.msoValidity.validFrom,
                        validUntil = validity.msoValidity.validUntil,
                    )
                )
            }
        }
        .awaitAll()

    ReceivedDocumentsDomain(documents = receivedDocuments)
}
