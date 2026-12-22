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

package eu.europa.ec.euidi.verifier.presentation.ui.home

import androidx.lifecycle.viewModelScope
import eu.europa.ec.euidi.verifier.domain.interactor.HomeInteractor
import eu.europa.ec.euidi.verifier.presentation.architecture.MviViewModel
import eu.europa.ec.euidi.verifier.presentation.architecture.UiEffect
import eu.europa.ec.euidi.verifier.presentation.architecture.UiEvent
import eu.europa.ec.euidi.verifier.presentation.architecture.UiState
import eu.europa.ec.euidi.verifier.presentation.component.ListItemDataUi
import eu.europa.ec.euidi.verifier.presentation.component.content.ContentErrorConfig
import eu.europa.ec.euidi.verifier.presentation.model.RequestedDocsHolder
import eu.europa.ec.euidi.verifier.presentation.model.RequestedDocumentUi
import eu.europa.ec.euidi.verifier.presentation.navigation.NavItem
import eu.europa.ec.euidi.verifier.presentation.ui.home.HomeViewModelContract.Effect
import eu.europa.ec.euidi.verifier.presentation.ui.home.HomeViewModelContract.Event
import eu.europa.ec.euidi.verifier.presentation.ui.home.HomeViewModelContract.State
import kotlinx.coroutines.launch

internal sealed interface HomeViewModelContract {
    data class State(
        val isLoading: Boolean = true,
        val error: ContentErrorConfig? = null,

        val screenTitle: String = "",
        val mainButtonData: ListItemDataUi? = null,
        val scanStepData: ListItemDataUi? = null,

        val requestedDocs: List<RequestedDocumentUi> = emptyList(),
        val isScanStepEnabled: Boolean = false,
    ) : UiState

    sealed interface Event : UiEvent {
        data class OnResume(
            val docs: List<RequestedDocumentUi>?
        ) : Event

        data object DismissError : Event
        data object OnBackClicked : Event
        data object OnMenuClick : Event
        data object OnTapToCreateRequest : Event
        data object OnTapToScanQrCode : Event
    }

    sealed interface Effect : UiEffect {
        sealed interface Navigation : Effect {
            data class PushScreen(
                val route: NavItem
            ) : Navigation

            data class SaveDocsToBackstackAndGoTo(
                val screen: NavItem,
                val requestedDocs: RequestedDocsHolder
            ) : Navigation
        }
    }
}

internal class HomeViewModel(
    private val interactor: HomeInteractor,
) : MviViewModel<Event, State, Effect>() {

    override fun createInitialState(): State {
        return State()
    }

    override fun handleEvent(event: Event) {
        when (event) {

            is Event.OnResume -> {
                initiate(docs = event.docs)
            }

            is Event.DismissError -> {
                setState { copy(error = null) }
            }

            is Event.OnBackClicked -> {
                closeApp()
            }

            is Event.OnTapToScanQrCode -> {
                setEffect {
                    Effect.Navigation.SaveDocsToBackstackAndGoTo(
                        screen = NavItem.QrScan,
                        requestedDocs = RequestedDocsHolder(
                            items = uiState.value.requestedDocs
                        )
                    )
                }
            }

            is Event.OnMenuClick -> {
                setEffect {
                    Effect.Navigation.PushScreen(
                        route = NavItem.Menu
                    )
                }
            }

            is Event.OnTapToCreateRequest -> {
                setEffect {
                    Effect.Navigation.SaveDocsToBackstackAndGoTo(
                        screen = NavItem.DocToRequest,
                        requestedDocs = RequestedDocsHolder(
                            items = uiState.value.requestedDocs
                        )
                    )
                }
            }
        }
    }

    private fun initiate(docs: List<RequestedDocumentUi>?) {
        viewModelScope.launch {

            val baseButtonData = uiState.value.mainButtonData ?: run {
                val title = interactor.getScreenTitle()
                val buttonData = interactor.getDefaultMainButtonData()
                val scanStepData = interactor.getScanStepData(hasRequestedDocs = false)
                setState {
                    copy(
                        screenTitle = title,
                        mainButtonData = buttonData,
                        scanStepData = scanStepData,
                        isLoading = false
                    )
                }
                buttonData
            }

            handleDocs(docs = docs, baseButtonData = baseButtonData)
        }
    }

    private suspend fun handleDocs(
        docs: List<RequestedDocumentUi>?,
        baseButtonData: ListItemDataUi,
    ) {
        if (!docs.isNullOrEmpty()) {
            val updatedButton = interactor.formatMainButtonData(
                requestedDocs = docs,
                existingMainButtonData = baseButtonData
            )
            val updatedScanStep = interactor.getScanStepData(hasRequestedDocs = true)

            setState {
                copy(
                    requestedDocs = docs,
                    isScanStepEnabled = true,
                    mainButtonData = updatedButton,
                    scanStepData = updatedScanStep,
                    isLoading = false
                )
            }
        }
    }

    private fun closeApp() {
        interactor.closeApp()
    }
}