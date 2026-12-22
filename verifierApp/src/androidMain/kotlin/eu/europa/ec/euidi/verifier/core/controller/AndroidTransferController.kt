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

import android.content.Context
import android.util.Base64
import eu.europa.ec.eudi.verifier.core.EudiVerifier
import eu.europa.ec.eudi.verifier.core.EudiVerifierConfig
import eu.europa.ec.eudi.verifier.core.request.DeviceRequest
import eu.europa.ec.eudi.verifier.core.request.DocRequest
import eu.europa.ec.eudi.verifier.core.statium.DocumentStatusResolver
import eu.europa.ec.eudi.verifier.core.transfer.TransferConfig
import eu.europa.ec.eudi.verifier.core.transfer.TransferEvent
import eu.europa.ec.eudi.verifier.core.transfer.TransferManager
import eu.europa.ec.euidi.verifier.core.extension.createDocumentStatusResolver
import eu.europa.ec.euidi.verifier.core.extension.toReceivedDocumentsDomain
import eu.europa.ec.euidi.verifier.core.provider.ResourceProvider
import eu.europa.ec.euidi.verifier.domain.config.model.ClaimItem
import eu.europa.ec.euidi.verifier.domain.config.model.Logger
import eu.europa.ec.euidi.verifier.presentation.model.RequestedDocumentUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import org.multipaz.mdoc.connectionmethod.MdocConnectionMethod
import org.multipaz.mdoc.connectionmethod.MdocConnectionMethodBle
import org.multipaz.util.UUID
import java.io.ByteArrayInputStream
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.ExperimentalTime
import eu.europa.ec.eudi.verifier.core.logging.Logger as CoreLogger

@OptIn(ExperimentalTime::class)
internal class AndroidTransferController(
    private val context: Context,
    private val resourceProvider: ResourceProvider
) : TransferController {

    private var transferManager: TransferManager? = null
    private lateinit var eudiVerifier: EudiVerifier
    private lateinit var documentStatusResolver: DocumentStatusResolver
    private var listener: TransferEvent.Listener? = null
    private var scope: CoroutineScope? = null

    private val _statuses = MutableSharedFlow<TransferStatus>(
        replay = 1,
        extraBufferCapacity = 8,
    )
    private val statuses: SharedFlow<TransferStatus> = _statuses.asSharedFlow()

    override fun initializeVerifier(
        certificates: List<String>,
        logger: Logger,
        revocationCheckTimeout: Duration
    ) {
        if (::eudiVerifier.isInitialized.not()) {

            val config = EudiVerifierConfig {
                configureLogging(level = logger.level)
            }

            eudiVerifier = EudiVerifier(
                context = context,
                config = config
            ) {

                val x509Certificates = certificates.mapNotNull { pem ->
                    pemToX509Certificate(pem)
                        .onFailure { error -> config.logInvalidCertificate(error) }
                        .getOrNull()
                }

                trustedCertificates(
                    certificatesProvided = x509Certificates
                )
            }

            documentStatusResolver = eudiVerifier.trustManager.createDocumentStatusResolver(
                revocationCheckTimeout = revocationCheckTimeout
            )
        }
    }

    override fun initializeTransferManager(
        bleCentralClientMode: Boolean,
        blePeripheralServerMode: Boolean,
        useL2Cap: Boolean,
        clearBleCache: Boolean
    ) {
        val connectionMethods = listOf<MdocConnectionMethod>(
            MdocConnectionMethodBle(
                supportsPeripheralServerMode = blePeripheralServerMode,
                supportsCentralClientMode = bleCentralClientMode,
                peripheralServerModeUuid = UUID.randomUUID(),
                centralClientModeUuid = UUID.randomUUID()
            )
        )

        transferManager = eudiVerifier.createTransferManager {
            addEngagementMethod(TransferConfig.EngagementMethod.QR, connectionMethods)
        }

        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }

    override fun startEngagement(qrCode: String) {
        transferManager?.startQRDeviceEngagement(qrCode)
    }

    override fun sendRequest(
        requestedDocs: List<RequestedDocumentUi>,
        retainData: Boolean,
    ): Flow<TransferStatus> {
        requireNotNull(transferManager) {
            "TransferManager is not initialized. Call initializeTransferManager() before sendRequest()."
        }

        val request = requestedDocs
            .map { it.transformToDocRequest(retainData) }
            .toDeviceRequest()

        val eventsListener = object : TransferEvent.Listener {
            override fun onEvent(event: TransferEvent) {
                with(_statuses) {
                    when (event) {
                        is TransferEvent.Connecting -> {
                            tryEmit(TransferStatus.Connecting)
                        }

                        is TransferEvent.Connected -> {
                            transferManager?.sendRequest(request)
                            tryEmit(TransferStatus.Connected)
                        }

                        is TransferEvent.DeviceEngagementCompleted -> {
                            tryEmit(TransferStatus.DeviceEngagementCompleted)
                        }

                        is TransferEvent.Disconnected -> {
                            tryEmit(TransferStatus.Disconnected)
                        }

                        is TransferEvent.Error -> {
                            tryEmit(
                                TransferStatus.Error(
                                    event.error.localizedMessage
                                        ?: resourceProvider.genericErrorMessage()
                                )
                            )
                        }

                        is TransferEvent.RequestSent -> {
                            tryEmit(TransferStatus.RequestSent)
                        }

                        is TransferEvent.ResponseReceived -> {

                            scope?.launch {
                                try {
                                    val now = Clock.System.now()

                                    val receivedDocs = event.response.toReceivedDocumentsDomain(
                                        resourceProvider = resourceProvider,
                                        atTime = now,
                                        isDocumentTrusted = { document ->
                                            eudiVerifier.isDocumentTrusted(
                                                document = document,
                                                atTime = now
                                            ).isTrusted
                                        },
                                        resolveStatus = documentStatusResolver::resolveStatus
                                    )

                                    tryEmit(
                                        TransferStatus.OnResponseReceived(
                                            receivedDocs = receivedDocs
                                        )
                                    )

                                } catch (e: CancellationException) {
                                    throw e
                                } catch (t: Throwable) {
                                    tryEmit(
                                        TransferStatus.Error(
                                            t.localizedMessage
                                                ?: resourceProvider.genericErrorMessage()
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        listener?.let { transferManager?.removeListener(it) }
        listener = eventsListener
        transferManager?.addListener(eventsListener)
        return statuses
    }

    override fun stopConnection() {
        listener?.let { transferManager?.removeListener(it) }
        listener = null
        transferManager?.stopSession()
        transferManager = null
        scope?.cancel()
        scope = null
    }

    private fun pemToX509Certificate(pem: String): Result<X509Certificate> {
        return runCatching {
            val base64 = pem
                .replace("-----BEGIN CERTIFICATE-----", "")
                .replace("-----END CERTIFICATE-----", "")
                .replace("\\s+".toRegex(), "")

            val der = Base64.decode(base64, Base64.DEFAULT)
            val cf = CertificateFactory.getInstance("X.509")

            cf.generateCertificate(ByteArrayInputStream(der)) as X509Certificate
        }
    }

    private fun EudiVerifierConfig.logInvalidCertificate(error: Throwable) {
        CoreLogger(config = this).log(
            CoreLogger.Record(
                level = CoreLogger.LEVEL_ERROR,
                message = "A trust anchor is not a valid certificate and is ignored",
                thrown = error,
                sourceClassName = TAG
            )
        )
    }

    private fun RequestedDocumentUi.transformToDocRequest(
        retainData: Boolean
    ): DocRequest {
        val requestedClaims: Map<String, Boolean> = this
            .claims
            .associate { claimItem: ClaimItem ->
                claimItem.label to retainData
            }

        return DocRequest(
            docType = this.documentType.docType,
            itemsRequest = mapOf(
                this.documentType.namespace to requestedClaims
            ),
            readerAuthCertificate = null
        )
    }

    private fun List<DocRequest>.toDeviceRequest(): DeviceRequest =
        DeviceRequest(
            docRequests = this
        )

    private companion object {
        const val TAG = "AndroidTransferController"
    }
}