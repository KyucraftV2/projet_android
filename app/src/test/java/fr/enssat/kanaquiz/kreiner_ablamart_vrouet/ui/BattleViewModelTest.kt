package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.ui

import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.data.JapaneseData
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.data.JapaneseDataSource
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.BattleOutcome
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.BattlePlayer
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.BattlePlayer.BOTTOM
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.BattlePlayer.TOP
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.Quiz
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.QuizSettings
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.TestJapaneseData
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import kotlin.random.Random

/** Vérifie le déroulement d'une battle, du tirage au vainqueur. */
@OptIn(ExperimentalCoroutinesApi::class)
class BattleViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private class FakeDataSource(
        private val data: JapaneseData? = null,
        private val failure: Exception? = null,
    ) : JapaneseDataSource {
        override suspend fun load(): JapaneseData = failure?.let { throw it } ?: data!!
    }

    private fun viewModel(
        source: JapaneseDataSource = FakeDataSource(TestJapaneseData.real),
    ) = BattleViewModel(QuizSettings(), source, Random(1234))

    /** Fait répondre le joueur à toutes ses questions, toutes justes ou toutes fausses. */
    private fun BattleViewModel.playAll(player: BattlePlayer, correct: Boolean) {
        repeat(Quiz.QUESTION_COUNT) {
            val question = uiState.value.questionOf(player)!!
            val index = if (correct) question.correctIndex
            else (question.correctIndex + 1) % question.choices.size
            answer(player, index)
        }
    }

    @Test
    fun `la battle est tiree une fois les donnees chargees`() = runTest {
        val vm = viewModel()
        assertTrue(vm.uiState.value.isLoading)

        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertEquals(Quiz.QUESTION_COUNT, state.battle?.quiz?.size)
        assertFalse(state.isFinished)
        assertNull(state.outcome)
    }

    @Test
    fun `les deux joueurs recoivent la meme question`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(vm.uiState.value.questionOf(BOTTOM), vm.uiState.value.questionOf(TOP))
    }

    @Test
    fun `un joueur qui repond avance sans toucher a son adversaire`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        val premiere = vm.uiState.value.questionOf(BOTTOM)!!

        vm.answer(TOP, premiere.correctIndex)

        val state = vm.uiState.value
        assertNotEquals(premiere, state.questionOf(TOP))
        assertEquals(premiere, state.questionOf(BOTTOM))
        assertEquals(1, state.battle!!.scoreOf(TOP))
        assertEquals(0, state.battle.scoreOf(BOTTOM))
    }

    @Test
    fun `la battle designe le vainqueur quand les deux ont fini`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.playAll(BOTTOM, correct = true)
        assertFalse(vm.uiState.value.isFinished)
        assertNull(vm.uiState.value.outcome)
        assertNull(vm.uiState.value.questionOf(BOTTOM))

        vm.playAll(TOP, correct = false)

        assertTrue(vm.uiState.value.isFinished)
        assertEquals(BattleOutcome.Win(BOTTOM), vm.uiState.value.outcome)
    }

    @Test
    fun `deux series identiques donnent une egalite`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.playAll(BOTTOM, correct = true)
        vm.playAll(TOP, correct = true)

        assertEquals(BattleOutcome.Draw, vm.uiState.value.outcome)
    }

    @Test
    fun `repondre avant la fin du tirage est ignore`() = runTest {
        val vm = viewModel()

        vm.answer(BOTTOM, 0)
        advanceUntilIdle()

        assertEquals(0, vm.uiState.value.battle!!.sessionOf(BOTTOM).answeredCount)
    }

    @Test
    fun `la revanche tire un quiz neuf et remet les scores a zero`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        val ancien = vm.uiState.value.battle!!.quiz
        vm.playAll(BOTTOM, correct = true)
        vm.playAll(TOP, correct = true)

        vm.restart()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.isFinished)
        assertEquals(0, state.battle!!.sessionOf(BOTTOM).answeredCount)
        assertEquals(0, state.battle.sessionOf(TOP).answeredCount)
        assertNotEquals(ancien, state.battle.quiz)
    }

    @Test
    fun `un echec de chargement est signale sans battle`() = runTest {
        val vm = viewModel(FakeDataSource(failure = IOException("disque illisible")))

        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertEquals("disque illisible", state.errorMessage)
        assertNull(state.battle)
    }
}
