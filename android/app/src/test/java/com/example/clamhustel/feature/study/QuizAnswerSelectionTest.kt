package com.example.clamhustel.feature.study

import com.example.clamhustel.feature.study.data.StudyRepository
import com.example.clamhustel.feature.study.ui.quizzes.QuizzesViewModel
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test

class QuizAnswerSelectionTest {
    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun selectingAnAnswerPublishesANewState() {
        val vm = QuizzesViewModel(mockk<StudyRepository>(relaxed = true))
        val before = vm.uiState.value

        vm.selectAnswer(0, 2)

        assertNotEquals(before, vm.uiState.value)
        assertEquals(2, vm.uiState.value.selectedAnswers[0])
    }
}
