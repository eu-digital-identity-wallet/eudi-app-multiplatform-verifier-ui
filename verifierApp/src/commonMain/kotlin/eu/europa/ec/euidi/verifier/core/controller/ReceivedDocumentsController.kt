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

import eu.europa.ec.euidi.verifier.presentation.model.ReceivedDocumentUi

/**
 * Passes the received documents from the transfer to the screen that shows them.
 *
 * They hold personal data, so they stay in memory. The saved state of a screen would copy them out
 * of the app.
 */
internal interface ReceivedDocumentsController {

    fun setReceivedDocuments(documents: List<ReceivedDocumentUi>)

    /**
     * Returns the received documents and forgets them, or null when there are none.
     */
    fun takeReceivedDocuments(): List<ReceivedDocumentUi>?
}

internal class ReceivedDocumentsControllerImpl : ReceivedDocumentsController {

    private var receivedDocuments: List<ReceivedDocumentUi>? = null

    override fun setReceivedDocuments(documents: List<ReceivedDocumentUi>) {
        receivedDocuments = documents
    }

    override fun takeReceivedDocuments(): List<ReceivedDocumentUi>? =
        receivedDocuments.also { receivedDocuments = null }
}
