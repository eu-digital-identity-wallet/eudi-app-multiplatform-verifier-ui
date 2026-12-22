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

package eu.europa.ec.euidi.verifier.presentation.utils

import dev.mokkery.answering.returns
import dev.mokkery.every
import dev.mokkery.mock
import eu.europa.ec.euidi.verifier.core.provider.ResourceProvider
import eudiverifier.verifierapp.generated.resources.Res
import eudiverifier.verifierapp.generated.resources.show_documents_screen_item_boolean_false_readable_value
import eudiverifier.verifierapp.generated.resources.show_documents_screen_item_boolean_true_readable_value
import eudiverifier.verifierapp.generated.resources.show_documents_screen_item_gender_female
import eudiverifier.verifierapp.generated.resources.show_documents_screen_item_gender_male
import eudiverifier.verifierapp.generated.resources.show_documents_screen_item_gender_not_applicable
import eudiverifier.verifierapp.generated.resources.show_documents_screen_item_gender_not_known
import kotlin.test.Test
import kotlin.test.assertEquals

class DocumentKeyValueUiParserTest {

    private fun parse(item: Any, groupIdentifier: String = "claim"): String = buildString {
        parseKeyValueUi(
            item = item,
            groupIdentifier = groupIdentifier,
            resourceProvider = resourceProvider(),
            allItems = this
        )
    }

    //region single values

    @Test
    fun `Given a text and a number When each is parsed Then the value itself is returned`() {
        // Given
        val text = "John"
        val number = 42

        // When
        val results = listOf(parse(text), parse(number))

        // Then
        assertEquals(listOf("John", "42"), results)
    }

    @Test
    fun `Given both boolean values When each is parsed Then its readable text is returned`() {
        // Given
        val values = listOf(true, false)

        // When
        val results = values.map { parse(it) }

        // Then
        assertEquals(listOf("yes", "no"), results)
    }

    @Test
    fun `Given bytes When they are parsed Then their URL-safe Base64 text is returned`() {
        // Given
        val bytes = byteArrayOf(-5, -1, -2)

        // When
        val result = parse(bytes)

        // Then
        assertEquals("-__-", result)
    }

    @Test
    fun `Given the bytes of a user pseudonym When they are parsed Then the text they hold is returned`() {
        // Given
        val bytes = "pseudonym-1".encodeToByteArray()

        // When
        val result = parse(bytes, groupIdentifier = "user_pseudonym")

        // Then
        assertEquals("pseudonym-1", result)
    }

    //endregion

    //region gender

    @Test
    fun `Given the known gender codes When each is parsed Then its name is returned`() {
        // Given
        val codes = listOf(0, 1, 2, 9)

        // When
        val results = codes.map { parse(it, groupIdentifier = "sex") }

        // Then
        assertEquals(listOf("Not known", "Male", "Female", "Not applicable"), results)
    }

    @Test
    fun `Given a gender code without a name When it is parsed Then the code itself is returned`() {
        // Given
        val code = 5

        // When
        val result = parse(code, groupIdentifier = "sex")

        // Then
        assertEquals("5", result)
    }

    //endregion

    //region nested values

    @Test
    fun `Given a map When it is parsed Then each entry is on its own line after its key`() {
        // Given
        val address = mapOf("street" to "Main Street", "number" to 7)

        // When
        val result = parse(address)

        // Then
        assertEquals("street: Main Street\nnumber: 7", result)
    }

    @Test
    fun `Given a map with an empty value and a key that is not a text When it is parsed Then both entries are left out`() {
        // Given
        val map = mapOf("street" to null, 1 to "ignored", "city" to "Athens")

        // When
        val result = parse(map)

        // Then
        assertEquals("city: Athens", result)
    }

    @Test
    fun `Given a list with several values When it is parsed Then each value is numbered`() {
        // Given
        val nationalities = listOf("GR", null, "BE")

        // When
        val result = parse(nationalities)

        // Then
        assertEquals("1: GR\n3: BE", result)
    }

    @Test
    fun `Given a list with one value When it is parsed Then the value is not numbered`() {
        // Given
        val nationalities = listOf("GR")

        // When
        val result = parse(nationalities)

        // Then
        assertEquals("GR", result)
    }

    @Test
    fun `Given a list of maps When it is parsed Then the entries of every map are returned`() {
        // Given
        val privileges = listOf(mapOf("code" to "A"), mapOf("code" to "B"))

        // When
        val result = parse(privileges)

        // Then
        assertEquals("code: A\ncode: B", result)
    }

    //endregion

    //region Mocks

    private fun resourceProvider(): ResourceProvider = mock {
        every {
            getSharedString(Res.string.show_documents_screen_item_boolean_true_readable_value)
        } returns "yes"
        every {
            getSharedString(Res.string.show_documents_screen_item_boolean_false_readable_value)
        } returns "no"
        every {
            getSharedString(Res.string.show_documents_screen_item_gender_not_known)
        } returns "Not known"
        every {
            getSharedString(Res.string.show_documents_screen_item_gender_male)
        } returns "Male"
        every {
            getSharedString(Res.string.show_documents_screen_item_gender_female)
        } returns "Female"
        every {
            getSharedString(Res.string.show_documents_screen_item_gender_not_applicable)
        } returns "Not applicable"
    }

    //endregion
}
