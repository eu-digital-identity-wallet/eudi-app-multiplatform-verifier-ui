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

package eu.europa.ec.euidi.verifier.domain.interactor

import dev.mokkery.MockMode
import dev.mokkery.answering.returns
import dev.mokkery.every
import dev.mokkery.mock
import dev.mokkery.verify
import dev.mokkery.verify.VerifyMode.Companion.exactly
import eu.europa.ec.euidi.verifier.core.controller.PlatformController
import eu.europa.ec.euidi.verifier.core.provider.ResourceProvider
import eu.europa.ec.euidi.verifier.core.provider.UuidProvider
import eu.europa.ec.euidi.verifier.presentation.component.AppIcons
import eu.europa.ec.euidi.verifier.presentation.component.ListItemDataUi
import eu.europa.ec.euidi.verifier.presentation.component.ListItemLeadingContentDataUi
import eu.europa.ec.euidi.verifier.presentation.component.ListItemMainContentDataUi
import eu.europa.ec.euidi.verifier.presentation.component.ListItemTrailingContentDataUi
import eu.europa.ec.euidi.verifier.presentation.component.StepBadgeDataUi
import eu.europa.ec.euidi.verifier.presentation.component.StepStatusUi
import eu.europa.ec.euidi.verifier.testutil.TestData
import eu.europa.ec.euidi.verifier.testutil.documentTypeResourceProvider
import eu.europa.ec.euidi.verifier.testutil.sequentialUuidProvider
import eudiverifier.verifierapp.generated.resources.Res
import eudiverifier.verifierapp.generated.resources.home_screen_main_button_description_default
import eudiverifier.verifierapp.generated.resources.home_screen_main_button_description_selected
import eudiverifier.verifierapp.generated.resources.home_screen_main_button_text_default
import eudiverifier.verifierapp.generated.resources.home_screen_main_button_text_separator
import eudiverifier.verifierapp.generated.resources.home_screen_scan_step_description
import eudiverifier.verifierapp.generated.resources.home_screen_scan_step_text
import eudiverifier.verifierapp.generated.resources.home_screen_title
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class HomeInteractorTest {

    /**
     * Builds the SUT, [HomeInteractorImpl], with a dispatcher that shares the `runTest` scheduler
     * and Mokkery mocks for its collaborators. Pass overrides to customise behaviour or to verify
     * interactions (e.g. the [PlatformController]).
     */
    private fun TestScope.createInteractor(
        platformController: PlatformController = mock<PlatformController>(MockMode.autoUnit),
        uuidProvider: UuidProvider = sequentialUuidProvider(),
        resourceProvider: ResourceProvider = stringResourceProvider(),
    ): HomeInteractor {
        val dispatcher = coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
        return HomeInteractorImpl(
            platformController = platformController,
            uuidProvider = uuidProvider,
            resourceProvider = resourceProvider,
            dispatcher = dispatcher
        )
    }

    //region getScreenTitle

    @Test
    fun `Given an interactor When the screen title is requested Then the localized title is returned`() = runTest(StandardTestDispatcher()) {
        // Given
        val interactor = createInteractor()

        // When
        val result = interactor.getScreenTitle()

        // Then
        assertEquals("Home Screen title", result)
    }

    //endregion

    //region getDefaultMainButtonData

    @Test
    fun `Given an interactor When the default main button data is requested twice Then it is the current step with the default texts and the chevron icon and sequential ids`() =
        runTest(StandardTestDispatcher()) {
            // Given
            val interactor = createInteractor()

            // When
            val item = interactor.getDefaultMainButtonData()

            // Then
            assertEquals("uuid-0", item.itemId)

            val main = item.mainContentData
            assertIs<ListItemMainContentDataUi.Text>(main)
            assertEquals("Home Screen main button text default", main.text)
            assertEquals("Home Screen main button description default", item.supportingText)
            assertEquals(
                StepBadgeDataUi(number = 1, status = StepStatusUi.CURRENT),
                item.stepBadgeData()
            )

            val trailing = item.trailingContentData
            assertIs<ListItemTrailingContentDataUi.Icon>(trailing)
            assertEquals(AppIcons.ChevronRight, trailing.iconData)

            // When
            val secondItem = interactor.getDefaultMainButtonData()

            // Then
            assertEquals("uuid-1", secondItem.itemId)
        }

    //endregion

    //region formatMainButtonData

    @Test
    fun `Given a base item and one requested document When the main button data is formatted Then the step is done and shows the document name with the chevron icon`() =
        runTest(StandardTestDispatcher()) {
            // Given
            val interactor = createInteractor()

            val baseItem = ListItemDataUi(
                itemId = "base-id",
                mainContentData = ListItemMainContentDataUi.Text(
                    text = "Home Screen main button text default"
                ),
                trailingContentData = ListItemTrailingContentDataUi.Icon(
                    iconData = AppIcons.ChevronRight
                )
            )

            val requestedDocs = listOf(TestData.pidFullRequestedDocument)

            // When
            val updated = interactor.formatMainButtonData(
                requestedDocs = requestedDocs,
                existingMainButtonData = baseItem
            )

            // Then
            assertEquals(baseItem.itemId, updated.itemId)

            val updatedMain = updated.mainContentData
            assertIs<ListItemMainContentDataUi.Text>(updatedMain)
            assertEquals("All data PID", updatedMain.text)
            assertEquals("Home Screen main button description selected", updated.supportingText)
            assertEquals(
                StepBadgeDataUi(number = 1, status = StepStatusUi.DONE),
                updated.stepBadgeData()
            )

            val trailing = updated.trailingContentData
            assertIs<ListItemTrailingContentDataUi.Icon>(trailing)
            assertEquals(AppIcons.ChevronRight, trailing.iconData)
        }

    @Test
    fun `Given a base item and two requested documents When the main button data is formatted Then the names are joined with the separator`() =
        runTest(StandardTestDispatcher()) {
            // Given
            val interactor = createInteractor()

            val baseItem = ListItemDataUi(
                itemId = "base-id",
                mainContentData = ListItemMainContentDataUi.Text(
                    text = "Home Screen main button text default"
                ),
                trailingContentData = ListItemTrailingContentDataUi.Icon(
                    iconData = AppIcons.ChevronRight
                )
            )

            val requestedDocs = listOf(
                TestData.pidFullRequestedDocument,
                TestData.mdlCustomRequestedDocument,
            )

            // When
            val updated = interactor.formatMainButtonData(
                requestedDocs = requestedDocs,
                existingMainButtonData = baseItem
            )

            // Then
            val updatedMain = updated.mainContentData as ListItemMainContentDataUi.Text
            assertEquals("All data PID ; Some data MDL", updatedMain.text)
        }

    //endregion

    //region getScanStepData

    @Test
    fun `Given no requested documents When the scan step is requested Then it is an upcoming step without an icon`() = runTest(StandardTestDispatcher()) {
        // Given
        val interactor = createInteractor()

        // When
        val item = interactor.getScanStepData(hasRequestedDocs = false)

        // Then
        val main = item.mainContentData
        assertIs<ListItemMainContentDataUi.Text>(main)
        assertEquals("Home Screen scan step text", main.text)
        assertEquals("Home Screen scan step description", item.supportingText)
        assertEquals(
            StepBadgeDataUi(number = 2, status = StepStatusUi.UPCOMING),
            item.stepBadgeData()
        )
        assertNull(item.trailingContentData)
    }

    @Test
    fun `Given requested documents When the scan step is requested Then it is the current step with the scanner icon`() = runTest(StandardTestDispatcher()) {
        // Given
        val interactor = createInteractor()

        // When
        val item = interactor.getScanStepData(hasRequestedDocs = true)

        // Then
        assertEquals(
            StepBadgeDataUi(number = 2, status = StepStatusUi.CURRENT),
            item.stepBadgeData()
        )

        val trailing = item.trailingContentData
        assertIs<ListItemTrailingContentDataUi.Icon>(trailing)
        assertEquals(AppIcons.QrScanner, trailing.iconData)
    }

    //endregion

    //region closeApp

    @Test
    fun `Given an interactor When closeApp is called Then the platform controller closes the app and does not open the settings`() = runTest(StandardTestDispatcher()) {
        // Given
        val platformController = mock<PlatformController>(MockMode.autoUnit)
        val interactor = createInteractor(platformController = platformController)

        // When
        interactor.closeApp()

        // Then
        verify(exactly(1)) { platformController.closeApp() }
        verify(exactly(0)) { platformController.openAppSettings() }
    }

    //endregion

    //region Mocks

    private fun stringResourceProvider(): ResourceProvider {
        val resourceProvider = documentTypeResourceProvider()
        every {
            resourceProvider.getSharedString(Res.string.home_screen_title)
        } returns "Home Screen title"
        every {
            resourceProvider.getSharedString(Res.string.home_screen_main_button_text_default)
        } returns "Home Screen main button text default"
        every {
            resourceProvider.getSharedString(Res.string.home_screen_main_button_description_default)
        } returns "Home Screen main button description default"
        every {
            resourceProvider.getSharedString(Res.string.home_screen_main_button_description_selected)
        } returns "Home Screen main button description selected"
        every {
            resourceProvider.getSharedString(Res.string.home_screen_main_button_text_separator)
        } returns " ; "
        every {
            resourceProvider.getSharedString(Res.string.home_screen_scan_step_text)
        } returns "Home Screen scan step text"
        every {
            resourceProvider.getSharedString(Res.string.home_screen_scan_step_description)
        } returns "Home Screen scan step description"
        return resourceProvider
    }

    private fun ListItemDataUi.stepBadgeData(): StepBadgeDataUi {
        val leading = leadingContentData
        assertIs<ListItemLeadingContentDataUi.Step>(leading)
        return leading.stepBadgeData
    }

    //endregion
}