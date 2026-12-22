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

@file:OptIn(ExperimentalTime::class)

package eu.europa.ec.euidi.verifier.presentation.ui.show_document.model

import dev.mokkery.answering.calls
import dev.mokkery.every
import dev.mokkery.matcher.any
import dev.mokkery.mock
import eu.europa.ec.euidi.verifier.core.provider.ResourceProvider
import eu.europa.ec.euidi.verifier.domain.model.DocumentValidityDomain
import eu.europa.ec.euidi.verifier.presentation.component.ListItemDataUi
import eu.europa.ec.euidi.verifier.presentation.component.ListItemMainContentDataUi
import eu.europa.ec.euidi.verifier.testutil.sequentialUuidProvider
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

class DocumentValidityMappersTest {

    private fun resourceProvider(): ResourceProvider = mock {
        every { getSharedString(any()) } calls { (resource: StringResource) -> resource.key }
    }

    private fun List<ListItemDataUi>.toLabelsAndTexts(): List<Pair<String?, String>> = map { item ->
        item.overlineText to (item.mainContentData as ListItemMainContentDataUi.Text).text
    }

    //region toUi

    /**
     * Formatted as "dd MMM yyyy" (in the system time zone).
     */
    @Test
    fun `Given a validity domain with values and instants When it is mapped to UI Then the booleans are kept and the instants are formatted`() {
        // Given
        val instant = Instant.parse("2025-12-10T12:00:00Z")
        val domain = DocumentValidityDomain(
            isDeviceSignatureValid = true,
            isIssuerSignatureValid = false,
            isDataIntegrityIntact = true,
            signed = instant,
            validFrom = instant,
            validUntil = instant,
        )

        // When
        val ui = domain.toUi(isIssuerTrusted = true)

        // Then
        assertEquals(true, ui.isIssuerTrusted)
        assertEquals(true, ui.isDeviceSignatureValid)
        assertEquals(false, ui.isIssuerSignatureValid)
        assertEquals(true, ui.isDataIntegrityIntact)
        val dateRegex = Regex("""\d{2} \w{3} \d{4}""")
        assertTrue(ui.signed?.matches(dateRegex) == true, "Unexpected date format: ${ui.signed}")
        assertEquals(ui.signed, ui.validFrom)
        assertEquals(ui.signed, ui.validUntil)
    }

    @Test
    fun `Given a validity domain with nulls When it is mapped to UI Then booleans default to false and instants stay null`() {
        // Given
        val domain = DocumentValidityDomain(
            isDeviceSignatureValid = null,
            isIssuerSignatureValid = null,
            isDataIntegrityIntact = null,
            signed = null,
            validFrom = null,
            validUntil = null,
        )

        // When
        val ui = domain.toUi(isIssuerTrusted = false)

        // Then
        assertEquals(false, ui.isIssuerTrusted)
        assertEquals(false, ui.isDeviceSignatureValid)
        assertEquals(false, ui.isIssuerSignatureValid)
        assertEquals(false, ui.isDataIntegrityIntact)
        assertNull(ui.signed)
        assertNull(ui.validFrom)
        assertNull(ui.validUntil)
    }

    //endregion

    //region toListItems

    /**
     * validFrom is null and dropped, so the result holds the four boolean items plus signed
     * and validUntil, six in all.
     */
    @Test
    fun `Given a validity UI with one null date When it is mapped to list items Then four boolean items and the non-null dates are returned`() {
        // Given
        val ui = DocumentValidityUi(
            isIssuerTrusted = false,
            isDeviceSignatureValid = true,
            isIssuerSignatureValid = false,
            isDataIntegrityIntact = true,
            signed = "10 Dec 2025",
            validFrom = null,
            validUntil = "31 Dec 2025",
        )

        // When
        val items = ui.toListItems(
            resourceProvider = resourceProvider(),
            uuidProvider = sequentialUuidProvider(),
        )

        // Then
        assertEquals(
            listOf(
                "show_documents_screen_item_is_issuer_trusted" to "false",
                "show_documents_screen_item_is_data_integrity_intact" to "true",
                "show_documents_screen_item_is_device_signature_valid" to "true",
                "show_documents_screen_item_is_issuer_signature_valid" to "false",
                "show_documents_screen_item_signed" to "10 Dec 2025",
                "show_documents_screen_item_valid_until" to "31 Dec 2025",
            ),
            items.toLabelsAndTexts()
        )
    }

    @Test
    fun `Given a validity UI with all dates null When it is mapped to list items Then only the four boolean items are returned`() {
        // Given
        val ui = DocumentValidityUi(
            isIssuerTrusted = true,
            isDeviceSignatureValid = false,
            isIssuerSignatureValid = false,
            isDataIntegrityIntact = false,
            signed = null,
            validFrom = null,
            validUntil = null,
        )

        // When
        val items = ui.toListItems(
            resourceProvider = resourceProvider(),
            uuidProvider = sequentialUuidProvider(),
        )

        // Then
        assertEquals(
            listOf(
                "show_documents_screen_item_is_issuer_trusted" to "true",
                "show_documents_screen_item_is_data_integrity_intact" to "false",
                "show_documents_screen_item_is_device_signature_valid" to "false",
                "show_documents_screen_item_is_issuer_signature_valid" to "false",
            ),
            items.toLabelsAndTexts()
        )
    }

    //endregion
}
