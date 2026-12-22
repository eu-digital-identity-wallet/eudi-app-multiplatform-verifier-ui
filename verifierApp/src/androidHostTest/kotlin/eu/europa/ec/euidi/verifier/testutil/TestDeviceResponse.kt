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

package eu.europa.ec.euidi.verifier.testutil

import eu.europa.ec.eudi.verifier.core.response.DeviceResponse
import eu.europa.ec.euidi.verifier.domain.config.model.AttestationType
import org.multipaz.asn1.ASN1Integer
import org.multipaz.cbor.Bstr
import org.multipaz.cbor.Cbor
import org.multipaz.cbor.CborMap
import org.multipaz.cbor.DataItem
import org.multipaz.cbor.Tagged
import org.multipaz.cbor.Tstr
import org.multipaz.cbor.buildCborMap
import org.multipaz.cbor.putCborMap
import org.multipaz.cbor.toDataItem
import org.multipaz.cose.Cose
import org.multipaz.cose.CoseNumberLabel
import org.multipaz.crypto.Algorithm
import org.multipaz.crypto.Crypto
import org.multipaz.crypto.EcCurve
import org.multipaz.crypto.X500Name
import org.multipaz.crypto.X509Cert
import org.multipaz.crypto.X509CertChain
import org.multipaz.document.NameSpacedData
import org.multipaz.mdoc.issuersigned.IssuerNamespaces
import org.multipaz.mdoc.issuersigned.buildIssuerNamespaces
import org.multipaz.mdoc.mso.MobileSecurityObjectGenerator
import org.multipaz.mdoc.response.DeviceResponseGenerator
import org.multipaz.mdoc.response.DeviceResponseParser
import org.multipaz.mdoc.response.DocumentGenerator
import org.multipaz.securearea.software.SoftwareCreateKeySettings
import org.multipaz.securearea.software.SoftwareSecureArea
import org.multipaz.storage.ephemeral.EphemeralStorage
import kotlin.time.Instant

private const val STATUS_OK = 0L
private const val ISSUER_NAME = "CN=Test Issuer"
private const val ALTERED_VALUE = "altered"

/**
 * A document of the wallet's response that [deviceResponse] builds.
 *
 * @property claims The claims that the issuer signs, by namespace.
 * @property alteredClaim The claim whose value is changed after the issuer signed it, so that the
 * data integrity check fails.
 * @property hasValidIssuerSignature Whether the certificate in the document belongs to the key that
 * signed it.
 * @property hasValidDeviceSignature Whether the device signed the session of the response, and not
 * another one.
 * @property statusListUri The status list with the revocation status of the document, which is the
 * first one in it.
 */
internal data class TestDocument(
    val docType: String = AttestationType.Pid.docType,
    val claims: Map<String, Map<String, DataItem>> = mapOf(
        AttestationType.Pid.namespace to mapOf("given_name" to Tstr("John"))
    ),
    val alteredClaim: String? = null,
    val hasValidIssuerSignature: Boolean = true,
    val hasValidDeviceSignature: Boolean = true,
    val statusListUri: String? = null,
    val signed: Instant = Instant.parse("2026-01-01T00:00:00Z"),
    val validFrom: Instant = Instant.parse("2026-01-02T00:00:00Z"),
    val validUntil: Instant = Instant.parse("2027-01-01T00:00:00Z"),
)

/**
 * Builds the response of a wallet that presents [documents], encoded and signed as ISO/IEC 18013-5
 * describes, and parses it with the library that the app uses.
 */
internal suspend fun deviceResponse(vararg documents: TestDocument): DeviceResponse {
    val sessionTranscript = Cbor.encode(Tstr("session transcript"))
    val responseGenerator = DeviceResponseGenerator(STATUS_OK)
    documents.forEach { document ->
        responseGenerator.addDocument(document.encode(sessionTranscript))
    }
    val encodedResponse = responseGenerator.generate()

    return DeviceResponse(
        deviceResponse = DeviceResponseParser(encodedResponse, sessionTranscript).parse(),
        deviceResponseBytes = encodedResponse
    )
}

private suspend fun TestDocument.encode(sessionTranscript: ByteArray): ByteArray {
    val secureArea = SoftwareSecureArea.create(EphemeralStorage())
    val deviceKey = secureArea.createKey(
        alias = null,
        createKeySettings = SoftwareCreateKeySettings.Builder().build()
    )
    val issuerNamespaces = buildIssuerNamespaces {
        claims.forEach { (namespace, namespaceClaims) ->
            addNamespace(namespace) {
                namespaceClaims.forEach { (identifier, value) ->
                    addDataElement(identifier, value)
                }
            }
        }
    }
    val mobileSecurityObject = MobileSecurityObjectGenerator(
        digestAlgorithm = Algorithm.SHA256,
        docType = docType,
        deviceKey = deviceKey.publicKey
    ).apply {
        setValidityInfo(signed, validFrom, validUntil, null)
        addValueDigests(issuerNamespaces)
    }.generate()

    return DocumentGenerator(
        docType = docType,
        encodedIssuerAuth = signAsIssuer(mobileSecurityObject.withStatusList(statusListUri)),
        encodedSessionTranscript = if (hasValidDeviceSignature) {
            sessionTranscript
        } else {
            Cbor.encode(Tstr(ALTERED_VALUE))
        }
    ).apply {
        setIssuerNamespaces(issuerNamespaces.withAlteredClaim(alteredClaim))
        setDeviceNamespacesSignature(
            dataElements = NameSpacedData.Builder().build(),
            secureArea = secureArea,
            keyAlias = deviceKey.alias,
            keyUnlockData = null
        )
    }.generate()
}

private fun ByteArray.withStatusList(uri: String?): ByteArray {
    if (uri == null) return this

    val statusList = buildCborMap {
        putCborMap("status_list") {
            put("idx", 0)
            put("uri", uri)
        }
    }
    return Cbor.encode(
        CborMap(
            items = (Cbor.decode(this).asMap + (Tstr("status") to statusList)).toMutableMap()
        )
    )
}

private fun TestDocument.signAsIssuer(mobileSecurityObject: ByteArray): ByteArray {
    val issuerKey = Crypto.createEcPrivateKey(EcCurve.P256)
    val certifiedKey = if (hasValidIssuerSignature) {
        issuerKey
    } else {
        Crypto.createEcPrivateKey(EcCurve.P256)
    }
    val issuerCertificate = X509Cert.Builder(
        publicKey = certifiedKey.publicKey,
        signingKey = issuerKey,
        signatureAlgorithm = Algorithm.ES256,
        serialNumber = ASN1Integer(1),
        subject = X500Name.fromName(ISSUER_NAME),
        issuer = X500Name.fromName(ISSUER_NAME),
        validFrom = signed,
        validUntil = validUntil
    ).build()

    return Cbor.encode(
        Cose.coseSign1Sign(
            key = issuerKey,
            dataToSign = Cbor.encode(Tagged(Tagged.ENCODED_CBOR, Bstr(mobileSecurityObject))),
            includeDataInPayload = true,
            signatureAlgorithm = Algorithm.ES256,
            protectedHeaders = mapOf(
                CoseNumberLabel(Cose.COSE_LABEL_ALG) to
                        checkNotNull(Algorithm.ES256.coseAlgorithmIdentifier).toDataItem()
            ),
            unprotectedHeaders = mapOf(
                CoseNumberLabel(Cose.COSE_LABEL_X5CHAIN) to
                        X509CertChain(listOf(issuerCertificate)).toDataItem()
            )
        ).toDataItem()
    )
}

private fun IssuerNamespaces.withAlteredClaim(alteredClaim: String?): IssuerNamespaces =
    IssuerNamespaces(
        data = data.mapValues { (_, namespaceClaims) ->
            namespaceClaims.mapValues { (identifier, item) ->
                if (identifier == alteredClaim) {
                    item.copy(dataElementValue = Tstr(ALTERED_VALUE))
                } else {
                    item
                }
            }
        }
    )
