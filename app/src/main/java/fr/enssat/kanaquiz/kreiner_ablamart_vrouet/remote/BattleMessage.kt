package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * La nature d'une question du protocole (section 5 de `regleProtocole.md`).
 *
 * Convention retenue : [KANJI] veut dire que l'**énoncé** est un kanji et que
 * les réponses sont des mots ; [WORD] l'inverse. Le tableau de la séance ne
 * tranchait pas, c'est l'un des points ouverts du protocole.
 */
@Serializable
enum class RemoteQuestionKind {
    @SerialName("word")
    WORD,

    @SerialName("kanji")
    KANJI,
}

/**
 * Une question telle qu'elle voyage entre les deux joueurs.
 *
 * Elle ne porte **pas** la bonne réponse : le host la garde jusqu'à
 * `end_question`, ce qui empêche le client de la lire dans le message.
 *
 * @param enonce le nom du champ est celui du protocole, sans accent.
 */
@Serializable
data class RemoteQuestion(
    val kind: RemoteQuestionKind,
    val answers: List<String>,
    val enonce: String,
)

/**
 * Les messages applicatifs échangés pendant une battle en remote.
 *
 * Chaque classe correspond à un `kind` du protocole et ses champs sont
 * exactement ceux du `payload` : c'est ce qui permet de les sérialiser tels
 * quels. L'enveloppe commune (version, date, émetteur) est ajoutée par
 * [ProtocolCodec].
 *
 * Les rôles sont ceux du protocole : le *host* a créé la room, coordonne la
 * partie et corrige ; le *client* a rejoint la room.
 */
sealed interface BattleMessage {

    /** La valeur de `kind` dans l'enveloppe. */
    val kind: String

    /** Le client annonce son arrivée dans la room. */
    @Serializable
    data class Join(val user: String, val grade: Int) : BattleMessage {
        override val kind: String get() = KIND

        companion object {
            const val KIND = "join"
        }
    }

    /** Le host confirme l'arrivée du client et se présente à son tour. */
    @Serializable
    data class JoinAck(val user: String, val grade: Int) : BattleMessage {
        override val kind: String get() = KIND

        companion object {
            const val KIND = "joinACK"
        }
    }

    /** Un joueur est prêt à commencer. Pas de données. */
    @Serializable
    data object Ready : BattleMessage {
        override val kind: String get() = "ready"
        const val KIND = "ready"
    }

    /** Le host lance la partie et en fixe les paramètres. */
    @Serializable
    data class StartGame(val amount: Int, val grade: Int) : BattleMessage {
        override val kind: String get() = KIND

        companion object {
            const val KIND = "start_game"
        }
    }

    /**
     * Le host envoie la question à jouer.
     *
     * @param questionNumber numéro de la question **à partir de 0**.
     */
    @Serializable
    data class SendQuestion(
        val question: RemoteQuestion,
        @SerialName("question_number") val questionNumber: Int,
    ) : BattleMessage {
        override val kind: String get() = KIND

        companion object {
            const val KIND = "send_question"
        }
    }

    /**
     * Le client transmet sa réponse, sous la forme du **texte** du choix et non
     * de sa position : deux applications n'ont pas à s'accorder sur l'ordre
     * des réponses.
     */
    @Serializable
    data class SubmitAnswer(
        @SerialName("question_number") val questionNumber: Int,
        val answer: String,
    ) : BattleMessage {
        override val kind: String get() = KIND

        companion object {
            const val KIND = "submit_answer"
        }
    }

    /** Le host clôt la question : bonne réponse et scores cumulés. */
    @Serializable
    data class EndQuestion(
        @SerialName("question_number") val questionNumber: Int,
        val answer: String,
        @SerialName("score_host") val scoreHost: Int,
        @SerialName("score_client") val scoreClient: Int,
    ) : BattleMessage {
        override val kind: String get() = KIND

        companion object {
            const val KIND = "end_question"
        }
    }

    /**
     * Le host clôt la battle.
     *
     * @param winner l'identifiant du gagnant, ou [DRAW] en cas d'égalité.
     */
    @Serializable
    data class EndGame(
        val winner: String,
        @SerialName("score_host") val scoreHost: Int,
        @SerialName("score_client") val scoreClient: Int,
    ) : BattleMessage {
        override val kind: String get() = KIND

        companion object {
            const val KIND = "end_game"

            /**
             * Valeur de `winner` en cas d'égalité. Le tableau de la séance ne
             * la fixe pas ; `"draw"` est la proposition du protocole.
             */
            const val DRAW = "draw"
        }
    }

    /** Un joueur quitte la partie ou la room. Pas de données. */
    @Serializable
    data object Leave : BattleMessage {
        override val kind: String get() = "leave"
        const val KIND = "leave"
    }
}
