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
import dev.mokkery.answering.calls
import dev.mokkery.answering.returns
import dev.mokkery.every
import dev.mokkery.everySuspend
import dev.mokkery.matcher.any
import dev.mokkery.mock
import dev.mokkery.verify.VerifyMode.Companion.exactly
import dev.mokkery.verifySuspend
import eu.europa.ec.euidi.verifier.core.controller.DataStoreController
import eu.europa.ec.euidi.verifier.core.controller.PrefKey
import eu.europa.ec.euidi.verifier.core.provider.ResourceProvider
import eu.europa.ec.euidi.verifier.core.provider.UuidProvider
import eu.europa.ec.euidi.verifier.presentation.component.ListItemMainContentDataUi
import eu.europa.ec.euidi.verifier.presentation.component.ListItemTrailingContentDataUi
import eu.europa.ec.euidi.verifier.presentation.ui.settings.model.SettingsItemUi
import eu.europa.ec.euidi.verifier.presentation.ui.settings.model.SettingsTypeUi
import eu.europa.ec.euidi.verifier.testutil.sequentialUuidProvider
import eudiverifier.verifierapp.generated.resources.Res
import eudiverifier.verifierapp.generated.resources.settings_screen_category_data_retrieval_options_title
import eudiverifier.verifierapp.generated.resources.settings_screen_category_general_title
import eudiverifier.verifierapp.generated.resources.settings_screen_item_clear_ble_description_selected
import eudiverifier.verifierapp.generated.resources.settings_screen_item_clear_ble_description_unselected
import eudiverifier.verifierapp.generated.resources.settings_screen_item_clear_ble_title
import eudiverifier.verifierapp.generated.resources.settings_screen_item_retain_data_description_selected
import eudiverifier.verifierapp.generated.resources.settings_screen_item_retain_data_description_unselected
import eudiverifier.verifierapp.generated.resources.settings_screen_item_retain_data_title
import eudiverifier.verifierapp.generated.resources.settings_screen_item_use_l2cap_description_selected
import eudiverifier.verifierapp.generated.resources.settings_screen_item_use_l2cap_description_unselected
import eudiverifier.verifierapp.generated.resources.settings_screen_item_use_l2cap_title
import eudiverifier.verifierapp.generated.resources.settings_screen_title
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.jetbrains.compose.resources.StringResource
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SettingsInteractorTest {

    /**
     * Builds the SUT, [SettingsInteractorImpl], with a dispatcher that shares the `runTest`
     * scheduler. The [DataStoreController] is built by the caller so its [putBoolean] writes can
     * be verified.
     */
    private fun TestScope.createInteractor(
        uuidProvider: UuidProvider = sequentialUuidProvider(),
        resourceProvider: ResourceProvider = stringResourceProvider(),
        dataStoreController: DataStoreController = dataStore(),
    ): SettingsInteractor {
        val dispatcher = coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
        return SettingsInteractorImpl(
            uuidProvider = uuidProvider,
            resourceProvider = resourceProvider,
            dataStoreController = dataStoreController,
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
        assertEquals("Settings title", result)
    }

    //endregion

    //region getSettingsItemsUi

    /**
     * Expects five items: two headers, one general and two retrieval-option items. With nothing
     * stored, every switch is off.
     */
    @Test
    fun `Given an interactor with no stored values When the settings items are requested Then two sections are built with the defaults`() =
        runTest(StandardTestDispatcher()) {
            // Given
            val interactor = createInteractor(dataStoreController = dataStore())

            // When
            val items = interactor.getSettingsItemsUi()

            // Then
            assertEquals(5, items.size)

            val generalHeader = items[0] as SettingsItemUi.CategoryHeader
            assertEquals("General", generalHeader.title)

            val retainItem = items[1] as SettingsItemUi.CategoryItem
            assertEquals(SettingsTypeUi.RetainData, retainItem.type)
            assertEquals("uuid-0", retainItem.data.itemId)
            assertEquals(
                "Retain data",
                (retainItem.data.mainContentData as ListItemMainContentDataUi.Text).text
            )
            assertFalse(
                (retainItem.data.trailingContentData as ListItemTrailingContentDataUi.Switch)
                    .switchData.isChecked
            )
            assertEquals("Retain data OFF", retainItem.data.supportingText)
            assertTrue(retainItem.isLastInSection)

            val optionsHeader = items[2] as SettingsItemUi.CategoryHeader
            assertEquals("Retrieval options", optionsHeader.title)

            val useL2CapItem = items[3] as SettingsItemUi.CategoryItem
            assertEquals(SettingsTypeUi.UseL2Cap, useL2CapItem.type)
            assertFalse(useL2CapItem.isLastInSection)

            val clearBleItem = items[4] as SettingsItemUi.CategoryItem
            assertEquals(SettingsTypeUi.ClearBleCache, clearBleItem.type)
            assertTrue(clearBleItem.isLastInSection)
        }

    @Test
    fun `Given stored values When the settings items are requested Then the stored values and the selected descriptions are reflected`() =
        runTest(StandardTestDispatcher()) {
            // Given
            val interactor = createInteractor(
                dataStoreController = dataStore(
                    stored = mapOf(
                        PrefKey.RETAIN_DATA to true,
                        PrefKey.USE_L2CAP to true,
                    )
                )
            )

            // When
            val items = interactor.getSettingsItemsUi()

            // Then
            val retainItem = items[1] as SettingsItemUi.CategoryItem
            assertTrue(
                (retainItem.data.trailingContentData as ListItemTrailingContentDataUi.Switch)
                    .switchData.isChecked
            )
            assertEquals("Retain data ON", retainItem.data.supportingText)

            val useL2CapItem = items[3] as SettingsItemUi.CategoryItem
            assertTrue(
                (useL2CapItem.data.trailingContentData as ListItemTrailingContentDataUi.Switch)
                    .switchData.isChecked
            )
            assertEquals("L2CAP ON", useL2CapItem.data.supportingText)

            val clearBleItem = items[4] as SettingsItemUi.CategoryItem
            assertEquals("Clear BLE OFF", clearBleItem.data.supportingText)
        }

    //endregion

    //region togglePrefBoolean

    @Test
    fun `Given an interactor with no stored values When a general preference is toggled Then it is stored as enabled`() = runTest(StandardTestDispatcher()) {
        // Given
        val dataStoreController = dataStore()
        val interactor = createInteractor(dataStoreController = dataStoreController)

        // When
        interactor.togglePrefBoolean(PrefKey.RETAIN_DATA)

        // Then
        verifySuspend(exactly(1)) { dataStoreController.putBoolean(PrefKey.RETAIN_DATA, true) }
    }

    @Test
    fun `Given an enabled preference When it is toggled Then it is stored as disabled`() =
        runTest(StandardTestDispatcher()) {
            // Given
            val dataStoreController = dataStore(stored = mapOf(PrefKey.USE_L2CAP to true))
            val interactor = createInteractor(dataStoreController = dataStoreController)

            // When
            interactor.togglePrefBoolean(PrefKey.USE_L2CAP)

            // Then
            verifySuspend(exactly(1)) {
                dataStoreController.putBoolean(PrefKey.USE_L2CAP, false)
            }
        }

    //endregion

    //region Mocks

    /**
     * Mocks the [DataStoreController]. The two pref-grouping lists mirror production so the
     * interactor classifies keys the same way. `getBoolean` returns the stored value or falls back
     * to the supplied default (matching the real implementation), and `putBoolean` is left to the
     * `autoUnit` mode so the writes can be verified per test.
     */
    private fun dataStore(stored: Map<PrefKey, Boolean> = emptyMap()): DataStoreController {
        val dataStore = mock<DataStoreController>(MockMode.autoUnit)
        every { dataStore.getGeneralPrefs() } returns listOf(PrefKey.RETAIN_DATA)
        every {
            dataStore.getRetrievalOptionsPrefs()
        } returns listOf(PrefKey.USE_L2CAP, PrefKey.CLEAR_BLE_CACHE)
        everySuspend {
            dataStore.getBoolean(
                any(),
                any()
            )
        } calls { (key: PrefKey, default: Boolean?) ->
            stored[key] ?: default
        }
        return dataStore
    }

    private fun stringResourceProvider(): ResourceProvider {
        val resourceProvider = mock<ResourceProvider>()
        every { resourceProvider.getSharedString(any()) } calls { (resource: StringResource) ->
            when (resource) {
                Res.string.settings_screen_title -> "Settings title"

                Res.string.settings_screen_category_general_title -> "General"
                Res.string.settings_screen_category_data_retrieval_options_title -> "Retrieval options"

                Res.string.settings_screen_item_retain_data_title -> "Retain data"
                Res.string.settings_screen_item_retain_data_description_selected -> "Retain data ON"
                Res.string.settings_screen_item_retain_data_description_unselected -> "Retain data OFF"

                Res.string.settings_screen_item_use_l2cap_title -> "Use L2CAP"
                Res.string.settings_screen_item_use_l2cap_description_selected -> "L2CAP ON"
                Res.string.settings_screen_item_use_l2cap_description_unselected -> "L2CAP OFF"

                Res.string.settings_screen_item_clear_ble_title -> "Clear BLE cache"
                Res.string.settings_screen_item_clear_ble_description_selected -> "Clear BLE ON"
                Res.string.settings_screen_item_clear_ble_description_unselected -> "Clear BLE OFF"

                else -> "STR"
            }
        }
        return resourceProvider
    }

    //endregion
}