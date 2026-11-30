package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote

/**
 * La battle vue du *host* : celui qui a créé la room.
 *
 * C'est lui qui coordonne la partie, comme le prévoit le protocole : il connaît
 * toutes les questions et leurs bonnes réponses, ouvre et clôt chaque question,
 * compte les points et annonce le gagnant. Le client ne fait qu'afficher et
 * répondre, ce qui évite que deux applications calculent chacune un score et ne
 * soient pas d'accord.
 *
 * Immuable comme [fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.QuizSession] :
 * chaque événement rend une [Transition]. Les règles du protocole appliquées ici :
 *
 * - une question se clôt quand **les deux joueurs** ont répondu ;
 * - **seule la première réponse** de chaque joueur compte, même fausse ;
 * - une réponse qui ne vise pas la question en cours est ignorée ;
 * - une bonne réponse vaut un point, sans bonus de rapidité ;
 * - `end_question` précède toujours la question suivante ou `end_game`.
 *
 * Choix là où le protocole se tait (section 8 du document) :
 *
 * - une réponse du client qui n'est parmi aucun des choix **compte comme
 *   fausse** plutôt que d'être ignorée : l'ignorer bloquerait la partie pour
 *   toujours, et c'est ce que produirait deux applications qui n'écrivent pas
 *   les réponses de la même façon ;
 * - si le client part **avant le lancement**, la room se rouvre à un autre
 *   joueur ; s'il part **en cours de partie**, elle est abandonnée.
 *
 * @param questions les questions de la partie, tirées d'avance par le host.
 * @param gameGrade le niveau annoncé dans `start_game`.
 */
data class HostBattle(
    override val selfId: String,
    private val selfGrade: Int,
    private val questions: List<HostQuestion>,
    private val gameGrade: Int,
    override val phase: RemotePhase = RemotePhase.WAITING_FOR_OPPONENT,
    override val opponentId: String? = null,
    val opponentGrade: Int? = null,
    private val clientAnswer: String? = null,
    override val myAnswer: String? = null,
    override val questionNumber: Int = 0,
    override val myScore: Int = 0,
    override val opponentScore: Int = 0,
    override val lastCorrection: Correction? = null,
    override val outcome: RemoteOutcome? = null,
) : RemoteBattleEngine {

    init {
        require(questions.isNotEmpty()) { "Une partie compte au moins une question." }
    }

    override val amount: Int get() = questions.size

    override val question: RemoteQuestion?
        get() = if (phase == RemotePhase.PLAYING) questions[questionNumber].question else null

    /** Vrai quand l'adversaire a déjà répondu à la question en cours. */
    val opponentHasAnswered: Boolean get() = clientAnswer != null

    // ---------- Messages reçus ----------

    /** Prend en compte un message de l'adversaire. */
    override fun receive(received: ReceivedMessage): Transition<HostBattle> {
        // Dans une room, le serveur peut renvoyer à l'émetteur ses propres
        // messages : on ne se répond pas à soi-même.
        if (received.sender == selfId) return stay()
        // Une fois l'adversaire connu, seul lui parle. Un troisième venu dans
        // la room ne doit ni répondre à sa place ni lui couper la parole.
        if (opponentId != null && received.sender != opponentId) return stay()

        return when (val message = received.message) {
            is BattleMessage.Join -> onJoin(received.sender, message)
            BattleMessage.Ready -> onReady()
            is BattleMessage.SubmitAnswer -> onSubmitAnswer(message)
            BattleMessage.Leave -> onLeave()
            // Les autres types sont ceux que le host *envoie* : il n'a pas à
            // les recevoir.
            else -> stay()
        }
    }

    private fun onJoin(sender: String, join: BattleMessage.Join): Transition<HostBattle> = when {
        phase == RemotePhase.WAITING_FOR_OPPONENT -> Transition(
            state = copy(
                phase = RemotePhase.LOBBY,
                opponentId = sender,
                opponentGrade = join.grade,
            ),
            send = listOf(BattleMessage.JoinAck(selfId, selfGrade)),
        )
        // Le client n'a pas reçu notre confirmation et réessaie : on la renvoie.
        phase == RemotePhase.LOBBY -> Transition(
            state = this,
            send = listOf(BattleMessage.JoinAck(selfId, selfGrade)),
        )
        else -> stay()
    }

    private fun onReady(): Transition<HostBattle> =
        if (phase == RemotePhase.LOBBY) stay(copy(phase = RemotePhase.READY)) else stay()

    private fun onSubmitAnswer(submit: BattleMessage.SubmitAnswer): Transition<HostBattle> {
        if (phase != RemotePhase.PLAYING) return stay()
        // Une réponse tardive à la question d'avant, ou en avance : ignorée.
        if (submit.questionNumber != questionNumber) return stay()
        // Seule la première réponse compte, même si la seconde est meilleure.
        if (clientAnswer != null) return stay()

        return closeIfComplete(copy(clientAnswer = submit.answer))
    }

    private fun onLeave(): Transition<HostBattle> = when (phase) {
        // Rien ne s'est joué : la room redevient disponible.
        RemotePhase.LOBBY, RemotePhase.READY -> stay(
            copy(phase = RemotePhase.WAITING_FOR_OPPONENT, opponentId = null, opponentGrade = null)
        )
        RemotePhase.PLAYING -> stay(copy(phase = RemotePhase.ABANDONED))
        // Le client qui quitte après `end_game` est le déroulement normal.
        else -> stay()
    }

    // ---------- Actions du joueur ----------

    /**
     * Lance la partie : annonce ses paramètres puis envoie la première question.
     *
     * Sans effet tant que le client n'est pas prêt.
     */
    fun start(): Transition<HostBattle> {
        if (phase != RemotePhase.READY) return stay()
        return Transition(
            state = copy(phase = RemotePhase.PLAYING),
            send = listOf(
                BattleMessage.StartGame(amount = amount, grade = gameGrade),
                sendQuestion(0),
            ),
        )
    }

    /**
     * Enregistre la réponse du host, traitée localement : elle ne passe pas par
     * le réseau.
     *
     * Sans effet hors d'une question, pour une seconde réponse, ou pour un
     * texte qui n'est pas l'un des choix.
     */
    override fun answer(text: String): Transition<HostBattle> {
        val current = question ?: return stay()
        if (myAnswer != null || text !in current.answers) return stay()

        return closeIfComplete(copy(myAnswer = text))
    }

    /** Quitte la partie et prévient l'adversaire. */
    override fun leave(): Transition<HostBattle> {
        if (phase == RemotePhase.FINISHED || phase == RemotePhase.ABANDONED) return stay()
        return Transition(copy(phase = RemotePhase.ABANDONED), listOf(BattleMessage.Leave))
    }

    // ---------- Clôture d'une question ----------

    /**
     * Si les deux joueurs ont répondu, clôt la question : compte les points,
     * envoie la correction, puis la question suivante ou la fin de partie.
     */
    private fun closeIfComplete(state: HostBattle): Transition<HostBattle> {
        val hostAnswer = state.myAnswer
        val clientAnswer = state.clientAnswer
        if (hostAnswer == null || clientAnswer == null) return stay(state)

        val index = state.questionNumber
        val correct = questions[index].correctAnswer
        val hostScore = state.myScore + if (hostAnswer == correct) 1 else 0
        val clientScore = state.opponentScore + if (clientAnswer == correct) 1 else 0

        val closed = state.copy(
            myScore = hostScore,
            opponentScore = clientScore,
            lastCorrection = Correction(index, correct, hostAnswer),
            myAnswer = null,
            clientAnswer = null,
            questionNumber = index + 1,
        )
        val endQuestion = BattleMessage.EndQuestion(index, correct, hostScore, clientScore)

        if (index < questions.lastIndex) {
            return Transition(closed, listOf(endQuestion, sendQuestion(index + 1)))
        }

        val winner = when {
            hostScore > clientScore -> selfId
            clientScore > hostScore -> state.opponentId!!
            else -> BattleMessage.EndGame.DRAW
        }
        val outcome = when {
            hostScore > clientScore -> RemoteOutcome.WIN
            clientScore > hostScore -> RemoteOutcome.LOSE
            else -> RemoteOutcome.DRAW
        }
        return Transition(
            state = closed.copy(phase = RemotePhase.FINISHED, outcome = outcome),
            send = listOf(endQuestion, BattleMessage.EndGame(winner, hostScore, clientScore)),
        )
    }

    /** La question [index] telle qu'envoyée : sans sa bonne réponse. */
    private fun sendQuestion(index: Int) =
        BattleMessage.SendQuestion(questions[index].question, index)

    private fun stay(state: HostBattle = this) = Transition(state)
}
