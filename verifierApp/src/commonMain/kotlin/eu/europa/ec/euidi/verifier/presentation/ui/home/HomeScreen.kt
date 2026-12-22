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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import eu.europa.ec.euidi.verifier.presentation.component.AppIconAndText
import eu.europa.ec.euidi.verifier.presentation.component.AppIcons
import eu.europa.ec.euidi.verifier.presentation.component.ListItemDataUi
import eu.europa.ec.euidi.verifier.presentation.component.content.ContentScreen
import eu.europa.ec.euidi.verifier.presentation.component.content.ScreenNavigateAction
import eu.europa.ec.euidi.verifier.presentation.component.utils.LifecycleEffect
import eu.europa.ec.euidi.verifier.presentation.component.utils.SPACING_EXTRA_SMALL
import eu.europa.ec.euidi.verifier.presentation.component.utils.SPACING_LARGE
import eu.europa.ec.euidi.verifier.presentation.component.utils.SPACING_MEDIUM
import eu.europa.ec.euidi.verifier.presentation.component.utils.SPACING_SMALL
import eu.europa.ec.euidi.verifier.presentation.component.wrap.WrapIconButton
import eu.europa.ec.euidi.verifier.presentation.component.wrap.WrapListItem
import eu.europa.ec.euidi.verifier.presentation.model.RequestedDocsHolder
import eu.europa.ec.euidi.verifier.presentation.navigation.getFromCurrentBackStack
import eu.europa.ec.euidi.verifier.presentation.navigation.saveToCurrentBackStack
import eu.europa.ec.euidi.verifier.presentation.ui.home.HomeViewModelContract.Effect
import eu.europa.ec.euidi.verifier.presentation.ui.home.HomeViewModelContract.Event
import eu.europa.ec.euidi.verifier.presentation.ui.home.HomeViewModelContract.State
import eu.europa.ec.euidi.verifier.presentation.utils.Constants
import eudiverifier.verifierapp.generated.resources.Res
import eudiverifier.verifierapp.generated.resources.home_screen_description
import kotlinx.coroutines.flow.Flow
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun HomeScreen(
    navController: NavController,
    viewModel: HomeViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val backStackEntry = LocalLifecycleOwner.current

    ContentScreen(
        isLoading = state.isLoading,
        topBar = {
            TopBar(onMenuClick = { viewModel.setEvent(Event.OnMenuClick) })
        },
        navigatableAction = ScreenNavigateAction.NONE,
        onBack = { viewModel.setEvent(Event.OnBackClicked) },
        contentErrorConfig = state.error,
    ) { padding ->
        Content(
            state = state,
            onEventSend = viewModel::setEvent,
            effectFlow = viewModel.effect,
            onNavigationRequested = { navigationEffect ->
                handleNavigationEffect(
                    navigationEffect = navigationEffect,
                    navController = navController,
                    backStackEntry = backStackEntry
                )
            },
            paddingValues = padding,
        )

    }

    LifecycleEffect(
        lifecycleOwner = backStackEntry,
        lifecycleEvent = Lifecycle.Event.ON_RESUME
    ) {
        val documents = navController
            .getFromCurrentBackStack<RequestedDocsHolder>(Constants.REQUESTED_DOCUMENTS)
        viewModel.setEvent(Event.OnResume(docs = documents?.items))
    }
}

@Composable
private fun TopBar(
    onMenuClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(all = SPACING_SMALL.dp)
    ) {
        WrapIconButton(
            iconData = AppIcons.Menu,
            modifier = Modifier.align(Alignment.CenterStart),
            customTint = MaterialTheme.colorScheme.onSurface,
            onClick = onMenuClick,
        )

        AppIconAndText(
            modifier = Modifier.align(Alignment.Center),
        )
    }
}

/**
 * Does nothing once this screen was left: it still takes taps while the next screen appears, and a
 * second tap would open one more screen.
 */
private fun handleNavigationEffect(
    navigationEffect: Effect.Navigation,
    navController: NavController,
    backStackEntry: LifecycleOwner,
) {
    if (navController.currentBackStackEntry !== backStackEntry) return

    when (navigationEffect) {
        is Effect.Navigation.PushScreen -> {
            navController.navigate(route = navigationEffect.route)
        }

        is Effect.Navigation.SaveDocsToBackstackAndGoTo -> {
            navController.saveToCurrentBackStack<RequestedDocsHolder>(
                key = Constants.REQUESTED_DOCUMENTS,
                value = navigationEffect.requestedDocs
            )
            navController.navigate(route = navigationEffect.screen)
        }
    }
}

@Composable
private fun Content(
    state: State,
    onEventSend: (Event) -> Unit,
    effectFlow: Flow<Effect>,
    onNavigationRequested: (Effect.Navigation) -> Unit,
    paddingValues: PaddingValues,
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(SPACING_LARGE.dp),
    ) {
        ScreenHeader(
            title = state.screenTitle,
            modifier = Modifier.fillMaxWidth()
        )

        MainSection(
            mainButtonData = state.mainButtonData,
            scanStepData = state.scanStepData,
            modifier = Modifier.fillMaxWidth(),
            isScanStepEnabled = state.isScanStepEnabled,
            onTapToCreateRequest = {
                onEventSend(Event.OnTapToCreateRequest)
            },
            onTapToScanQrCode = {
                onEventSend(Event.OnTapToScanQrCode)
            }
        )
    }

    LaunchedEffect(Unit) {
        effectFlow.collect { effect ->
            when (effect) {
                is Effect.Navigation -> onNavigationRequested(effect)
            }
        }
    }
}

@Composable
private fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(SPACING_EXTRA_SMALL.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = stringResource(Res.string.home_screen_description),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun MainSection(
    mainButtonData: ListItemDataUi?,
    scanStepData: ListItemDataUi?,
    isScanStepEnabled: Boolean,
    modifier: Modifier = Modifier,
    onTapToCreateRequest: () -> Unit,
    onTapToScanQrCode: () -> Unit,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(SPACING_MEDIUM.dp),
    ) {
        mainButtonData?.let { safeMainButtonData ->
            StepCard(
                data = safeMainButtonData,
                modifier = Modifier.fillMaxWidth(),
                onClick = onTapToCreateRequest,
            )
        }

        scanStepData?.let { safeScanStepData ->
            StepCard(
                data = safeScanStepData,
                modifier = Modifier.fillMaxWidth(),
                onClick = onTapToScanQrCode.takeIf { isScanStepEnabled },
            )
        }
    }
}

@Composable
private fun StepCard(
    modifier: Modifier = Modifier,
    data: ListItemDataUi,
    onClick: (() -> Unit)?,
) {
    WrapListItem(
        modifier = modifier,
        item = data,
        onItemClick = onClick?.let { safeOnClick -> { safeOnClick() } },
        mainContentVerticalPadding = SPACING_MEDIUM.dp
    )
}
