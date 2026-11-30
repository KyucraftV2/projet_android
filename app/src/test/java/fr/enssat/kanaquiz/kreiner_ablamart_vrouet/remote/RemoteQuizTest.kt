package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote

import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.data.model.CharacterSet
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.QuizGenerator
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.QuizQuestionType
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.QuizSettings
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.TestJapaneseData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Vérifie la conversion des quiz en questions du protocole, et les identifiants de joueur. */
class RemoteQuizTest {

    private val generator = QuizGenerator(TestJapaneseData.real)

    private fun quiz(type: QuizQuestionType, grade: Int = 3) =
        generator.generate(RemoteQuiz.settings(type, grade), Random(5))

    // ---------- Conversion ----------

    @Test
    fun `kanji vers sens donne des questions de nature kanji`() {
        val quiz = quiz(QuizQuestionType.CHARACTER_TO_MEANING)

        val questions = RemoteQuiz.hostQuestions(quiz)

        assertEquals(quiz.size, questions.size)
        questions.forEachIndexed { index, question ->
            val source = quiz.questions[index]
            assertEquals(RemoteQuestionKind.KANJI, question.question.kind)
            // L'énoncé est le kanji, les réponses sont les significations.
            assertEquals(source.prompt, question.question.enonce)
            assertEquals(source.choices, question.question.answers)
            assertEquals(source.correctAnswer, question.correctAnswer)
        }
    }

    @Test
    fun `sens vers kanji donne des questions de nature word`() {
        val quiz = quiz(QuizQuestionType.MEANING_TO_CHARACTER)

        val questions = RemoteQuiz.hostQuestions(quiz)

        questions.forEachIndexed { index, question ->
            assertEquals(RemoteQuestionKind.WORD, question.question.kind)
            assertEquals(quiz.questions[index].prompt, question.question.enonce)
            // Les réponses sont des kanji.
            assertTrue(question.question.answers.all { it.length >= 1 })
        }
    }

    @Test
    fun `la bonne reponse fait toujours partie des choix envoyes`() {
        RemoteQuiz.questionTypes.forEach { type ->
            RemoteQuiz.hostQuestions(quiz(type)).forEach {
                assertTrue(it.correctAnswer in it.question.answers)
            }
        }
    }

    @Test
    fun `les quatre choix sont tous differents`() {
        RemoteQuiz.hostQuestions(quiz(QuizQuestionType.CHARACTER_TO_MEANING)).forEach {
            assertEquals(it.question.answers.size, it.question.answers.toSet().size)
        }
    }

    @Test
    fun `les questions des kana ne passent pas par le protocole`() {
        val kana = generator.generate(QuizSettings(), Random(1))

        val erreur = runCatching { RemoteQuiz.hostQuestions(kana) }.exceptionOrNull()

        assertTrue(erreur is IllegalArgumentException)
    }

    @Test
    fun `les lectures de kanji ne passent pas par le protocole`() {
        val lectures = generator.generate(
            QuizSettings(
                characterSet = CharacterSet.KANJI,
                questionType = QuizQuestionType.CHARACTER_TO_READING,
                grade = 3,
            ),
            Random(1),
        )

        val erreur = runCatching { RemoteQuiz.hostQuestions(lectures) }.exceptionOrNull()

        assertTrue(erreur is IllegalArgumentException)
    }

    @Test
    fun `les reglages d'une battle sont des kanji sans aide ni voix`() {
        val settings = RemoteQuiz.settings(QuizQuestionType.CHARACTER_TO_MEANING, grade = 4)

        assertEquals(CharacterSet.KANJI, settings.characterSet)
        assertEquals(4, settings.grade)
        assertEquals(false, settings.hintsEnabled)
        assertEquals(false, settings.speechEnabled)
        assertTrue(settings.isConsistent)
    }

    @Test
    fun `un sens hors protocole est refuse dans les reglages`() {
        val erreur = runCatching {
            RemoteQuiz.settings(QuizQuestionType.READING_TO_CHARACTER, 1)
        }.exceptionOrNull()

        assertTrue(erreur is IllegalArgumentException)
    }

    // ---------- Identifiants ----------

    @Test
    fun `l'identifiant ajoute un suffixe hexadecimal de quatre chiffres`() {
        val id = PlayerId.of("Killian", Random(1))!!

        assertTrue(id, id.matches(Regex("Killian-[0-9a-f]{4}")))
    }

    @Test
    fun `deux tirages donnent des suffixes differents`() {
        val random = Random(3)

        assertNotEquals(PlayerId.of("Killian", random), PlayerId.of("Killian", random))
    }

    @Test
    fun `le pseudo est nettoye et tronque`() {
        assertEquals("Marie Curie", PlayerId.cleanPseudo("  Marie    Curie  "))
        assertEquals(20, PlayerId.cleanPseudo("x".repeat(50))!!.length)
    }

    @Test
    fun `un pseudo vide ne donne pas d'identifiant`() {
        assertNull(PlayerId.cleanPseudo(""))
        assertNull(PlayerId.cleanPseudo("   "))
        assertNull(PlayerId.of("\t\n"))
    }

    @Test
    fun `le nom affiche retire le suffixe`() {
        assertEquals("Killian", PlayerId.displayName("Killian-4f2a"))
        assertEquals("Marie Curie", PlayerId.displayName("Marie Curie-00ff"))
    }

    @Test
    fun `un identifiant d'une autre application est affiche tel quel`() {
        assertEquals("player1", PlayerId.displayName("player1"))
        assertEquals("a-b", PlayerId.displayName("a-b"))
        assertEquals("-4f2a", PlayerId.displayName("-4f2a"))
    }
}
