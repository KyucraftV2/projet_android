package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz

import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.data.model.Kana
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.data.model.KanaType
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.BattlePlayer.BOTTOM
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.BattlePlayer.TOP
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Vérifie le déroulement d'une battle entre deux joueurs.
 *
 * Le quiz est écrit à la main, comme dans [QuizSessionTest] : la bonne réponse
 * est toujours en position 0, la position 1 est toujours fausse.
 */
class BattleSessionTest {

    private val quiz = Quiz(
        settings = QuizSettings(),
        questions = listOf("a", "i", "u").map { romaji ->
            QuizQuestion(
                character = Kana(
                    character = romaji,
                    romaji = romaji,
                    type = KanaType.HIRAGANA,
                    section = "hiragana_alphabet",
                    group = "voyelles",
                ),
                type = QuizQuestionType.CHARACTER_TO_ROMAJI,
                prompt = romaji,
                hint = null,
                promptSpeech = null,
                choices = listOf(romaji, "x", "y", "z"),
                correctIndex = 0,
            )
        },
    )

    private val battle = BattleSession(quiz)

    /** Fait répondre [player] à toutes les questions, juste ou faux selon [correct]. */
    private fun BattleSession.play(player: BattlePlayer, vararg correct: Boolean): BattleSession =
        correct.fold(this) { state, isCorrect -> state.answer(player, if (isCorrect) 0 else 1) }

    @Test
    fun `une battle neuve pose les memes questions aux deux joueurs`() {
        assertEquals(quiz.questions.first(), battle.sessionOf(BOTTOM).current)
        assertEquals(quiz.questions.first(), battle.sessionOf(TOP).current)
        assertEquals(0, battle.scoreOf(BOTTOM))
        assertEquals(0, battle.scoreOf(TOP))
        assertFalse(battle.isFinished)
        assertNull(battle.outcome)
    }

    @Test
    fun `un joueur qui repond n'avance pas son adversaire`() {
        val next = battle.answer(BOTTOM, 0)

        assertEquals(1, next.sessionOf(BOTTOM).answeredCount)
        assertEquals(1, next.scoreOf(BOTTOM))
        assertEquals(0, next.sessionOf(TOP).answeredCount)
        assertEquals(quiz.questions.first(), next.sessionOf(TOP).current)
    }

    @Test
    fun `chaque joueur est corrige sur ses propres reponses`() {
        val next = battle.answer(BOTTOM, 0).answer(TOP, 1)

        assertEquals(listOf(AnswerState.CORRECT), next.sessionOf(BOTTOM).results.take(1))
        assertEquals(listOf(AnswerState.INCORRECT), next.sessionOf(TOP).results.take(1))
    }

    @Test
    fun `un joueur peut finir avant l'autre sans terminer la battle`() {
        val next = battle.play(BOTTOM, true, true, true)

        assertTrue(next.hasFinished(BOTTOM))
        assertFalse(next.hasFinished(TOP))
        assertFalse(next.isFinished)
        assertNull(next.outcome)
    }

    @Test
    fun `le vainqueur n'est connu qu'une fois les deux series terminees`() {
        // Le joueur du bas a 3/3 mais l'autre n'a pas fini : on ne déclare
        // rien avant la fin des deux séries.
        val partial = battle.play(BOTTOM, true, true, true).play(TOP, false)

        assertNull(partial.outcome)
    }

    @Test
    fun `le joueur du bas gagne avec plus de bonnes reponses`() {
        val finished = battle
            .play(BOTTOM, true, true, false)
            .play(TOP, true, false, false)

        assertTrue(finished.isFinished)
        assertEquals(BattleOutcome.Win(BOTTOM), finished.outcome)
        assertEquals(2, finished.scoreOf(BOTTOM))
        assertEquals(1, finished.scoreOf(TOP))
    }

    @Test
    fun `le joueur du haut gagne avec plus de bonnes reponses`() {
        val finished = battle
            .play(BOTTOM, false, false, true)
            .play(TOP, true, true, true)

        assertEquals(BattleOutcome.Win(TOP), finished.outcome)
    }

    @Test
    fun `le meme nombre de bonnes reponses donne une egalite`() {
        // Les bonnes réponses ne tombent pas aux mêmes questions : seul le
        // total compte.
        val finished = battle
            .play(BOTTOM, true, false, true)
            .play(TOP, false, true, true)

        assertEquals(BattleOutcome.Draw, finished.outcome)
    }

    @Test
    fun `l'ordre dans lequel les joueurs repondent ne change pas l'issue`() {
        val bottomFirst = battle.play(BOTTOM, true, true, false).play(TOP, true, false, false)
        val interleaved = (0..2).fold(battle) { state, index ->
            state
                .answer(TOP, if (index == 0) 0 else 1)
                .answer(BOTTOM, if (index < 2) 0 else 1)
        }

        assertEquals(bottomFirst.outcome, interleaved.outcome)
    }

    @Test
    fun `l'etat de l'adversaire est conserve tel quel quand un joueur repond`() {
        val next = battle.answer(TOP, 0)

        assertSame(battle.sessionOf(BOTTOM), next.sessionOf(BOTTOM))
    }

    @Test
    fun `une reponse hors des choix proposes est ignoree`() {
        assertEquals(battle, battle.answer(BOTTOM, 9))
        assertEquals(battle, battle.answer(TOP, -1))
    }

    @Test
    fun `repondre apres la fin de sa serie est sans effet`() {
        val finished = battle.play(BOTTOM, true, true, true)

        assertEquals(finished, finished.answer(BOTTOM, 0))
    }

    @Test
    fun `chaque joueur a pour adversaire l'autre`() {
        assertEquals(TOP, BOTTOM.opponent)
        assertEquals(BOTTOM, TOP.opponent)
    }
}
