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

package eu.europa.ec.euidi.verifier.presentation.architecture

import eu.europa.ec.euidi.verifier.presentation.MviViewModelTest
import kotlin.test.Test
import kotlin.test.assertEquals

class MviViewModelRunOncePerInstanceTest : MviViewModelTest() {

    private data object TestEvent : UiEvent
    private data object TestState : UiState
    private data object TestEffect : UiEffect

    private class TestViewModel : MviViewModel<TestEvent, TestState, TestEffect>() {
        override fun createInitialState(): TestState = TestState
        override fun handleEvent(event: TestEvent) = Unit
    }

    @Test
    fun `Given a view model When a block is run several times Then it runs once`() {
        // Given
        val viewModel = TestViewModel()
        var runs = 0

        // When
        repeat(5) { viewModel.runOncePerInstance { runs++ } }

        // Then
        assertEquals(1, runs)
    }

    /**
     * Android restores a screen with a new view model after the process has ended.
     */
    @Test
    fun `Given a block that has run When a new view model runs it Then it runs again`() {
        // Given
        var runs = 0
        TestViewModel().runOncePerInstance { runs++ }

        // When
        TestViewModel().runOncePerInstance { runs++ }

        // Then
        assertEquals(2, runs)
    }
}
