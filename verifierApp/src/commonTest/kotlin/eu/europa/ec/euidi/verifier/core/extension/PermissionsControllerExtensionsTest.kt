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

package eu.europa.ec.euidi.verifier.core.extension

import dev.icerock.moko.permissions.Permission
import dev.icerock.moko.permissions.PermissionsController
import dev.icerock.moko.permissions.bluetooth.BLUETOOTH_CONNECT
import dev.icerock.moko.permissions.bluetooth.BLUETOOTH_LE
import dev.mokkery.answering.returns
import dev.mokkery.everySuspend
import dev.mokkery.mock
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PermissionsControllerExtensionsTest {

    //region arePermissionsGranted

    /** iOS needs no permission as long as the transfer is not available there. */
    @Test
    fun `Given no required permission When it is checked Then everything is granted`() =
        runTest(StandardTestDispatcher()) {
            // Given
            val permissionsController = mock<PermissionsController>()

            // When
            val granted = permissionsController.arePermissionsGranted()

            // Then
            assertTrue(granted)
        }

    @Test
    fun `Given two required permissions When one of them is missing Then not everything is granted`() =
        runTest(StandardTestDispatcher()) {
            // Given
            val permissionsController = mock<PermissionsController> {
                everySuspend { isPermissionGranted(Permission.BLUETOOTH_LE) } returns true
                everySuspend { isPermissionGranted(Permission.BLUETOOTH_CONNECT) } returns false
            }

            // When
            val granted = permissionsController.arePermissionsGranted(
                Permission.BLUETOOTH_LE,
                Permission.BLUETOOTH_CONNECT
            )

            // Then
            assertFalse(granted)
        }

    //endregion
}
