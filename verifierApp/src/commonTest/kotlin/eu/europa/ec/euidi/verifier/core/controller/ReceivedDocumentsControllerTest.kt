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

package eu.europa.ec.euidi.verifier.core.controller

import eu.europa.ec.euidi.verifier.testutil.TestData
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReceivedDocumentsControllerTest {

    @Test
    fun `Given received documents When they are taken twice Then they are returned once and forgotten`() {
        // Given
        val controller = ReceivedDocumentsControllerImpl()
        controller.setReceivedDocuments(listOf(TestData.pidReceivedDocument))

        // When
        val first = controller.takeReceivedDocuments()
        val second = controller.takeReceivedDocuments()

        // Then
        assertEquals(listOf(TestData.pidReceivedDocument), first)
        assertNull(second)
    }

    @Test
    fun `Given a response without documents When it is taken Then an empty list is returned`() {
        // Given
        val controller = ReceivedDocumentsControllerImpl()
        controller.setReceivedDocuments(emptyList())

        // When
        val result = controller.takeReceivedDocuments()

        // Then
        assertEquals(emptyList(), result)
    }
}
