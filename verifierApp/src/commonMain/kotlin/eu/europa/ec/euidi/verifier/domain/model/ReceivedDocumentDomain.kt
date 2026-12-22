/*
 * Copyright (c) 2025 European Commission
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

package eu.europa.ec.euidi.verifier.domain.model

import eu.europa.ec.euidi.verifier.domain.config.model.ClaimItem
import eu.europa.ec.euidi.verifier.presentation.model.ClaimValue
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

internal data class ReceivedDocumentsDomain(
    val documents: List<ReceivedDocumentDomain>
)

internal data class ReceivedDocumentDomain(
    val isTrusted: Boolean,
    val docType: String,
    val claims: Map<ClaimItem, ClaimValue>,
    val validity: DocumentValidityDomain
)

@OptIn(ExperimentalTime::class)
internal data class DocumentValidityDomain(
    val isDeviceSignatureValid: Boolean?,
    val isIssuerSignatureValid: Boolean?,
    val isDataIntegrityIntact: Boolean?,
    val isWithinValidityPeriod: Boolean,
    val revocationStatus: RevocationStatusDomain,
    val signed: Instant?,
    val validFrom: Instant?,
    val validUntil: Instant?,
)

/**
 * What the status list of the issuer says about a document. [NOT_KNOWN] covers a document that
 * refers to no list, a list that cannot be read or verified and a status that the app does not know.
 */
internal enum class RevocationStatusDomain {
    VALID,
    REVOKED,
    SUSPENDED,
    NOT_KNOWN
}
