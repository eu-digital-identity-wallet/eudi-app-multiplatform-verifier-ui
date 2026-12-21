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

import com.android.build.api.dsl.ApplicationExtension
import java.util.Properties

plugins {
    alias(libs.plugins.androidApplication)
}

val sdkVersion = project.property("sdkVersion") as String
val sdkMinorVersion = project.property("sdkMinorVersion") as String
val targetSdkVersion = project.property("targetSdkVersion") as String
val minSDKVersion = project.property("minSDKVersion") as String

configure<ApplicationExtension> {

    val version = getProperty<String>(
        "VERSION_NAME",
        "version.properties"
    ).orEmpty()

    namespace = "eu.europa.ec.euidi.verifier"
    compileSdk = Integer.parseInt(sdkVersion)
    compileSdkMinor = Integer.parseInt(sdkMinorVersion)

    defaultConfig {
        applicationId = "eu.europa.ec.euidi.verifier"
        minSdk = Integer.parseInt(minSDKVersion)
        targetSdk = Integer.parseInt(targetSdkVersion)
        versionCode = 1
        versionName = version
    }

    flavorDimensions += "environment"

    signingConfigs {
        create("release") {
            storeFile = file("${rootProject.projectDir}/sign")
            keyAlias = getProperty("androidKeyAlias") ?: System.getenv("ANDROID_KEY_ALIAS")
            keyPassword = getProperty("androidKeyPassword") ?: System.getenv("ANDROID_KEY_PASSWORD")
            storePassword =
                getProperty("androidKeyPassword") ?: System.getenv("ANDROID_KEY_PASSWORD")
            enableV2Signing = true
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            signingConfig = signingConfigs.getByName("release")
            buildConfigField("String", "BUILD_TYPE", "\"RELEASE\"")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        getByName("debug") {
            isDebuggable = true
            isMinifyEnabled = false
            buildConfigField("String", "BUILD_TYPE", "\"DEBUG\"")
        }
    }

    productFlavors {
        create("Dev") {
            dimension = "environment"
            applicationIdSuffix = ".dev"
            manifestPlaceholders["appLabel"] = "(Dev) EUDI Verifier"
        }
        create("Public") {
            dimension = "environment"
            manifestPlaceholders["appLabel"] = "EUDI Verifier"
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = true
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":verifierApp"))
    implementation(libs.material)
}

@Suppress("UNCHECKED_CAST")
fun <T> Project.getProperty(key: String, fileName: String = "local.properties"): T? {
    return try {
        val properties = Properties().apply {
            load(rootProject.file(fileName).reader())
        }
        properties[key] as? T
    } catch (_: Exception) {
        null
    }
}
