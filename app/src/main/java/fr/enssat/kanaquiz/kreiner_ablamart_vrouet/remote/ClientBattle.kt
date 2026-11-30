package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote

/**
 * La battle vue du *client* : celui qui a rejoint la room d'un host.
 *
 * Le client n'a aucune autorité. Il affiche les questions que le host lui
 * envoie, transmet sa réponse, puis reprend à la lettre la correction, les
 * scores et le résultat annoncés par le host : il ne calcule rien lui-même.
 *
 * Il est **tolérant** sur ce qu'il reçoit, pour s'entendre avec d'autres
 * implémentations du protocole : un message hors de propos, en double, ou venu
 * d'un autre joueur que le host est ignoré sans conséquence. Deux exceptions
 * à ce silence : le départ du host, qui met fin à la partie, et `start_game`
 * reçu sans que le client ait dit qu'il était prêt, accepté malgré tout.
 *
 * Immuable : chaque événement rend une [Transition]. On crée un client avec
 * [join], qui rend à la fois l'état initial et le message `join` à envoyer.
 */
data class ClientBattle(
    override val selfId: String,
    private val selfGrade: Int,
    override val phase: RemotePhase = RemotePhase.WAITING_FOR_OPPONENT,
    override val opponentId: String? = null,
    val opponentGrade: Int? = null,
    override val amount: Int = 0,
    val gameGrade: Int? = null,
    override val questionNumber: Int = 0,
    override val question: RemoteQuestion? = null,
    override val myAnswer: String? = null,
    override val myScore: Int = 0,
    override val opponentScore: Int = 0,
    override val lastCorrection: Correction? = null,
    override val outcome: RemoteOutcome? = null,
) : RemoteBattleEngine {

    // ---------- Messages reçus ----------

    /** Prend en compte un message du host. */
    override fun receive(received: ReceivedMessage): Transition<ClientBattle> {
        if (received.sender == selfId) return stay()

        // Avant la confirmation du host, on ne sait pas encore qui il est : on
        // accepte son `joinACK`, et rien d'autre. Après, seul lui parle.
        val knownOpponent = opponentId
        if (knownOpponent == null) {
            val ack = received.message as? BattleMessage.JoinAck ?: return stay()
            return onJoinAck(received.sender, ack)
        }
        if (received.sender != knownOpponent) return stay()

        return when (val message = received.message) {
            is BattleMessage.StartGame -> onStartGame(message)
            is BattleMessage.SendQuestion -> onSendQuestion(message)
            is BattleMessage.EndQuestion -> onEndQuestion(message)
            is BattleMessage.EndGame -> onEndGame(message)
            BattleMessage.Leave -> onLeave()
            // `joinACK` en double, ou messages que seul le client envoie.
            else -> stay()
        }
    }

    private fun onJoinAck(sender: String, ack: BattleMessage.JoinAck): Transition<ClientBattle> =
        stay(
            copy(
                phase = RemotePhase.LOBBY,
                opponentId = sender,
                opponentGrade = ack.grade,
            )
        )

    private fun onStartGame(start: BattleMessage.StartGame): Transition<ClientBattle> {
        // Accepté depuis LOBBY comme depuis READY : un host qui lance sans
        // attendre notre « prêt » ne doit pas nous laisser à l'écart.
        if (phase != RemotePhase.LOBBY && phase != RemotePhase.READY) return stay()
        if (start.amount <= 0) return stay()
        return stay(
            copy(phase = RemotePhase.PLAYING, amount = start.amount, gameGrade = start.grade)
        )
    }

    private fun onSendQuestion(send: BattleMessage.SendQuestion): Transition<ClientBattle> {
        if (phase != RemotePhase.PLAYING) return stay()
        // Une question à la fois et dans l'ordre : on n'accepte que la
        // prochaine, ce qui écarte les doublons et les messages en avance.
        if (question != null || send.questionNumber != questionNumber) return stay()
        if (send.questionNumber >= amount) return stay()
        return stay(copy(question = send.question, myAnswer = null))
    }

    private fun onEndQuestion(end: BattleMessage.EndQuestion): Transition<ClientBattle> {
        if (phase != RemotePhase.PLAYING || question == null) return stay()
        if (end.questionNumber != questionNumber) return stay()
        return stay(
            copy(
                question = null,
                myAnswer = null,
                questionNumber = questionNumber + 1,
                // Le host compte `score_client` : c'est le nôtre.
                myScore = end.scoreClient,
                opponentScore = end.scoreHost,
                lastCorrection = Correction(end.questionNumber, end.answer, myAnswer),
            )
        )
    }

    private fun onEndGame(end: BattleMessage.EndGame): Transition<ClientBattle> {
        if (phase != RemotePhase.PLAYING) return stay()
        return stay(
            copy(
                phase = RemotePhase.FINISHED,
                question = null,
                myAnswer = null,
                myScore = end.scoreClient,
                opponentScore = end.scoreHost,
                outcome = when (end.winner) {
                    BattleMessage.EndGame.DRAW -> RemoteOutcome.DRAW
                    selfId -> RemoteOutcome.WIN
                    else -> RemoteOutcome.LOSE
                },
            )
        )
    }

    private fun onLeave(): Transition<ClientBattle> =
        // Le host qui part après `end_game` n'abandonne rien.
        if (phase == RemotePhase.FINISHED) stay() else stay(copy(phase = RemotePhase.ABANDONED))

    // ---------- Actions du joueur ----------

    /** Dit au host qu'on est prêt. Sans effet avant sa confirmation. */
    fun ready(): Transition<ClientBattle> {
        if (phase != RemotePhase.LOBBY) return stay()
        return Transition(copy(phase = RemotePhase.READY), listOf(BattleMessage.Ready))
    }

    /**
     * Transmet la réponse au host.
     *
     * Sans effet hors d'une question, pour une seconde réponse, ou pour un
     * texte qui n'est pas l'un des choix proposés. Le client ne sait pas si
     * c'est la bonne : il attend `end_question`.
     */
    override fun answer(text: String): Transition<ClientBattle> {
        val current = question ?: return stay()
        if (myAnswer != null || text !in current.answers) return stay()
        return Transition(
            state = copy(myAnswer = text),
            send = listOf(BattleMessage.SubmitAnswer(questionNumber, text)),
        )
    }

    /** Quitte la partie et prévient le host. */
    override fun leave(): Transition<ClientBattle> {
        if (phase == RemotePhase.FINISHED || phase == RemotePhase.ABANDONED) return stay()
        return Transition(copy(phase = RemotePhase.ABANDONED), listOf(BattleMessage.Leave))
    }

    private fun stay(state: ClientBattle = this) = Transition(state)

    companion object {

        /**
         * Un client qui vient de rejoindre la room : son état initial et le
         * `join` qui annonce son arrivée au host.
         */
        fun join(selfId: String, selfGrade: Int): Transition<ClientBattle> =
            Transition(
                state = ClientBattle(selfId = selfId, selfGrade = selfGrade),
                send = listOf(BattleMessage.Join(selfId, selfGrade)),
            )
    }
}
