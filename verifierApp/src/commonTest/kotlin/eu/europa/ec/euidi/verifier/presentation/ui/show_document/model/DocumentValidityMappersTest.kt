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
import eu.europa.ec.euidi.verifier.domain.model.RevocationStatusDomain
import eu.europa.ec.euidi.verifier.presentation.component.ListItemDataUi
import eu.europa.ec.euidi.verifier.presentation.component.ListItemMainContentDataUi
import eu.europa.ec.euidi.verifier.testutil.TestData
import eu.europa.ec.euidi.verifier.testutil.sequentialUuidProvider
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

class DocumentValidityMappersTest {

    private companion object {
        const val YES = "show_documents_screen_item_boolean_true_readable_value"
        const val NO = "show_documents_screen_item_boolean_false_readable_value"
    }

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
        val domain = DocumentValidityDomain(
            isDeviceSignatureValid = true,
            isIssuerSignatureValid = false,
            isDataIntegrityIntact = true,
            isWithinValidityPeriod = true,
            revocationStatus = RevocationStatusDomain.VALID,
            signed = Instant.parse("2025-12-10T12:00:00Z"),
            validFrom = Instant.parse("2026-01-15T12:00:00Z"),
            validUntil = Instant.parse("2027-02-20T12:00:00Z"),
        )

        // When
        val ui = domain.toUi(isIssuerTrusted = true)

        // Then
        assertEquals(true, ui.isIssuerTrusted)
        assertEquals(true, ui.isDeviceSignatureValid)
        assertEquals(false, ui.isIssuerSignatureValid)
        assertEquals(true, ui.isDataIntegrityIntact)
        assertEquals(true, ui.isWithinValidityPeriod)
        assertEquals(RevocationStatusDomain.VALID, ui.revocationStatus)
        val dateRegex = Regex("""\d{2} \w{3} \d{4}""")
        assertTrue(ui.signed?.matches(dateRegex) == true, "Unexpected date format: ${ui.signed}")
        assertEquals(
            listOf<String?>("Dec 2025", "Jan 2026", "Feb 2027"),
            listOf(ui.signed, ui.validFrom, ui.validUntil).map { it?.substringAfter(' ') }
        )
    }

    @Test
    fun `Given a validity domain with nulls When it is mapped to UI Then booleans default to false and instants stay null`() {
        // Given
        val domain = DocumentValidityDomain(
            isDeviceSignatureValid = null,
            isIssuerSignatureValid = null,
            isDataIntegrityIntact = null,
            isWithinValidityPeriod = false,
            revocationStatus = RevocationStatusDomain.REVOKED,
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
        assertEquals(false, ui.isWithinValidityPeriod)
        assertEquals(RevocationStatusDomain.REVOKED, ui.revocationStatus)
        assertNull(ui.signed)
        assertNull(ui.validFrom)
        assertNull(ui.validUntil)
    }

    @Test
    fun `Given a document that fails a single check When its validity is mapped to UI Then only that check fails`() {
        // Given
        val valid = TestData.pidReceivedDocumentDomain.validity
        val domains = listOf(
            valid.copy(isDeviceSignatureValid = false),
            valid.copy(isIssuerSignatureValid = false),
            valid.copy(isDataIntegrityIntact = false),
            valid.copy(isWithinValidityPeriod = false),
        )

        // When
        val result = domains.map { it.toUi(isIssuerTrusted = true) }

        // Then
        val validUi = valid.toUi(isIssuerTrusted = true)
        assertEquals(
            listOf(
                validUi.copy(isDeviceSignatureValid = false),
                validUi.copy(isIssuerSignatureValid = false),
                validUi.copy(isDataIntegrityIntact = false),
                validUi.copy(isWithinValidityPeriod = false),
            ),
            result
        )
    }

    //endregion

    //region toListItems

    /**
     * validFrom is null and dropped, so the result holds the five boolean items and the revocation
     * status plus signed and validUntil, eight in all.
     */
    @Test
    fun `Given a validity UI with one null date When it is mapped to list items Then five boolean items and the revocation status and the non-null dates are returned`() {
        // Given
        val ui = DocumentValidityUi(
            isIssuerTrusted = false,
            isDeviceSignatureValid = true,
            isIssuerSignatureValid = false,
            isDataIntegrityIntact = true,
            isWithinValidityPeriod = true,
            revocationStatus = RevocationStatusDomain.VALID,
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
                "show_documents_screen_item_is_issuer_trusted" to NO,
                "show_documents_screen_item_is_data_integrity_intact" to YES,
                "show_documents_screen_item_is_device_signature_valid" to YES,
                "show_documents_screen_item_is_issuer_signature_valid" to NO,
                "show_documents_screen_item_is_within_validity_period" to YES,
                "show_documents_screen_item_revocation_status" to "show_documents_screen_item_revocation_status_valid",
                "show_documents_screen_item_signed" to "10 Dec 2025",
                "show_documents_screen_item_valid_until" to "31 Dec 2025",
            ),
            items.toLabelsAndTexts()
        )
    }

    @Test
    fun `Given a validity UI with all dates null When it is mapped to list items Then only the five boolean items and the revocation status are returned`() {
        // Given
        val ui = DocumentValidityUi(
            isIssuerTrusted = true,
            isDeviceSignatureValid = false,
            isIssuerSignatureValid = false,
            isDataIntegrityIntact = false,
            isWithinValidityPeriod = false,
            revocationStatus = RevocationStatusDomain.NOT_KNOWN,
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
                "show_documents_screen_item_is_issuer_trusted" to YES,
                "show_documents_screen_item_is_data_integrity_intact" to NO,
                "show_documents_screen_item_is_device_signature_valid" to NO,
                "show_documents_screen_item_is_issuer_signature_valid" to NO,
                "show_documents_screen_item_is_within_validity_period" to NO,
                "show_documents_screen_item_revocation_status" to "show_documents_screen_item_revocation_status_not_known",
            ),
            items.toLabelsAndTexts()
        )
    }

    @Test
    fun `Given a document that fails a single check When its validity is mapped to list items Then only the text of that check says so`() {
        // Given
        val valid = TestData.validDocumentValidityUi
        val failedChecks = listOf(
            valid.copy(isIssuerTrusted = false),
            valid.copy(isDataIntegrityIntact = false),
            valid.copy(isDeviceSignatureValid = false),
            valid.copy(isIssuerSignatureValid = false),
            valid.copy(isWithinValidityPeriod = false),
        )

        // When
        val failedTexts = failedChecks.map { ui ->
            ui.toListItems(
                resourceProvider = resourceProvider(),
                uuidProvider = sequentialUuidProvider(),
            )
                .toLabelsAndTexts()
                .filter { (_, text) -> text == NO }
                .map { (label, _) -> label }
        }

        // Then
        assertEquals(
            listOf<List<String?>>(
                listOf("show_documents_screen_item_is_issuer_trusted"),
                listOf("show_documents_screen_item_is_data_integrity_intact"),
                listOf("show_documents_screen_item_is_device_signature_valid"),
                listOf("show_documents_screen_item_is_issuer_signature_valid"),
                listOf("show_documents_screen_item_is_within_validity_period"),
            ),
            failedTexts
        )
    }

    @Test
    fun `Given each revocation status When the validity UI is mapped to list items Then the status has its own text`() {
        // Given
        val statuses = RevocationStatusDomain.entries

        // When
        val texts = statuses.map { status ->
            TestData.validDocumentValidityUi.copy(revocationStatus = status)
                .toListItems(
                    resourceProvider = resourceProvider(),
                    uuidProvider = sequentialUuidProvider(),
                )
                .toLabelsAndTexts()
                .toMap()["show_documents_screen_item_revocation_status"]
        }

        // Then
        assertEquals(
            listOf<String?>(
                "show_documents_screen_item_revocation_status_valid",
                "show_documents_screen_item_revocation_status_revoked",
                "show_documents_screen_item_revocation_status_suspended",
                "show_documents_screen_item_revocation_status_not_known",
            ),
            texts
        )
    }

    //endregion
}
