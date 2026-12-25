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

package eu.europa.ec.euidi.verifier.domain.config

import eu.europa.ec.euidi.verifier.core.controller.PlatformController
import eu.europa.ec.euidi.verifier.core.controller.model.BuildType
import eu.europa.ec.euidi.verifier.core.controller.model.FlavorType
import eu.europa.ec.euidi.verifier.domain.config.model.AttestationType
import eu.europa.ec.euidi.verifier.domain.config.model.ClaimItem
import eu.europa.ec.euidi.verifier.domain.config.model.DocumentMode
import eu.europa.ec.euidi.verifier.domain.config.model.Logger
import eu.europa.ec.euidi.verifier.domain.config.model.SupportedDocuments
import eudiverifier.verifierapp.generated.resources.Res
import org.jetbrains.compose.resources.ExperimentalResourceApi
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

internal interface ConfigProvider {

    val buildType: BuildType

    val flavorType: FlavorType

    val appVersion: String

    val supportedDocuments: SupportedDocuments

    val logger: Logger

    /**
     * How long the app waits for each status list. A document whose list does not answer in time is
     * shown with the revocation status "Not known".
     */
    val revocationCheckTimeout: Duration

    /**
     * Whether the app's screens are kept out of screenshots, screen recordings and the recent-apps
     * preview on Android (`FLAG_SECURE` on the activity's window, which its dialogs inherit). Off
     * in the reference configuration, so that its screens can be captured in development and
     * testing; a production build should turn it on. It has no effect on iOS, where the app
     * receives no documents yet.
     */
    val shouldPreventScreenCapture: Boolean

    fun getDocumentModes(attestationType: AttestationType): List<DocumentMode>

    /**
     * The trust anchors of the app, as PEM certificates.
     *
     * A received document is shown as issued by a trusted issuer only when the certificate that
     * signed it chains up to one of them.
     */
    suspend fun getCertificates(): List<String>
}

internal class ConfigProviderImpl(private val platformController: PlatformController) : ConfigProvider {

    override val buildType: BuildType
        get() = platformController.buildType

    override val flavorType: FlavorType
        get() = platformController.flavorType

    override val appVersion: String
        get() = "${platformController.appVersion}-${flavorType.name}"

    override val revocationCheckTimeout: Duration = 5.seconds

    override val shouldPreventScreenCapture: Boolean = false

    override fun getDocumentModes(attestationType: AttestationType): List<DocumentMode> {
        return when (attestationType) {
            AttestationType.Pid -> listOf(DocumentMode.FULL, DocumentMode.CUSTOM)
            AttestationType.Mdl -> listOf(DocumentMode.FULL, DocumentMode.CUSTOM)
            AttestationType.EmployeeId -> listOf(DocumentMode.FULL, DocumentMode.CUSTOM)
            is AttestationType.Other -> emptyList()
        }
    }

    @OptIn(ExperimentalResourceApi::class)
    override suspend fun getCertificates(): List<String> = listOf(
        Res.readBytes("files/certs/pidissuerca02_cz.pem").decodeToString(),
        Res.readBytes("files/certs/pidissuerca02_ee.pem").decodeToString(),
        Res.readBytes("files/certs/pidissuerca02_eu.pem").decodeToString(),
        Res.readBytes("files/certs/pidissuerca02_lu.pem").decodeToString(),
        Res.readBytes("files/certs/pidissuerca02_nl.pem").decodeToString(),
        Res.readBytes("files/certs/pidissuerca02_pt.pem").decodeToString(),
        Res.readBytes("files/certs/pidissuerca02_ut.pem").decodeToString()
    )

    override val supportedDocuments = SupportedDocuments(
        mapOf(
            AttestationType.Pid to listOf(
                ClaimItem("family_name"),
                ClaimItem("given_name"),
                ClaimItem("birth_date"),
                ClaimItem("expiry_date"),
                ClaimItem("issuing_country"),
                ClaimItem("issuing_authority"),
                ClaimItem("document_number"),
                ClaimItem("portrait"),
                ClaimItem("sex"),
                ClaimItem("nationality"),
                ClaimItem("issuing_jurisdiction"),
                ClaimItem("resident_address"),
                ClaimItem("resident_country"),
                ClaimItem("resident_state"),
                ClaimItem("resident_city"),
                ClaimItem("resident_postal_code"),
                ClaimItem("age_in_years"),
                ClaimItem("age_birth_year"),
                ClaimItem("age_over_18"),
                ClaimItem("issuance_date"),
                ClaimItem("email_address"),
                ClaimItem("resident_street"),
                ClaimItem("resident_house_number"),
                ClaimItem("personal_administrative_number"),
                ClaimItem("mobile_phone_number"),
                ClaimItem("family_name_birth"),
                ClaimItem("given_name_birth"),
                ClaimItem("place_of_birth"),
                ClaimItem("trust_anchor")
            ),
            AttestationType.Mdl to listOf(
                ClaimItem("family_name"),
                ClaimItem("given_name"),
                ClaimItem("birth_date"),
                ClaimItem("expiry_date"),
                ClaimItem("issue_date"),
                ClaimItem("issuing_country"),
                ClaimItem("issuing_authority"),
                ClaimItem("document_number"),
                ClaimItem("portrait"),
                ClaimItem("sex"),
                ClaimItem("nationality"),
                ClaimItem("issuing_jurisdiction"),
                ClaimItem("resident_address"),
                ClaimItem("resident_country"),
                ClaimItem("resident_state"),
                ClaimItem("resident_city"),
                ClaimItem("resident_postal_code"),
                ClaimItem("age_in_years"),
                ClaimItem("age_birth_year"),
                ClaimItem("age_over_18"),
                ClaimItem("driving_privileges"),
                ClaimItem("un_distinguishing_sign"),
                ClaimItem("administrative_number"),
                ClaimItem("height"),
                ClaimItem("weight"),
                ClaimItem("eye_colour"),
                ClaimItem("hair_colour"),
                ClaimItem("birth_place"),
                ClaimItem("portrait_capture_date"),
                ClaimItem("biometric_template_xx"),
                ClaimItem("family_name_national_character"),
                ClaimItem("given_name_national_character"),
                ClaimItem("signature_usual_mark")
            ),
            AttestationType.EmployeeId to listOf(
                ClaimItem("given_name"),
                ClaimItem("family_name"),
                ClaimItem("birth_date"),
                ClaimItem("employee_id"),
                ClaimItem("employer_name"),
                ClaimItem("employment_start_date"),
                ClaimItem("employment_type"),
                ClaimItem("country_code"),
            ),
        )
    )

    override val logger: Logger
        get() = when (buildType) {
            BuildType.DEBUG -> Logger.LEVEL_DEBUG
            BuildType.RELEASE -> Logger.OFF
        }
}