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

package eu.europa.ec.euidi.verifier.presentation.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals

class ColorTest {

    @Test
    fun `Given the light theme When its colors are read Then none is transparent`() {
        // Given
        val colorScheme = lightColors

        // When
        val transparentColors = colorScheme.namesOfTransparentColors()

        // Then
        assertEquals(emptyList(), transparentColors)
    }

    @Test
    fun `Given the dark theme When its colors are read Then none is transparent`() {
        // Given
        val colorScheme = darkColors

        // When
        val transparentColors = colorScheme.namesOfTransparentColors()

        // Then
        assertEquals(emptyList(), transparentColors)
    }

    /**
     * The colors that are not fully opaque, for example because a digit is missing in their value.
     */
    private fun ColorScheme.namesOfTransparentColors(): List<String> =
        toNamedColors().filter { (_, color) -> color.alpha < 1f }.map { (name, _) -> name }

    private fun ColorScheme.toNamedColors(): List<Pair<String, Color>> = listOf(
        "primary" to primary,
        "onPrimary" to onPrimary,
        "primaryContainer" to primaryContainer,
        "onPrimaryContainer" to onPrimaryContainer,
        "secondary" to secondary,
        "onSecondary" to onSecondary,
        "secondaryContainer" to secondaryContainer,
        "onSecondaryContainer" to onSecondaryContainer,
        "tertiary" to tertiary,
        "onTertiary" to onTertiary,
        "tertiaryContainer" to tertiaryContainer,
        "onTertiaryContainer" to onTertiaryContainer,
        "error" to error,
        "errorContainer" to errorContainer,
        "onError" to onError,
        "onErrorContainer" to onErrorContainer,
        "background" to background,
        "onBackground" to onBackground,
        "surface" to surface,
        "onSurface" to onSurface,
        "surfaceVariant" to surfaceVariant,
        "onSurfaceVariant" to onSurfaceVariant,
        "outline" to outline,
        "inverseOnSurface" to inverseOnSurface,
        "inverseSurface" to inverseSurface,
        "inversePrimary" to inversePrimary,
        "surfaceTint" to surfaceTint,
        "outlineVariant" to outlineVariant,
        "scrim" to scrim,
        "surfaceBright" to surfaceBright,
        "surfaceDim" to surfaceDim,
        "surfaceContainer" to surfaceContainer,
        "surfaceContainerHigh" to surfaceContainerHigh,
        "surfaceContainerHighest" to surfaceContainerHighest,
        "surfaceContainerLow" to surfaceContainerLow,
        "surfaceContainerLowest" to surfaceContainerLowest,
    )
}
