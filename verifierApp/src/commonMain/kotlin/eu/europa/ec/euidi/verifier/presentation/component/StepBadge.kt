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

package eu.europa.ec.euidi.verifier.presentation.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.europa.ec.euidi.verifier.presentation.component.preview.PreviewTheme
import eu.europa.ec.euidi.verifier.presentation.component.preview.ThemeModePreviews
import eu.europa.ec.euidi.verifier.presentation.component.utils.ALPHA_DISABLED
import eu.europa.ec.euidi.verifier.presentation.component.utils.ICON_SIZE_32
import eu.europa.ec.euidi.verifier.presentation.component.utils.SPACING_SMALL
import eu.europa.ec.euidi.verifier.presentation.component.wrap.WrapIcon

/**
 * The number of a step and how far the user is with it.
 *
 * @property number The position of the step, starting from 1.
 * @property status Whether the step is done, is the one to do now, or comes later.
 */
internal data class StepBadgeDataUi(
    val number: Int,
    val status: StepStatusUi,
)

internal enum class StepStatusUi {
    DONE, CURRENT, UPCOMING,
}

/**
 * A round badge with the number of a step. A step that is done shows a check instead.
 *
 * @param stepBadgeData The number of the step and its status.
 * @param modifier The [Modifier] of the badge. It sets the size.
 */
@Composable
internal fun StepBadge(
    stepBadgeData: StepBadgeDataUi,
    modifier: Modifier = Modifier,
) {
    val containerColor = when (stepBadgeData.status) {
        StepStatusUi.DONE, StepStatusUi.CURRENT -> MaterialTheme.colorScheme.primary
        StepStatusUi.UPCOMING -> MaterialTheme.colorScheme.primary.copy(alpha = ALPHA_DISABLED)
    }
    val contentColor = when (stepBadgeData.status) {
        StepStatusUi.DONE, StepStatusUi.CURRENT -> MaterialTheme.colorScheme.onPrimary
        StepStatusUi.UPCOMING -> MaterialTheme.colorScheme.onSurface
    }

    Box(
        modifier = modifier.background(color = containerColor, shape = CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        when (stepBadgeData.status) {
            StepStatusUi.DONE -> WrapIcon(
                iconData = AppIcons.Check,
                customTint = contentColor,
            )

            StepStatusUi.CURRENT, StepStatusUi.UPCOMING -> Text(
                text = stepBadgeData.number.toString(),
                color = contentColor,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@ThemeModePreviews
@Composable
private fun StepBadgePreview() {
    PreviewTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(SPACING_SMALL.dp)) {
            StepStatusUi.entries.forEachIndexed { index, status ->
                StepBadge(
                    stepBadgeData = StepBadgeDataUi(number = index + 1, status = status),
                    modifier = Modifier.size(ICON_SIZE_32.dp),
                )
            }
        }
    }
}
