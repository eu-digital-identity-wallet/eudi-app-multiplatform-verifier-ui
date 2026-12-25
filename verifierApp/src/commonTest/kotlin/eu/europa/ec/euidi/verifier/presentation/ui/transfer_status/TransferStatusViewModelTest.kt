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

package eu.europa.ec.euidi.verifier.presentation.ui.transfer_status

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import dev.icerock.moko.permissions.Permission
import dev.icerock.moko.permissions.bluetooth.BLUETOOTH_LE
import dev.mokkery.MockMode
import dev.mokkery.answering.calls
import dev.mokkery.answering.returns
import dev.mokkery.every
import dev.mokkery.everySuspend
import dev.mokkery.matcher.any
import dev.mokkery.mock
import dev.mokkery.verify
import dev.mokkery.verify.VerifyMode.Companion.exactly
import dev.mokkery.verifySuspend
import eu.europa.ec.euidi.verifier.core.controller.TransferStatus
import eu.europa.ec.euidi.verifier.core.provider.ResourceProvider
import eu.europa.ec.euidi.verifier.domain.interactor.TransferStatusInteractor
import eu.europa.ec.euidi.verifier.domain.model.ReceivedDocumentsDomain
import eu.europa.ec.euidi.verifier.presentation.MviViewModelTest
import eu.europa.ec.euidi.verifier.presentation.model.RequestedDocsHolder
import eu.europa.ec.euidi.verifier.presentation.ui.transfer_status.TransferStatusViewModelContract.Effect
import eu.europa.ec.euidi.verifier.presentation.ui.transfer_status.TransferStatusViewModelContract.Event
import eu.europa.ec.euidi.verifier.testutil.TestData
import eudiverifier.verifierapp.generated.resources.Res
import eudiverifier.verifierapp.generated.resources.transfer_status_screen_error_disconnected
import eudiverifier.verifierapp.generated.resources.transfer_status_screen_status_error
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TransferStatusViewModelTest : MviViewModelTest() {

    private val qrCode = "mdoc:test"
    private val docs = listOf(TestData.pidFullRequestedDocument)
    private val permissions = listOf(Permission.BLUETOOTH_LE)

    private fun transferInteractor(
        statusFlow: Flow<TransferStatus> = flowOf()
    ): TransferStatusInteractor = mock(MockMode.autoUnit) {
        every { getRequiredPermissions() } returns permissions
        everySuspend { getRequestData(any()) } returns "Requesting: Full PID"
        everySuspend { getConnectionStatus(any()) } returns statusFlow
    }

    private fun resourceProvider(): ResourceProvider = mock {
        every { getSharedString(any()) } calls { (resource: StringResource) -> resource.key }
        every { getSharedString(any(), *any()) } calls { (resource: StringResource) -> resource.key }
    }

    private fun viewModel(
        interactor: TransferStatusInteractor = transferInteractor(),
        resourceProvider: ResourceProvider = resourceProvider(),
        savedStateHandle: SavedStateHandle = SavedStateHandle(),
    ) = TransferStatusViewModel(interactor, resourceProvider, qrCode, savedStateHandle)

    private fun failedTransferViewModel(): TransferStatusViewModel = viewModel(
        interactor = transferInteractor(statusFlow = flowOf(TransferStatus.Error("boom")))
    ).apply {
        setEvent(Event.Init(docs = docs))
        setEvent(Event.StartProximity)
    }

    //region Init

    @Test
    fun `Given a view model When Init is received Then the requested document types are loaded`() = runTest(testDispatcher) {
        // Given
        val viewModel = viewModel()

        // When
        viewModel.setEvent(Event.Init(docs = docs))

        // Then
        val state = viewModel.uiState.value
        assertEquals("Requesting: Full PID", state.requestedDocTypes)
        assertEquals(docs, state.requestedDocs)
        assertFalse(state.isLoading)
    }

    //endregion

    //region permissions

    @Test
    fun `Given a view model When RequestPermissions is received Then the request effect is emitted and progress is marked`() =
        runTest(testDispatcher) {
            // Given
            val viewModel = viewModel()

            viewModel.effect.test {
                // When
                viewModel.setEvent(Event.RequestPermissions)

                // Then
                assertEquals(Effect.RequestPermissions(permissions), awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
            assertTrue(viewModel.uiState.value.permissionsRequestInProgress)
        }

    @Test
    fun `Given a view model When RequestPermissions is received twice Then the second one is ignored while the first is in progress`() =
        runTest(testDispatcher) {
            // Given
            val viewModel = viewModel()

            viewModel.effect.test {
                // When
                viewModel.setEvent(Event.RequestPermissions)

                // Then
                assertEquals(Effect.RequestPermissions(permissions), awaitItem())

                // When
                viewModel.setEvent(Event.RequestPermissions)

                // Then
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `Given a view model before engagement When permissions are granted Then PermissionsGranted is emitted and the request is no longer in progress`() =
        runTest(testDispatcher) {
            // Given
            val viewModel = viewModel()

            viewModel.effect.test {
                // When
                viewModel.setEvent(Event.PermissionReceived(denied = false))

                // Then
                assertEquals(Effect.PermissionsGranted, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
            val state = viewModel.uiState.value
            assertEquals(true, state.hasPermissions)
            assertFalse(state.permissionsRequestInProgress)
        }

    /**
     * StartProximity sets engagementStarted = true.
     */
    @Test
    fun `Given an engagement in progress When permissions are denied Then PermissionsRevoked is emitted and permissions are cleared`() =
        runTest(testDispatcher) {
            // Given
            val viewModel = viewModel(interactor = transferInteractor(statusFlow = flowOf()))
            viewModel.setEvent(Event.Init(docs = docs))
            viewModel.setEvent(Event.StartProximity)

            viewModel.effect.test {
                // When
                viewModel.setEvent(Event.PermissionReceived(denied = true))

                // Then
                assertEquals(Effect.PermissionsRevoked, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
            assertEquals(false, viewModel.uiState.value.hasPermissions)
        }

    @Test
    fun `Given a view model before engagement When permissions are denied Then no effect is emitted and permissions stay cleared`() =
        runTest(testDispatcher) {
            // Given
            val viewModel = viewModel()

            viewModel.effect.test {
                // When
                viewModel.setEvent(Event.PermissionReceived(denied = true))

                // Then
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
            assertEquals(false, viewModel.uiState.value.hasPermissions)
        }

    /**
     * StartProximity sets engagementStarted = true.
     */
    @Test
    fun `Given an engagement in progress When permissions are granted Then no effect is emitted and permissions are set`() =
        runTest(testDispatcher) {
            // Given
            val viewModel = viewModel(interactor = transferInteractor(statusFlow = flowOf()))
            viewModel.setEvent(Event.Init(docs = docs))
            viewModel.setEvent(Event.StartProximity)

            viewModel.effect.test {
                // When
                viewModel.setEvent(Event.PermissionReceived(denied = false))

                // Then
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
            assertEquals(true, viewModel.uiState.value.hasPermissions)
        }

    @Test
    fun `Given a view model When OpenAppSettings is received Then the open-settings effect is emitted`() = runTest(testDispatcher) {
        // Given
        val viewModel = viewModel()

        viewModel.effect.test {
            // When
            viewModel.setEvent(Event.OpenAppSettings)

            // Then
            assertEquals(Effect.OpenAppSettings, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    //endregion

    //region proximity / connection status

    @Test
    fun `Given an initialised view model with non-terminal statuses When StartProximity is received Then the connection is prepared and engagement starts and the status is mapped`() =
        runTest(testDispatcher) {
            // Given
            val interactor = transferInteractor(
                statusFlow = flowOf(
                    TransferStatus.Connected,
                    TransferStatus.Connecting,
                    TransferStatus.DeviceEngagementCompleted,
                    TransferStatus.RequestSent,
                )
            )
            val viewModel = viewModel(interactor = interactor)
            viewModel.setEvent(Event.Init(docs = docs))

            // When
            viewModel.setEvent(Event.StartProximity)

            // Then
            assertTrue(viewModel.uiState.value.engagementStarted)
            assertEquals(
                "transfer_status_screen_status_request_sent",
                viewModel.uiState.value.connectionStatus
            )
            verifySuspend(exactly(1)) { interactor.prepareConnection() }
            verify(exactly(1)) { interactor.startEngagement(qrCode) }
        }

    @Test
    fun `Given a status that does not end the connection When it is reported Then its own text is shown`() =
        runTest(testDispatcher) {
            // Given
            val statuses = listOf(
                TransferStatus.Connected,
                TransferStatus.Connecting,
                TransferStatus.DeviceEngagementCompleted,
                TransferStatus.RequestSent,
            )

            // When
            val texts = statuses.map { status ->
                val viewModel = viewModel(
                    interactor = transferInteractor(statusFlow = flowOf(status))
                )
                viewModel.setEvent(Event.StartProximity)
                viewModel.uiState.value.connectionStatus
            }

            // Then
            assertEquals(
                listOf<String?>(
                    "transfer_status_screen_status_connected",
                    "transfer_status_screen_status_connecting",
                    "transfer_status_screen_status_device_engagement_completed",
                    "transfer_status_screen_status_request_sent",
                ),
                texts
            )
        }

    @Test
    fun `Given a connection that reports an error When StartProximity is received Then the error is shown and the connection is stopped`() =
        runTest(testDispatcher) {
            // Given
            val interactor = transferInteractor(statusFlow = flowOf(TransferStatus.Error("boom")))
            val resourceProvider = resourceProvider()
            val viewModel = viewModel(interactor = interactor, resourceProvider = resourceProvider)
            viewModel.setEvent(Event.Init(docs = docs))

            viewModel.effect.test {
                // When
                viewModel.setEvent(Event.StartProximity)

                // Then
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
            assertEquals("boom", viewModel.uiState.value.error?.errorSubTitle)
            assertFalse(viewModel.uiState.value.isLoading)
            verify(exactly(1)) {
                resourceProvider.getSharedString(
                    Res.string.transfer_status_screen_status_error,
                    "boom"
                )
            }
            verifySuspend(exactly(1)) { interactor.stopConnection() }
        }

    @Test
    fun `Given a transfer that is not available When StartProximity is received Then the error offers no retry`() =
        runTest(testDispatcher) {
            // Given
            val notAvailable = TransferStatus.Error(message = "not available", canRetry = false)
            val viewModel = viewModel(
                interactor = transferInteractor(statusFlow = flowOf(notAvailable))
            )
            viewModel.setEvent(Event.Init(docs = docs))

            // When
            viewModel.setEvent(Event.StartProximity)

            // Then
            assertEquals("not available", viewModel.uiState.value.error?.errorSubTitle)
            assertNull(viewModel.uiState.value.error?.onRetry)
        }

    @Test
    fun `Given a connection that reports a disconnect When StartProximity is received Then an error tells that no response was sent`() =
        runTest(testDispatcher) {
            // Given
            val interactor = transferInteractor(statusFlow = flowOf(TransferStatus.Disconnected))
            val viewModel = viewModel(interactor = interactor)
            viewModel.setEvent(Event.Init(docs = docs))

            // When
            viewModel.setEvent(Event.StartProximity)

            // Then
            assertEquals(
                "transfer_status_screen_error_disconnected",
                viewModel.uiState.value.error?.errorSubTitle
            )
            verifySuspend(exactly(1)) { interactor.stopConnection() }
        }

    @Test
    fun `Given a failed transfer When its error is cancelled Then the error is cleared and it navigates back`() =
        runTest(testDispatcher) {
            // Given
            val viewModel = failedTransferViewModel()

            viewModel.effect.test {
                // When
                viewModel.uiState.value.error?.onCancel?.invoke()

                // Then
                assertNull(viewModel.uiState.value.error)
                assertEquals(Effect.Navigation.GoBack, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `Given a failed transfer When it is retried Then the error is cleared and it navigates to the scanner with the requested documents`() =
        runTest(testDispatcher) {
            // Given
            val viewModel = failedTransferViewModel()

            viewModel.effect.test {
                // When
                viewModel.uiState.value.error?.onRetry?.invoke()

                // Then
                assertNull(viewModel.uiState.value.error)
                assertEquals(
                    Effect.Navigation.NavigateToQrScanScreen(
                        requestedDocs = RequestedDocsHolder(items = docs)
                    ),
                    awaitItem()
                )
                cancelAndIgnoreRemainingEvents()
            }
        }

    /**
     * The screen asks for the permissions again each time it comes back to the front.
     */
    @Test
    fun `Given a failed transfer When the permissions are granted again Then no new transfer starts with the used QR code`() =
        runTest(testDispatcher) {
            // Given
            val viewModel = failedTransferViewModel()

            viewModel.effect.test {
                // When
                viewModel.setEvent(Event.PermissionReceived(denied = false))

                // Then
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }

    /**
     * Android restores the screen with a new view model and the saved state of the old one.
     */
    @Test
    fun `Given a transfer that the end of the process interrupted When the screen is restored Then an error is shown and no new transfer starts`() =
        runTest(testDispatcher) {
            // Given
            val savedStateHandle = SavedStateHandle()
            viewModel(savedStateHandle = savedStateHandle).setEvent(Event.StartProximity)
            val interactor = transferInteractor()
            val restored = viewModel(interactor = interactor, savedStateHandle = savedStateHandle)

            restored.effect.test {
                // When
                restored.setEvent(Event.PermissionReceived(denied = false))
                restored.setEvent(Event.Init(docs = docs))

                // Then
                assertEquals(
                    Res.string.transfer_status_screen_error_disconnected.key,
                    restored.uiState.value.error?.errorSubTitle
                )
                expectNoEvents()

                // When
                restored.uiState.value.error?.onRetry?.invoke()

                // Then
                assertEquals(
                    Effect.Navigation.NavigateToQrScanScreen(RequestedDocsHolder(items = docs)),
                    awaitItem()
                )
                cancelAndIgnoreRemainingEvents()
            }
            verifySuspend(exactly(0)) { interactor.startEngagement(any()) }
        }

    @Test
    fun `Given a transfer that was stopped When the screen is restored Then no error is shown and a transfer can start`() =
        runTest(testDispatcher) {
            // Given
            val savedStateHandle = SavedStateHandle()
            viewModel(savedStateHandle = savedStateHandle).apply {
                setEvent(Event.StartProximity)
                setEvent(Event.StopProximity)
            }
            val restored = viewModel(savedStateHandle = savedStateHandle)

            restored.effect.test {
                // When
                restored.setEvent(Event.Init(docs = docs))
                restored.setEvent(Event.PermissionReceived(denied = false))

                // Then
                assertEquals(Effect.PermissionsGranted, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
            assertNull(restored.uiState.value.error)
        }

    @Test
    fun `Given a wallet that disconnects after its response When StartProximity is received Then only the response is handled`() =
        runTest(testDispatcher) {
            // Given
            val interactor = transferInteractor(
                statusFlow = flowOf(
                    TransferStatus.OnResponseReceived(ReceivedDocumentsDomain(documents = emptyList())),
                    TransferStatus.Disconnected,
                )
            )
            everySuspend { interactor.transformToReceivedDocumentsUi(any(), any()) } returns emptyList()
            val viewModel = viewModel(interactor = interactor)
            viewModel.setEvent(Event.Init(docs = docs))

            viewModel.effect.test {
                // When
                viewModel.setEvent(Event.StartProximity)

                // Then
                assertEquals(
                    Effect.Navigation.NavigateToShowDocumentsScreen,
                    awaitItem()
                )
                cancelAndIgnoreRemainingEvents()
            }
            assertNull(viewModel.uiState.value.error)
        }

    @Test
    fun `Given a connection that reports a received response When StartProximity is received Then its documents are kept in memory and it navigates to the show-documents screen`() =
        runTest(testDispatcher) {
            // Given
            val receivedUi = listOf(TestData.pidReceivedDocument)
            val interactor = mock<TransferStatusInteractor>(MockMode.autoUnit) {
                everySuspend { getRequestData(any()) } returns "Requesting: Full PID"
                everySuspend {
                    getConnectionStatus(any())
                } returns flowOf(
                    TransferStatus.OnResponseReceived(ReceivedDocumentsDomain(documents = emptyList()))
                )
                everySuspend { transformToReceivedDocumentsUi(any(), any()) } returns receivedUi
            }
            val viewModel = viewModel(interactor = interactor)
            viewModel.setEvent(Event.Init(docs = docs))

            viewModel.effect.test {
                // When
                viewModel.setEvent(Event.StartProximity)

                // Then
                assertEquals(
                    Effect.Navigation.NavigateToShowDocumentsScreen,
                    awaitItem()
                )
                cancelAndIgnoreRemainingEvents()
            }
            verify(exactly(1)) { interactor.setReceivedDocuments(receivedUi) }
        }

    @Test
    fun `Given a view model When StopProximity is received Then the connection is stopped and the engagement state is reset`() =
        runTest(testDispatcher) {
            // Given
            val interactor = transferInteractor()
            val viewModel = viewModel(interactor = interactor)

            // When
            viewModel.setEvent(Event.StopProximity)

            // Then
            val state = viewModel.uiState.value
            assertFalse(state.engagementStarted)
            assertFalse(state.isLoading)
            verifySuspend(exactly(1)) { interactor.stopConnection() }
        }

    //endregion

    //region back / cancel

    @Test
    fun `Given a running transfer When OnCancelClick is received Then it navigates back and the connection is stopped`() = runTest(testDispatcher) {
        // Given
        val interactor = transferInteractor(statusFlow = MutableStateFlow(TransferStatus.Connected))
        val viewModel = viewModel(interactor = interactor)
        viewModel.setEvent(Event.Init(docs = docs))
        viewModel.setEvent(Event.StartProximity)

        viewModel.effect.test {
            // When
            viewModel.setEvent(Event.OnCancelClick)

            // Then
            assertEquals(Effect.Navigation.GoBack, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        assertFalse(viewModel.uiState.value.engagementStarted)
        assertFalse(viewModel.uiState.value.isLoading)
        verifySuspend(exactly(1)) { interactor.stopConnection() }
    }

    /**
     * The controller can still report that the check of the response was interrupted.
     */
    @Test
    fun `Given a transfer that reports an error once it is stopped When OnCancelClick is received Then no error is shown`() =
        runTest(testDispatcher) {
            // Given
            val statuses = MutableStateFlow<TransferStatus>(TransferStatus.RequestSent)
            val interactor = transferInteractor(statusFlow = statuses)
            everySuspend { interactor.stopConnection() } calls {
                statuses.value = TransferStatus.Error("stopped")
            }
            val viewModel = viewModel(interactor = interactor)
            viewModel.setEvent(Event.Init(docs = docs))
            viewModel.setEvent(Event.StartProximity)

            viewModel.effect.test {
                // When
                viewModel.setEvent(Event.OnCancelClick)

                // Then
                assertEquals(Effect.Navigation.GoBack, awaitItem())
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
            assertNull(viewModel.uiState.value.error)
            verifySuspend(exactly(1)) { interactor.stopConnection() }
        }

    @Test
    fun `Given a view model When OnBackClick is received Then it navigates back`() = runTest(testDispatcher) {
        // Given
        val viewModel = viewModel()

        viewModel.effect.test {
            // When
            viewModel.setEvent(Event.OnBackClick)

            // Then
            assertEquals(Effect.Navigation.GoBack, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    //endregion
}
