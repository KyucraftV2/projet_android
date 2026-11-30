package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.ui

import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.data.model.CharacterSet
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.QuizQuestionType
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.QuizSettings
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.BattleRole
import kotlinx.serialization.Serializable

/**
 * Les écrans de l'application, utilisés comme destinations de navigation.
 *
 * On passe par les routes *type-safe* de Navigation Compose : une destination
 * est un objet sérialisable plutôt qu'une chaîne `"home"`. Le compilateur
 * vérifie ainsi qu'on ne navigue pas vers un écran inexistant, et les
 * paramètres d'un écran (les réglages d'un quiz, à venir) voyagent en typé.
 */
sealed interface Destination {

    /** L'accueil : le grade de l'utilisateur et l'accès aux autres écrans. */
    @Serializable
    data object Home : Destination

    /** L'écran d'apprentissage du TP 1 : les caractères un par un. */
    @Serializable
    data object Learn : Destination

    /** Le choix des paramètres avant de lancer un quiz. */
    @Serializable
    data object QuizSetup : Destination

    /**
     * Un quiz en cours, dont les réglages voyagent dans la route.
     *
     * Les paramètres sont étalés en champs simples plutôt que de transporter un
     * [QuizSettings] : Navigation Compose sait sérialiser les énumérations et
     * les booléens sans type de navigation sur mesure. Avantage sur un état
     * partagé entre les deux écrans, les réglages survivent à la mort du
     * processus : Android peut tuer l'application pendant un quiz, l'utilisateur
     * la retrouve sur le même quiz.
     */
    @Serializable
    data class Quiz(
        val characterSet: CharacterSet,
        val questionType: QuizQuestionType,
        val grade: Int,
        val hintsEnabled: Boolean,
        val speechEnabled: Boolean,
    ) : Destination {

        /** Les réglages reconstruits depuis la route. */
        fun toSettings(): QuizSettings = QuizSettings(
            characterSet = characterSet,
            questionType = questionType,
            grade = grade,
            hintsEnabled = hintsEnabled,
            speechEnabled = speechEnabled,
        )

        companion object {

            /** La route menant au quiz décrit par [settings]. */
            fun of(settings: QuizSettings) = Quiz(
                characterSet = settings.characterSet,
                questionType = settings.questionType,
                grade = settings.effectiveGrade,
                hintsEnabled = settings.hintsEnabled,
                speechEnabled = settings.speechEnabled,
            )
        }
    }

    /** Le choix des paramètres avant de lancer une battle à deux joueurs. */
    @Serializable
    data object BattleSetup : Destination

    /**
     * Une battle en cours, dont les réglages voyagent dans la route comme ceux
     * d'un [Quiz].
     *
     * La vocalisation n'en fait pas partie : avec deux joueurs qui avancent à
     * leur rythme, deux voix se chevaucheraient. [toSettings] la désactive, ce
     * qui suffit pour que le générateur ne produise aucun texte à prononcer.
     */
    @Serializable
    data class Battle(
        val characterSet: CharacterSet,
        val questionType: QuizQuestionType,
        val grade: Int,
        val hintsEnabled: Boolean,
    ) : Destination {

        /** Les réglages reconstruits depuis la route, sans vocalisation. */
        fun toSettings(): QuizSettings = QuizSettings(
            characterSet = characterSet,
            questionType = questionType,
            grade = grade,
            hintsEnabled = hintsEnabled,
            speechEnabled = false,
        )

        companion object {

            /** La route menant à la battle décrite par [settings]. */
            fun of(settings: QuizSettings) = Battle(
                characterSet = settings.characterSet,
                questionType = settings.questionType,
                grade = settings.effectiveGrade,
                hintsEnabled = settings.hintsEnabled,
            )
        }
    }

    /** Le lobby de la battle en remote : rooms ouvertes, création d'une room. */
    @Serializable
    data object RemoteLobby : Destination

    /**
     * Une battle en remote : la room, le rôle et l'identité du joueur voyagent
     * dans la route, comme les réglages d'un [Quiz].
     *
     * @param user l'identifiant du joueur dans la room (pseudo et suffixe).
     * @param selfGrade le niveau de l'utilisateur, annoncé à l'adversaire.
     * @param grade le niveau de la partie, que seul le host utilise.
     * @param questionType le sens des questions, que seul le host utilise ; un
     *   des deux types de [fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.RemoteQuiz].
     */
    @Serializable
    data class RemoteBattle(
        val role: BattleRole,
        val room: String,
        val user: String,
        val selfGrade: Int,
        val grade: Int,
        val questionType: QuizQuestionType,
    ) : Destination

    /** La progression du grade de l'utilisateur. */
    @Serializable
    data object Progress : Destination
}
