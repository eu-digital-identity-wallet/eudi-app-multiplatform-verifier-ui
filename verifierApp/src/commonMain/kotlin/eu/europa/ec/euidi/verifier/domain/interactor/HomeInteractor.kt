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

package eu.europa.ec.euidi.verifier.domain.interactor

import eu.europa.ec.euidi.verifier.core.controller.PlatformController
import eu.europa.ec.euidi.verifier.core.provider.ResourceProvider
import eu.europa.ec.euidi.verifier.core.provider.UuidProvider
import eu.europa.ec.euidi.verifier.domain.config.model.AttestationType.Companion.getDisplayName
import eu.europa.ec.euidi.verifier.presentation.component.AppIcons
import eu.europa.ec.euidi.verifier.presentation.component.ListItemDataUi
import eu.europa.ec.euidi.verifier.presentation.component.ListItemLeadingContentDataUi
import eu.europa.ec.euidi.verifier.presentation.component.ListItemMainContentDataUi
import eu.europa.ec.euidi.verifier.presentation.component.ListItemTrailingContentDataUi
import eu.europa.ec.euidi.verifier.presentation.component.StepBadgeDataUi
import eu.europa.ec.euidi.verifier.presentation.component.StepStatusUi
import eu.europa.ec.euidi.verifier.presentation.model.RequestedDocumentUi
import eudiverifier.verifierapp.generated.resources.Res
import eudiverifier.verifierapp.generated.resources.home_screen_main_button_description_default
import eudiverifier.verifierapp.generated.resources.home_screen_main_button_description_selected
import eudiverifier.verifierapp.generated.resources.home_screen_main_button_text_default
import eudiverifier.verifierapp.generated.resources.home_screen_main_button_text_separator
import eudiverifier.verifierapp.generated.resources.home_screen_scan_step_description
import eudiverifier.verifierapp.generated.resources.home_screen_scan_step_text
import eudiverifier.verifierapp.generated.resources.home_screen_title
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal interface HomeInteractor {
    fun getScreenTitle(): String
    fun getDefaultMainButtonData(): ListItemDataUi
    suspend fun formatMainButtonData(
        requestedDocs: List<RequestedDocumentUi>,
        existingMainButtonData: ListItemDataUi
    ): ListItemDataUi

    /**
     * The second step of the screen. It opens the scanner once the documents are chosen, and only then
     * has an icon.
     *
     * @param hasRequestedDocs Whether the documents are chosen, so that scanning is the step to do now.
     */
    fun getScanStepData(hasRequestedDocs: Boolean): ListItemDataUi

    fun closeApp()
}

internal class HomeInteractorImpl(
    private val platformController: PlatformController,
    private val uuidProvider: UuidProvider,
    private val resourceProvider: ResourceProvider,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : HomeInteractor {

    override fun getScreenTitle(): String {
        return resourceProvider.getSharedString(Res.string.home_screen_title)
    }

    override fun getDefaultMainButtonData(): ListItemDataUi {
        return ListItemDataUi(
            itemId = uuidProvider.provideUuid(),
            mainContentData = ListItemMainContentDataUi.Text(
                text = resourceProvider.getSharedString(Res.string.home_screen_main_button_text_default)
            ),
            supportingText = resourceProvider.getSharedString(
                Res.string.home_screen_main_button_description_default
            ),
            leadingContentData = ListItemLeadingContentDataUi.Step(
                stepBadgeData = StepBadgeDataUi(number = 1, status = StepStatusUi.CURRENT)
            ),
            trailingContentData = ListItemTrailingContentDataUi.Icon(
                iconData = AppIcons.ChevronRight
            )
        )
    }

    override suspend fun formatMainButtonData(
        requestedDocs: List<RequestedDocumentUi>,
        existingMainButtonData: ListItemDataUi
    ): ListItemDataUi {
        return withContext(dispatcher) {
            val separator =
                resourceProvider.getSharedString(Res.string.home_screen_main_button_text_separator)

            val displayText = requestedDocs.joinToString(separator = separator) { doc ->
                val displayName = doc.documentType.getDisplayName(resourceProvider)
                "${resourceProvider.getSharedString(doc.mode.displayNameRes)} $displayName"
            }

            return@withContext existingMainButtonData.copy(
                mainContentData = ListItemMainContentDataUi.Text(text = displayText),
                supportingText = resourceProvider.getSharedString(
                    Res.string.home_screen_main_button_description_selected
                ),
                leadingContentData = ListItemLeadingContentDataUi.Step(
                    stepBadgeData = StepBadgeDataUi(number = 1, status = StepStatusUi.DONE)
                )
            )
        }
    }

    override fun getScanStepData(hasRequestedDocs: Boolean): ListItemDataUi {
        return ListItemDataUi(
            itemId = uuidProvider.provideUuid(),
            mainContentData = ListItemMainContentDataUi.Text(
                text = resourceProvider.getSharedString(Res.string.home_screen_scan_step_text)
            ),
            supportingText = resourceProvider.getSharedString(
                Res.string.home_screen_scan_step_description
            ),
            leadingContentData = ListItemLeadingContentDataUi.Step(
                stepBadgeData = StepBadgeDataUi(
                    number = 2,
                    status = if (hasRequestedDocs) StepStatusUi.CURRENT else StepStatusUi.UPCOMING
                )
            ),
            trailingContentData = if (hasRequestedDocs) {
                ListItemTrailingContentDataUi.Icon(iconData = AppIcons.QrScanner)
            } else {
                null
            }
        )
    }

    override fun closeApp() {
        platformController.closeApp()
    }
}