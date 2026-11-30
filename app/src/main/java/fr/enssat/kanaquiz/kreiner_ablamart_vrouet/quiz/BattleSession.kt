package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz

/**
 * Les deux joueurs d'une battle, installés de part et d'autre du téléphone.
 *
 * On les désigne par leur position plutôt que par « joueur 1 / joueur 2 » : c'est
 * ce que l'écran a besoin de savoir, puisque [TOP] voit son interface pivotée de
 * 180°.
 */
enum class BattlePlayer {
    /** Le joueur en bas de l'écran, interface dans le sens habituel. */
    BOTTOM,

    /** Le joueur en haut de l'écran, face au premier, interface pivotée. */
    TOP;

    /** L'adversaire. */
    val opponent: BattlePlayer get() = if (this == BOTTOM) TOP else BOTTOM
}

/** L'issue d'une battle terminée. */
sealed interface BattleOutcome {

    /** [player] a donné strictement plus de bonnes réponses que son adversaire. */
    data class Win(val player: BattlePlayer) : BattleOutcome

    /** Les deux joueurs ont le même nombre de bonnes réponses. */
    data object Draw : BattleOutcome
}

/**
 * Une battle : le même [Quiz] posé à deux joueurs.
 *
 * Chaque joueur avance à son rythme dans les mêmes questions, avec sa propre
 * [QuizSession] : on réutilise ainsi telle quelle la mécanique du quiz solo
 * (correction, double clic ignoré, fin de série) plutôt que de la dupliquer. Un
 * joueur qui a fini attend son adversaire ; la battle est terminée quand les
 * deux ont répondu à toutes les questions.
 *
 * Comme [QuizSession], la classe est immuable : [answer] renvoie une nouvelle
 * battle. Rien n'est enregistré, le sujet précise que les battles ne vont pas
 * dans la base de données.
 */
data class BattleSession(
    val quiz: Quiz,
    val bottom: QuizSession = QuizSession(quiz),
    val top: QuizSession = QuizSession(quiz),
) {

    /** La progression de [player]. */
    fun sessionOf(player: BattlePlayer): QuizSession = when (player) {
        BattlePlayer.BOTTOM -> bottom
        BattlePlayer.TOP -> top
    }

    /** Le nombre de bonnes réponses de [player] jusqu'ici. */
    fun scoreOf(player: BattlePlayer): Int = sessionOf(player).correctCount

    /** Vrai quand [player] a répondu à toutes les questions. */
    fun hasFinished(player: BattlePlayer): Boolean = sessionOf(player).isFinished

    /** Vrai quand les deux joueurs ont répondu à toutes les questions. */
    val isFinished: Boolean get() = bottom.isFinished && top.isFinished

    /**
     * Le vainqueur, ou l'égalité ; `null` tant que la battle n'est pas terminée.
     *
     * On attend la fin des deux séries : un joueur en tête à mi-parcours peut
     * encore être rattrapé.
     */
    val outcome: BattleOutcome?
        get() = when {
            !isFinished -> null
            bottom.correctCount > top.correctCount -> BattleOutcome.Win(BattlePlayer.BOTTOM)
            top.correctCount > bottom.correctCount -> BattleOutcome.Win(BattlePlayer.TOP)
            else -> BattleOutcome.Draw
        }

    /**
     * Enregistre la réponse [choiceIndex] de [player] à sa question courante.
     *
     * Les règles d'une réponse invalide ou répétée sont celles de
     * [QuizSession.answer] : sans effet. La session de l'adversaire n'est jamais
     * touchée.
     */
    fun answer(player: BattlePlayer, choiceIndex: Int): BattleSession = when (player) {
        BattlePlayer.BOTTOM -> copy(bottom = bottom.answer(choiceIndex))
        BattlePlayer.TOP -> copy(top = top.answer(choiceIndex))
    }
}
