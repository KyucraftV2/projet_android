package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote

import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.data.model.CharacterSet
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.Quiz
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.QuizQuestionType
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.QuizSettings

/**
 * Ce que la battle en remote peut demander.
 *
 * Le protocole ne connaît que deux sortes de questions, **kanji → mot** et
 * **mot → kanji** : les kana et les lectures n'y ont pas de place. La battle en
 * remote se limite donc aux kanji et à ces deux sens du quiz.
 *
 * Les mots sont ceux de l'application : les significations anglaises du jeu de
 * données. L'exemple du document de protocole est en français, mais la langue
 * commune est un point ouvert de la section 8 ; nous gardons celle du reste de
 * l'application plutôt que de traduire 2 136 kanji.
 */
object RemoteQuiz {

    /** Les deux sens de question que le protocole sait porter. */
    val questionTypes: List<QuizQuestionType> = listOf(
        QuizQuestionType.CHARACTER_TO_MEANING,
        QuizQuestionType.MEANING_TO_CHARACTER,
    )

    /** Les réglages d'une battle en remote : des kanji, sans aide ni vocalisation. */
    fun settings(questionType: QuizQuestionType, grade: Int): QuizSettings {
        require(questionType in questionTypes) {
            "Le protocole ne porte pas les questions de type $questionType."
        }
        return QuizSettings(
            characterSet = CharacterSet.KANJI,
            questionType = questionType,
            grade = grade,
            hintsEnabled = false,
            speechEnabled = false,
        )
    }

    /**
     * Les questions de [quiz] telles que le host les enverra, avec leur bonne
     * réponse qu'il garde pour lui.
     *
     * L'énoncé est le texte de la question et les réponses sont les choix du
     * quiz, dans le même ordre : le client les affiche tels quels.
     */
    fun hostQuestions(quiz: Quiz): List<HostQuestion> {
        val type = quiz.settings.questionType
        require(quiz.settings.characterSet == CharacterSet.KANJI && type in questionTypes) {
            "Seules les questions kanji → mot et mot → kanji passent par le protocole."
        }
        val kind = when (type) {
            QuizQuestionType.CHARACTER_TO_MEANING -> RemoteQuestionKind.KANJI
            else -> RemoteQuestionKind.WORD
        }
        return quiz.questions.map { question ->
            HostQuestion(
                question = RemoteQuestion(
                    kind = kind,
                    answers = question.choices,
                    enonce = question.prompt,
                ),
                correctAnswer = question.correctAnswer,
            )
        }
    }
}

/**
 * L'identifiant d'un joueur dans une room : son pseudo suivi d'un suffixe
 * aléatoire (`Killian-4f2a`).
 *
 * Le suffixe évite le piège de deux joueurs qui choisissent le même pseudo :
 * les machines d'état ignorent les messages qui portent leur propre
 * identifiant, et la partie resterait bloquée sans que personne comprenne
 * pourquoi.
 */
object PlayerId {

    private const val MAX_PSEUDO_LENGTH = 20
    private val suffix = Regex("-[0-9a-f]{4}$")

    /** Le pseudo nettoyé (espaces superflus retirés, tronqué), `null` s'il est vide. */
    fun cleanPseudo(raw: String): String? =
        raw.trim().replace(Regex("\\s+"), " ").take(MAX_PSEUDO_LENGTH).trim().takeIf { it.isNotEmpty() }

    /** L'identifiant de [pseudo], ou `null` si le pseudo est vide. */
    fun of(pseudo: String, random: kotlin.random.Random = kotlin.random.Random.Default): String? {
        val clean = cleanPseudo(pseudo) ?: return null
        return "$clean-${random.nextInt(0x10000).toString(16).padStart(4, '0')}"
    }

    /**
     * Le nom à afficher pour [id] : sans le suffixe s'il en porte un, tel quel
     * pour un identifiant venu d'une autre application.
     */
    fun displayName(id: String): String = id.replace(suffix, "").ifBlank { id }
}
