# EUDI Multiplatform Verifier Application

[![License: EUPL 1.2](https://img.shields.io/badge/License-EUPL%201.2-blue.svg)](https://joinup.ec.europa.eu/software/page/eupl)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.5.0-7F52FF.svg?logo=kotlin)](https://kotlinlang.org)
[![Compose Multiplatform](https://img.shields.io/badge/Compose%20Multiplatform-1.13.0-4285F4.svg)](https://www.jetbrains.com/lp/compose-multiplatform/)
[![Android API](https://img.shields.io/badge/Android%20API-29%2B-3DDC84.svg?logo=android)](https://developer.android.com/about/versions/10)
[![iOS](https://img.shields.io/badge/iOS-18.6%2B-000000.svg?logo=apple)](https://developer.apple.com/ios/)
[![SonarCloud](https://img.shields.io/badge/SonarCloud-enabled-F3702A.svg?logo=sonarcloud)](https://sonarcloud.io)
[![Dependency Check](https://img.shields.io/badge/Dependency--Check-enabled-005A9C.svg)](https://owasp.org/www-project-dependency-check/)
[![Gitleaks](https://img.shields.io/badge/Gitleaks-enabled-orange.svg)](https://github.com/gitleaks/gitleaks)

⚠️ **Important!** Before you proceed, please read
the [EUDI Wallet Reference Implementation project description](https://github.com/eu-digital-identity-wallet/.github/blob/main/profile/reference-implementation.md)

----

## Table of contents

* [Overview](#overview)
* [Important things to know](#important-things-to-know)
* [Architecture](#architecture)
* [How to use the application](#how-to-use-the-application)
* [Application configuration](#application-configuration)
* [Theming and branding](#theming-and-branding)
* [Disclaimer](#disclaimer)
* [How to contribute](#how-to-contribute)
* [License](#license)

## Overview

The EUDI Verifier App is a cross-platform (iOS and Android) reference implementation for ISO 18013-5 proximity-based credential verification. Built with Kotlin Multiplatform (KMP/CMP), the app provides a unified codebase for business logic, leveraging platform-native libraries to ensure compliance with the latest standards and security requirements.

The EUDI Verifier App enables organizations and relying parties to:

1. Read and verify ISO 18013-5 compliant mobile credentials (mDL, PID, etc.) in person: a QR code starts the transfer and Bluetooth Low Energy (BLE) carries it.
2. Support secure, privacy-preserving credential presentation flows for in-person scenarios.
3. Demonstrate modular, reusable architecture by utilizing platform-specific low-level libraries, orchestrated by a shared multiplatform business logic layer.
4. Provide an accessible, extensible codebase for pilots, research, and real-world integration projects targeting digital identity verification.

This repository contains the source code for the multi-platform app, while credential-handling libraries are used as external dependencies.

## Important things to know

Currently, the project supports building both Android and iOS applications. However, only the Android version is fully operational. The iOS version shows the user interface, but it cannot receive documents, as the ISO 18013-5 library has not yet been implemented: a transfer ends with a message that says so. Support for this functionality is planned for a future release.

## Architecture

The codebase is one shared module plus two thin platform shells:

| Module | Role |
|---|---|
| `verifierApp` | Kotlin Multiplatform module holding **all** business logic and the Compose Multiplatform UI (Android + iOS). |
| `androidVerifierApp` | Android application shell — `VerifierApplication`, the manifest that launches the shared `ContainerActivity`, launcher icons, product flavors and signing. |
| `iosVerifierApp` | iOS application shell — a SwiftUI `ComposeView` hosting the shared `ContainerViewController`. |

## How to use the application

### Minimum device requirements

- API level 29 (Android 10) or higher, with a camera and Bluetooth Low Energy
- iOS 18.6 or higher

### Prerequisites

You can download the application (APK file) through GitHub releases [here](https://github.com/eu-digital-identity-wallet/eudi-app-multiplatform-verifier-ui/releases)

Alternatively, you can build it yourself using Xcode for iOS or Android Studio for Android.

### Build from source

#### Required tools

- **JDK 17 or newer** to start Gradle. Gradle itself runs on JDK 21, the `androidVerifierApp` module needs JDK 17, and Gradle downloads either one if it is missing
- **Android Studio** (latest stable) — for the Android app
- **Xcode 26 or newer** — for the iOS app (note that iOS is currently UI-only)
- **Git**

#### Quick start

To try the app on Android, connect a device or start an emulator and run:

```bash
git clone https://github.com/eu-digital-identity-wallet/eudi-app-multiplatform-verifier-ui.git
cd eudi-app-multiplatform-verifier-ui
./gradlew :androidVerifierApp:installDevDebug
```

The build finds the Android SDK through `ANDROID_HOME`, or through `sdk.dir` in `local.properties`, which Android Studio writes when it opens the project.

#### Android

The Android app ships with two product flavors on the `environment` dimension:

| Flavor | Application ID | Label |
|---|---|---|
| `Dev` | `eu.europa.ec.euidi.verifier.dev` | `(Dev) EUDI Verifier` |
| `Public` | `eu.europa.ec.euidi.verifier` | `EUDI Verifier` |

Common Gradle commands (use `gradlew.bat` on Windows):

```bash
# Build a debug APK with the Dev flavor
./gradlew :androidVerifierApp:assembleDevDebug

# Build a release APK with the Public flavor (requires signing config, see below)
./gradlew :androidVerifierApp:assemblePublicRelease

# Run checks on the shared KMP module
./gradlew :verifierApp:check
```

Release builds are signed with a keystore named `sign` at the repository root. **This keystore is not committed to the repository**, so a fresh clone won't have one — create your own (or change `storeFile` in [androidVerifierApp/build.gradle.kts](androidVerifierApp/build.gradle.kts)) before assembling a release. The same password is used for both the keystore and the key.

Provide the credentials either via `local.properties`:

```properties
androidKeyAlias=<your-alias>
androidKeyPassword=<your-password>
```

…or via environment variables `ANDROID_KEY_ALIAS` and `ANDROID_KEY_PASSWORD`.

#### iOS

Open the Xcode project and build / run from there:

```bash
open iosVerifierApp/iosVerifierApp.xcodeproj
```

Xcode will trigger the KMP framework build for the shared `verifierApp` module on first launch. As noted above, the iOS target currently renders the UI but does not yet perform proximity verification.

#### App version

The version is a placeholder (`yyyy.mm.v`) until you set it:

- **Android** — `VERSION_NAME` in [version.properties](version.properties); `versionCode` is fixed at `1` in [androidVerifierApp/build.gradle.kts](androidVerifierApp/build.gradle.kts).
- **iOS** — `MARKETING_VERSION` (and `CURRENT_PROJECT_VERSION`) in the Xcode project.

### Proximity flow

The verification flow involves both apps: the user holding the **EUDI Wallet** initiates a presentation, and the **EUDI Verifier** reads it. The steps below assume you already have an [EUDI Wallet](https://github.com/eu-digital-identity-wallet) installed and set up alongside this Verifier app.

#### On the EUDI Wallet app

1. Log in to the EUDI Wallet app.
2. You will be on the "Home" tab of the "Dashboard" screen.
3. Tap the "Authenticate" button on the first informative card. A modal with two options will appear.
4. Select "In person".
5. You will be prompted to enable Bluetooth (if it is not already enabled) and grant the necessary permissions for the app to use it (if you have not already done so). The Wallet will then present a QR code.

#### On the EUDI Verifier app

6. Select the document (e.g., PID, MDL, etc.) you want to request from the EUDI Wallet app.
7. Scan the QR code presented by the Wallet and grant the permissions that the app asks for. A QR code serves one transfer, so if the transfer fails, show a new one before you try again.

#### Back on the EUDI Wallet app

8. The "Request" screen will load. Here, you can select or deselect which attributes to share with the EUDI Verifier app. You must choose at least one attribute to proceed.
9. The Verifier sends no reader authentication, so the Wallet warns you that it could not verify the requester, and "Share" stays disabled until you acknowledge the warning. Acknowledge it and tap "Share".
10. Enter the PIN you set up during the initial steps.
11. Upon successful authentication, tap "Close". You will be returned to the "Home" tab of the "Dashboard" screen.

#### Back on the EUDI Verifier app

12. The EUDI Verifier app will receive the data you've chosen to share and display it to you, together with the result of its checks. The flow is now complete.

#### What the checks tell you

The app shows every document that it receives, whatever the checks say. Read their results before you rely on the data:

| Result | Meaning |
|---|---|
| Is issuer trusted? | The certificate that signed the document chains up to one of the app's [trust anchors](#trust-anchors). |
| Is data integrity intact? | The data is what the issuer signed. |
| Is device signature valid? | The document was presented by the device that it was issued to. |
| Is issuer signature valid? | The signature of the issuer is correct. On its own, this does not say who the issuer is. |
| Is document within its validity period? | The current time is between "Valid from" and "Valid until". |
| Revocation status | What the issuer's status list says. The app reads the list over the internet and accepts it only when one of its trust anchors vouches for the signature. "Not known" means that the document refers to no list, that the list could not be read or verified in time, or that it gives a status that the app does not know. The app waits up to `revocationCheckTimeout` in `ConfigProviderImpl` for each list. |

A document that you did not request is marked as such.

## Application configuration

The EUDI Verifier App uses a `ConfigProvider` ([verifierApp/src/commonMain/kotlin/eu/europa/ec/euidi/verifier/domain/config/ConfigProvider.kt](verifierApp/src/commonMain/kotlin/eu/europa/ec/euidi/verifier/domain/config/ConfigProvider.kt)) to declare which credential types and claims are supported, and which document modes (`FULL`, `CUSTOM`) are offered for each. The configuration is defined **statically, in code** — in `ConfigProviderImpl` (wired through Koin in [DomainModule.kt](verifierApp/src/commonMain/kotlin/eu/europa/ec/euidi/verifier/domain/di/DomainModule.kt)); there is no remote or runtime update path.

Configuration lives in two files — `AttestationType` (the sealed credential-type hierarchy) and `ConfigProviderImpl` (the supported-claims map and document modes). To add a credential type:

**1. Add the type to the sealed interface** ([AttestationType.kt](verifierApp/src/commonMain/kotlin/eu/europa/ec/euidi/verifier/domain/config/model/AttestationType.kt)):

```kotlin
@CommonParcelize
sealed interface AttestationType : CommonParcelable {
    // … existing Pid, Mdl, EmployeeId, Other …

    data object YourDocument : AttestationType {
        override val namespace: String get() = "your_namespace"
        override val docType: String get() = "your_doctype"
    }
}
```

**2. Add a branch for the type** to `getDocumentModes()` in `ConfigProviderImpl` and to `getDisplayName()` in the `AttestationType` companion object; the project won't compile without them. Add one to `getAttestationTypeFromDocType()` in the same companion object too. The compiler does not ask for that one, and without it a received document of this type is treated as a type that the app does not know:

```kotlin
override fun getDocumentModes(attestationType: AttestationType): List<DocumentMode> =
    when (attestationType) {
        // … existing branches …
        AttestationType.YourDocument -> listOf(DocumentMode.FULL, DocumentMode.CUSTOM)
    }
```

**3. Declare the claims** in the `supportedDocuments` map in `ConfigProviderImpl`:

```kotlin
override val supportedDocuments = SupportedDocuments(
    mapOf(
        // … existing entries …
        AttestationType.YourDocument to listOf(
            ClaimItem("your_claim_1"),
            ClaimItem("your_claim_2"),
        ),
    )
)
```

**4. Add display labels** to [strings.xml](verifierApp/src/commonMain/composeResources/values/strings.xml) so the UI shows readable names instead of raw keys:

- the type name as `document_type_*` (used by `getDisplayName()`);
- one entry per claim, keyed `<type>_<claim>` — the type's display name lowercased with spaces replaced by `_` (e.g. `pid_family_name`, `employee_id_country_code`). `UiTransformer.getClaimTranslation()` resolves this key and falls back to the raw claim label when it is missing.

Document modes themselves (`FULL`, `CUSTOM`) are defined in [DocumentMode.kt](verifierApp/src/commonMain/kotlin/eu/europa/ec/euidi/verifier/domain/config/model/DocumentMode.kt), with their names as `document_mode_*` in the same `strings.xml`; `getDocumentModes()` only chooses which a type offers.

### Trust anchors

The EUDI Verifier App validates documents against trusted certificate authorities. The repository ships with PEM-encoded PID issuer trust anchors for **CZ, EE, EU, LU, NL, PT, and UT** under [verifierApp/src/commonMain/composeResources/files/certs](verifierApp/src/commonMain/composeResources/files/certs).

- To configure your own trust anchors, place PEM-encoded certificate files under:
    ```
    verifierApp/src/commonMain/composeResources/files/certs
    ```

- Then update `getCertificates()` to load them:
    ```kotlin
    override suspend fun getCertificates(): List<String> = listOf(
        Res.readBytes("files/certs/your_trust_anchor.pem").decodeToString()
    )
    ```

### Screen protection

`shouldPreventScreenCapture` in `ConfigProviderImpl` keeps the app out of screenshots, screen recordings and the recent-apps preview on Android (`FLAG_SECURE`). The default is `false`, so that testers can take screenshots; turn it on in a production build, because the app shows the data of the documents that it receives:

```kotlin
override val shouldPreventScreenCapture: Boolean = true
```

It covers every screen and dialog, in every flavor. It has no effect on iOS, where the app receives no documents yet.

## Theming and branding

The UI lives entirely in the shared `verifierApp` module and is themed centrally: every screen is wrapped once in a Material 3 `MaterialTheme`, so editing the colors and fonts re-skins the whole app. Light/dark follows the system setting (no dynamic color), so your brand palette is always applied. A full rebrand is a small, well-contained change — the table below lists each surface and where to change it.

| To change | Where |
|---|---|
| Colors (light & dark palettes) | [Color.kt](verifierApp/src/commonMain/kotlin/eu/europa/ec/euidi/verifier/presentation/theme/Color.kt) |
| Fonts & type scale | [Type.kt](verifierApp/src/commonMain/kotlin/eu/europa/ec/euidi/verifier/presentation/theme/Type.kt) + [composeResources/font/](verifierApp/src/commonMain/composeResources/font) |
| In-app logos & icons | [composeResources/drawable/](verifierApp/src/commonMain/composeResources/drawable) (`ic_logo_*.xml`), registered in [AppIcons.kt](verifierApp/src/commonMain/kotlin/eu/europa/ec/euidi/verifier/presentation/component/AppIcons.kt) |
| Spacing / size tokens | [Constants.kt](verifierApp/src/commonMain/kotlin/eu/europa/ec/euidi/verifier/presentation/component/utils/Constants.kt) |
| Android launcher icon | [mipmap-anydpi/](androidVerifierApp/src/main/res/mipmap-anydpi/ic_launcher.xml), [ic_launcher_foreground.xml](androidVerifierApp/src/main/res/drawable/ic_launcher_foreground.xml), [ic_launcher_monochrome.xml](androidVerifierApp/src/main/res/drawable/ic_launcher_monochrome.xml) (the themed icon), [ic_launcher_background.xml](androidVerifierApp/src/main/res/values/ic_launcher_background.xml) |
| iOS launcher icon / accent color | [AppIcon.appiconset](iosVerifierApp/iosVerifierApp/Resources/Assets.xcassets/AppIcon.appiconset/appIcon.png), [AccentColor.colorset](iosVerifierApp/iosVerifierApp/Resources/Assets.xcassets/AccentColor.colorset/Contents.json) |
| App name / label | [androidVerifierApp/build.gradle.kts](androidVerifierApp/build.gradle.kts) (`appLabel` per flavor); iOS `PRODUCT_NAME` in the Xcode project |
| In-app titles & text | [strings.xml](verifierApp/src/commonMain/composeResources/values/strings.xml) |
| Application / bundle id | [androidVerifierApp/build.gradle.kts](androidVerifierApp/build.gradle.kts) (`applicationId`); iOS bundle id in Xcode **Signing & Capabilities** |

## Disclaimer

The released software is an initial development release version: 
-  The initial development release is an early endeavor reflecting the efforts of a short time-boxed period, and by no means can it be considered the final product.  
-  The initial development release may be changed substantially over time and might introduce new features, but also may change or remove existing ones, potentially breaking compatibility with your existing code.
-  The initial development release is limited in functional scope.
-  The initial development release may contain errors or design flaws and other problems that could cause system or other failures and data loss.
-  The initial development release has reduced security, privacy, availability, and reliability standards relative to future releases. This could make the software slower, less reliable, or more vulnerable to attacks than mature software.
-  The initial development release is not yet comprehensively documented. 
-  Users of the software must perform sufficient engineering and additional testing to properly evaluate their application and determine whether any of the open-sourced components are suitable for use in that application.
-  We strongly recommend not putting this version of the software into production use.
-  Only the latest version of the software will be supported

## How to contribute

We welcome contributions to this project. To ensure that the process is smooth for everyone
involved, follow the guidelines found in [CONTRIBUTING.md](CONTRIBUTING.md).

## License

### License details

Copyright (c) 2026 European Commission

Licensed under the EUPL, Version 1.2 or - as soon they will be approved by the European
Commission - subsequent versions of the EUPL (the "Licence"); You may not use this work
except in compliance with the Licence.

You may obtain a copy of the Licence at:
https://joinup.ec.europa.eu/software/page/eupl

Unless required by applicable law or agreed to in writing, software distributed under 
the Licence is distributed on an "AS IS" basis, WITHOUT WARRANTIES OR CONDITIONS OF 
ANY KIND, either express or implied. See the Licence for the specific language 
governing permissions and limitations under the Licence.
