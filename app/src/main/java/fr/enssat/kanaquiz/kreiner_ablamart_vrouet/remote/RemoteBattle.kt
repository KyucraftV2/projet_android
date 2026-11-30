package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote

import kotlinx.serialization.Serializable

/**
 * Où en est une battle en remote, vue de l'un ou l'autre joueur.
 *
 * Les mêmes phases servent au host et au client, ce qui permet à l'écran de ne
 * connaître qu'un seul vocabulaire.
 */
enum class RemotePhase {
    /**
     * Le host attend qu'un joueur rejoigne sa room ; le client attend que le
     * host confirme son arrivée (`joinACK`).
     */
    WAITING_FOR_OPPONENT,

    /** Les deux joueurs sont là ; le client n'a pas encore dit qu'il est prêt. */
    LOBBY,

    /** Le client est prêt ; le host peut lancer la partie. */
    READY,

    /** La partie est lancée. */
    PLAYING,

    /** La partie est allée au bout : le résultat est connu. */
    FINISHED,

    /** L'adversaire est parti en cours de partie, ou on a quitté soi-même. */
    ABANDONED,
}

/** L'issue d'une battle en remote, du point de vue du joueur qui regarde. */
enum class RemoteOutcome { WIN, LOSE, DRAW }

/**
 * La correction d'une question, une fois close.
 *
 * @param myAnswer la réponse donnée par le joueur, `null` s'il n'en a pas donné.
 */
data class Correction(
    val questionNumber: Int,
    val correctAnswer: String,
    val myAnswer: String?,
) {
    val isCorrect: Boolean get() = myAnswer == correctAnswer
}

/**
 * Une question que le host a préparée : celle qu'il enverra, et sa bonne
 * réponse qu'il garde pour lui jusqu'à `end_question`.
 */
data class HostQuestion(
    val question: RemoteQuestion,
    val correctAnswer: String,
) {
    init {
        require(correctAnswer in question.answers) {
            "La bonne réponse « $correctAnswer » n'est pas parmi les réponses proposées."
        }
    }
}

/**
 * Ce que l'écran a besoin de savoir d'une battle en remote, que le joueur soit
 * host ou client.
 */
interface RemoteBattleView {

    val phase: RemotePhase

    /** L'identifiant du joueur qui regarde, tel qu'envoyé dans `user`. */
    val selfId: String

    /** L'identifiant de l'adversaire, `null` tant qu'il n'a pas rejoint. */
    val opponentId: String?

    /** Le nombre de questions de la partie, `0` tant qu'elle n'est pas lancée. */
    val amount: Int

    /**
     * Le nombre de questions déjà closes, donc aussi le numéro (à partir de 0)
     * de la question en cours ou de la prochaine.
     */
    val questionNumber: Int

    /** La question à répondre, `null` hors partie ou entre deux questions. */
    val question: RemoteQuestion?

    /** La réponse déjà donnée à [question], `null` tant que le joueur n'a pas répondu. */
    val myAnswer: String?

    val myScore: Int
    val opponentScore: Int

    /** La correction de la dernière question close, pour l'afficher. */
    val lastCorrection: Correction?

    /** L'issue, `null` tant que la partie n'est pas terminée. */
    val outcome: RemoteOutcome?
}

/** Le rôle d'un joueur dans une battle en remote. */
@Serializable
enum class BattleRole {
    /** A créé la room : coordonne la partie. */
    HOST,

    /** A rejoint la room d'un host. */
    CLIENT,
}

/**
 * Ce que le ViewModel demande à une machine d'état, que ce soit celle du host
 * ou celle du client : recevoir un message, répondre, quitter.
 *
 * Les actions propres à un rôle (le host lance la partie, le client dit qu'il
 * est prêt) restent sur leur classe.
 */
interface RemoteBattleEngine : RemoteBattleView {

    fun receive(received: ReceivedMessage): Transition<out RemoteBattleEngine>

    fun answer(text: String): Transition<out RemoteBattleEngine>

    fun leave(): Transition<out RemoteBattleEngine>
}

/**
 * Le résultat d'un événement sur une battle : son nouvel état, et les messages
 * à envoyer à l'adversaire, **dans l'ordre**.
 *
 * Les machines d'état ne touchent jamais au réseau : elles reçoivent des
 * messages et en rendent. C'est ce qui permet de jouer une partie entière en
 * mémoire, dans un test, sans serveur.
 */
data class Transition<S>(
    val state: S,
    val send: List<BattleMessage> = emptyList(),
)
