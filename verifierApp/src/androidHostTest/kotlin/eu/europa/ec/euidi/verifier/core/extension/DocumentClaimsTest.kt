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
import eu.europa.ec.eudi.verifier.core.response.DocumentClaims
import eu.europa.ec.euidi.verifier.core.provider.ResourceProvider
import eu.europa.ec.euidi.verifier.domain.config.model.AttestationType
import eu.europa.ec.euidi.verifier.domain.config.model.ClaimItem
import kotlin.test.Test
import kotlin.test.assertEquals

class DocumentClaimsTest {

    private val resourceProvider = mock<ResourceProvider>()

    //region flattenedClaims

    @Test
    fun `Given claims in two namespaces When they are flattened Then the claims of both are returned`() {
        // Given
        val documentClaims = DocumentClaims(
            docType = AttestationType.Mdl.docType,
            claims = mapOf(
                "org.iso.18013.5.1" to mapOf("family_name" to "Doe"),
                "org.iso.18013.5.1.aamva" to mapOf("aka_family_name" to "Roe"),
            )
        )

        // When
        val result = documentClaims.flattenedClaims(resourceProvider)

        // Then
        assertEquals(
            mapOf(
                ClaimItem("family_name") to "Doe",
                ClaimItem("aka_family_name") to "Roe",
            ),
            result
        )
    }

    @Test
    fun `Given a claim without a value When the claims are flattened Then it is returned as an empty text`() {
        // Given
        val documentClaims = DocumentClaims(
            docType = AttestationType.Pid.docType,
            claims = mapOf(AttestationType.Pid.namespace to mapOf("given_name" to null))
        )

        // When
        val result = documentClaims.flattenedClaims(resourceProvider)

        // Then
        assertEquals(mapOf(ClaimItem("given_name") to ""), result)
    }

    //endregion
}
