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
import eu.europa.ec.eudi.verifier.core.response.DeviceResponse
import eu.europa.ec.euidi.verifier.core.provider.ResourceProvider
import eu.europa.ec.euidi.verifier.domain.model.DocumentValidityDomain
import eu.europa.ec.euidi.verifier.domain.model.ReceivedDocumentDomain
import eu.europa.ec.euidi.verifier.domain.model.ReceivedDocumentsDomain
import eu.europa.ec.euidi.verifier.domain.model.RevocationStatusDomain
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.multipaz.mdoc.response.DeviceResponseParser
import kotlin.time.Instant

/**
 * Maps the wallet's response to the documents that the app shows.
 *
 * A response can hold several documents of the same type, so each document is matched with its
 * claims and its checks by position. The library lists all three in the same order.
 *
 * @param resourceProvider Provides the texts for the values of the claims.
 * @param atTime The time at which the validity period of the documents is checked.
 * @param isDocumentTrusted Tells whether the issuer of the given document is trusted.
 * @param resolveStatus Reads the status of every document from the status list of its issuer.
 */
internal suspend fun DeviceResponse.toReceivedDocumentsDomain(
    resourceProvider: ResourceProvider,
    atTime: Instant,
    isDocumentTrusted: suspend (document: DeviceResponseParser.Document) -> Boolean,
    resolveStatus: suspend (response: DeviceResponse) -> List<Result<Status>>
): ReceivedDocumentsDomain = coroutineScope {
    val revocationStatuses = async { getRevocationStatuses(resolveStatus) }

    val receivedDocuments = deviceResponse.documents
        .mapIndexed { index, document ->
            async {
                val validity = documentsValidity[index]
                val msoValidity = validity.msoValidity

                ReceivedDocumentDomain(
                    isTrusted = isDocumentTrusted(document),
                    docType = document.docType,
                    claims = documentsClaims[index].flattenedClaims(resourceProvider),
                    validity = DocumentValidityDomain(
                        isDeviceSignatureValid = validity.isDeviceSignatureValid,
                        isIssuerSignatureValid = validity.isIssuerSignatureValid,
                        isDataIntegrityIntact = validity.isDataIntegrityIntact,
                        isWithinValidityPeriod =
                            atTime in msoValidity.validFrom..msoValidity.validUntil,
                        revocationStatus = revocationStatuses.await()[index],
                        signed = msoValidity.signed,
                        validFrom = msoValidity.validFrom,
                        validUntil = msoValidity.validUntil,
                    )
                )
            }
        }
        .awaitAll()

    ReceivedDocumentsDomain(documents = receivedDocuments)
}

/**
 * Returns the revocation status of every document, in the order of the documents.
 *
 * The check needs the network. A document whose check fails is still shown, with the status
 * [RevocationStatusDomain.NOT_KNOWN].
 */
private suspend fun DeviceResponse.getRevocationStatuses(
    resolveStatus: suspend (response: DeviceResponse) -> List<Result<Status>>
): List<RevocationStatusDomain> {
    val statuses = runCatching { resolveStatus(this) }.getOrDefault(emptyList())

    return deviceResponse.documents.indices.map { index ->
        when (statuses.getOrNull(index)?.getOrNull()) {
            Status.Valid -> RevocationStatusDomain.VALID
            Status.Invalid -> RevocationStatusDomain.REVOKED
            Status.Suspended -> RevocationStatusDomain.SUSPENDED
            else -> RevocationStatusDomain.NOT_KNOWN
        }
    }
}
