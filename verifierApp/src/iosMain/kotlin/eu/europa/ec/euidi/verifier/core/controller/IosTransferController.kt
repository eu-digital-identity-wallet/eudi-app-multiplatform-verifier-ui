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

package eu.europa.ec.euidi.verifier.core.controller

import dev.icerock.moko.permissions.Permission
import eu.europa.ec.euidi.verifier.core.provider.ResourceProvider
import eu.europa.ec.euidi.verifier.domain.config.model.Logger
import eu.europa.ec.euidi.verifier.domain.model.RequestedDocumentDomain
import eudiverifier.verifierapp.generated.resources.Res
import eudiverifier.verifierapp.generated.resources.transfer_status_screen_error_not_available_on_ios
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlin.time.Duration

/**
 * Holds the place of the transfer on iOS, which is not implemented yet: every request ends in an
 * error that says so. It asks for no permission, so that nothing stands before that error.
 */
internal class IosTransferController(
    private val resourceProvider: ResourceProvider
) : TransferController {

    override val requiredPermissions: List<Permission> = emptyList()

    override fun initializeVerifier(
        certificates: List<String>,
        logger: Logger,
        revocationCheckTimeout: Duration
    ) {
    }

    override fun initializeTransferManager(
        useL2Cap: Boolean,
        clearBleCache: Boolean
    ) {
    }

    override fun startEngagement(qrCode: String) {}

    override fun sendRequest(
        requestedDocs: List<RequestedDocumentDomain>,
        retainData: Boolean
    ): Flow<TransferStatus> = flowOf(
        TransferStatus.Error(
            message = resourceProvider.getSharedString(
                Res.string.transfer_status_screen_error_not_available_on_ios
            ),
            canRetry = false
        )
    )

    override fun stopConnection() {}
}