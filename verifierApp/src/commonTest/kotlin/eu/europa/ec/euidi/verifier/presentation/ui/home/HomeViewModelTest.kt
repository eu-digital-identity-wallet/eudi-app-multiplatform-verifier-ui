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

package eu.europa.ec.euidi.verifier.presentation.ui.home

import app.cash.turbine.test
import dev.mokkery.MockMode
import dev.mokkery.answering.returns
import dev.mokkery.every
import dev.mokkery.everySuspend
import dev.mokkery.mock
import dev.mokkery.verify
import dev.mokkery.verify.VerifyMode.Companion.exactly
import eu.europa.ec.euidi.verifier.domain.interactor.HomeInteractor
import eu.europa.ec.euidi.verifier.presentation.MviViewModelTest
import eu.europa.ec.euidi.verifier.presentation.component.ListItemDataUi
import eu.europa.ec.euidi.verifier.presentation.component.ListItemMainContentDataUi
import eu.europa.ec.euidi.verifier.presentation.model.RequestedDocsHolder
import eu.europa.ec.euidi.verifier.presentation.navigation.NavItem
import eu.europa.ec.euidi.verifier.presentation.ui.home.HomeViewModelContract.Effect
import eu.europa.ec.euidi.verifier.presentation.ui.home.HomeViewModelContract.Event
import eu.europa.ec.euidi.verifier.testutil.TestData
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HomeViewModelTest : MviViewModelTest() {

    private val buttonData = ListItemDataUi(
        itemId = "btn",
        mainContentData = ListItemMainContentDataUi.Text("Create request")
    )

    private val upcomingScanStep = ListItemDataUi(
        itemId = "scan",
        mainContentData = ListItemMainContentDataUi.Text("Scan later")
    )

    private val currentScanStep = ListItemDataUi(
        itemId = "scan",
        mainContentData = ListItemMainContentDataUi.Text("Scan now")
    )

    private val docs = listOf(TestData.pidFullRequestedDocument)

    private val formattedButton = buttonData.copy(
        mainContentData = ListItemMainContentDataUi.Text("Full PID")
    )

    private fun homeInteractor(): HomeInteractor = mock<HomeInteractor>(MockMode.autoUnit) {
        every { getScreenTitle() } returns "Home"
        every { getDefaultMainButtonData() } returns buttonData
        every { getScanStepData(hasRequestedDocs = false) } returns upcomingScanStep
    }

    private fun homeInteractorWithDocs(): HomeInteractor = homeInteractor().also { interactor ->
        every { interactor.getScanStepData(hasRequestedDocs = true) } returns currentScanStep
        everySuspend { interactor.formatMainButtonData(docs, buttonData) } returns formattedButton
    }

    //region OnResume

    @Test
    fun `Given a view model When OnResume is received without documents Then the title and both steps are loaded with their default data`() = runTest(testDispatcher) {
        // Given
        val viewModel = HomeViewModel(homeInteractor())

        // When
        viewModel.setEvent(Event.OnResume(docs = null))

        // Then
        val state = viewModel.uiState.value
        assertEquals("Home", state.screenTitle)
        assertEquals(buttonData, state.mainButtonData)
        assertEquals(upcomingScanStep, state.scanStepData)
        assertFalse(state.isLoading)
        assertTrue(state.requestedDocs.isEmpty())
        assertFalse(state.isScanStepEnabled)
    }

    @Test
    fun `Given requested documents When OnResume is received Then the main button is formatted and scanning is the current step and can be tapped`() =
        runTest(testDispatcher) {
            // Given
            val viewModel = HomeViewModel(homeInteractorWithDocs())

            // When
            viewModel.setEvent(Event.OnResume(docs = docs))

            // Then
            val state = viewModel.uiState.value
            assertEquals(docs, state.requestedDocs)
            assertTrue(state.isScanStepEnabled)
            assertEquals(formattedButton, state.mainButtonData)
            assertEquals(currentScanStep, state.scanStepData)
            assertFalse(state.isLoading)
        }

    /**
     * First resume loads the default button; second resume must reuse it (no re-fetch).
     */
    @Test
    fun `Given a view model When it is resumed twice Then the default main button is fetched once and the second resume formats it`() =
        runTest(testDispatcher) {
            // Given
            val interactor = homeInteractorWithDocs()
            val viewModel = HomeViewModel(interactor)

            // When
            viewModel.setEvent(Event.OnResume(docs = null))
            viewModel.setEvent(Event.OnResume(docs = docs))

            // Then
            assertEquals(formattedButton, viewModel.uiState.value.mainButtonData)
            verify(exactly(1)) { interactor.getScreenTitle() }
            verify(exactly(1)) { interactor.getDefaultMainButtonData() }
        }

    @Test
    fun `Given chosen documents When OnResume is received without documents Then both steps stay as they are`() =
        runTest(testDispatcher) {
            // Given
            val viewModel = HomeViewModel(homeInteractorWithDocs())
            viewModel.setEvent(Event.OnResume(docs = docs))
            val stateWithDocs = viewModel.uiState.value

            // When
            viewModel.setEvent(Event.OnResume(docs = emptyList()))

            // Then
            assertEquals(docs, stateWithDocs.requestedDocs)
            assertEquals(stateWithDocs, viewModel.uiState.value)
        }

    //endregion

    //region DismissError

    @Test
    fun `Given a view model When DismissError is received Then there is no error`() = runTest(testDispatcher) {
        // Given
        val viewModel = HomeViewModel(homeInteractor())

        // When
        viewModel.setEvent(Event.DismissError)

        // Then
        assertNull(viewModel.uiState.value.error)
    }

    //endregion

    //region OnBackClicked

    @Test
    fun `Given a view model When OnBackClicked is received Then the interactor closes the app`() = runTest(testDispatcher) {
        // Given
        val interactor = homeInteractor()
        val viewModel = HomeViewModel(interactor)

        // When
        viewModel.setEvent(Event.OnBackClicked)

        // Then
        verify(exactly(1)) { interactor.closeApp() }
    }

    //endregion

    //region navigation effects

    @Test
    fun `Given chosen documents When OnTapToScanQrCode is received Then it navigates to QR scan with them`() =
        runTest(testDispatcher) {
            // Given
            val viewModel = HomeViewModel(homeInteractorWithDocs())
            viewModel.setEvent(Event.OnResume(docs = docs))

            viewModel.effect.test {
                // When
                viewModel.setEvent(Event.OnTapToScanQrCode)

                // Then
                assertEquals(
                    Effect.Navigation.SaveDocsToBackstackAndGoTo(
                        screen = NavItem.QrScan,
                        requestedDocs = RequestedDocsHolder(items = docs)
                    ),
                    awaitItem()
                )
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `Given a view model When OnMenuClick is received Then it navigates to the menu screen`() = runTest(testDispatcher) {
        // Given
        val viewModel = HomeViewModel(homeInteractor())

        viewModel.effect.test {
            // When
            viewModel.setEvent(Event.OnMenuClick)

            // Then
            assertEquals(Effect.Navigation.PushScreen(NavItem.Menu), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Given a view model When OnTapToCreateRequest is received Then it navigates to the documents-to-request screen without documents`() =
        runTest(testDispatcher) {
            // Given
            val viewModel = HomeViewModel(homeInteractor())

            viewModel.effect.test {
                // When
                viewModel.setEvent(Event.OnTapToCreateRequest)

                // Then
                assertEquals(
                    Effect.Navigation.SaveDocsToBackstackAndGoTo(
                        screen = NavItem.DocToRequest,
                        requestedDocs = RequestedDocsHolder(items = emptyList())
                    ),
                    awaitItem()
                )
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `Given chosen documents When OnTapToCreateRequest is received Then it navigates to the documents-to-request screen with them`() =
        runTest(testDispatcher) {
            // Given
            val viewModel = HomeViewModel(homeInteractorWithDocs())
            viewModel.setEvent(Event.OnResume(docs = docs))

            viewModel.effect.test {
                // When
                viewModel.setEvent(Event.OnTapToCreateRequest)

                // Then
                assertEquals(
                    Effect.Navigation.SaveDocsToBackstackAndGoTo(
                        screen = NavItem.DocToRequest,
                        requestedDocs = RequestedDocsHolder(items = docs)
                    ),
                    awaitItem()
                )
                cancelAndIgnoreRemainingEvents()
            }
        }

    //endregion
}
