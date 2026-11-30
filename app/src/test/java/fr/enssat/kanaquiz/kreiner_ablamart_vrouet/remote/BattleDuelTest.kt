package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fait jouer un host et un client l'un contre l'autre, **sans serveur** mais en
 * faisant passer chaque message par le vrai [ProtocolCodec] : ce qui est envoyé
 * est du texte JSON, relu de l'autre côté comme il le serait sur le réseau.
 *
 * Ces tests vérifient ce que les tests de chaque rôle ne peuvent pas voir : que
 * les deux machines s'entendent, et que leurs états finaux sont cohérents.
 */
class BattleDuelTest {

    /** Le « réseau » : chaque envoi est encodé, puis décodé et remis à l'autre. */
    private class Duel {
        var host: HostBattle = newHost()
        var client: ClientBattle = ClientBattle.join(CLIENT_ID, selfGrade = 1).state

        /** Tout ce qui a circulé, dans l'ordre, pour vérifier les échanges. */
        val traffic = mutableListOf<Pair<String, BattleMessage>>()

        init {
            // Le client a déjà émis son join en se créant.
            deliverToHost(listOf(BattleMessage.Join(CLIENT_ID, 1)))
        }

        private fun transmit(from: String, messages: List<BattleMessage>): List<ReceivedMessage> =
            messages.map { message ->
                traffic += from to message
                val text = ProtocolCodec.encode(message, from, "2026-11-30T10:30:00Z")
                (ProtocolCodec.decode(text) as Decoded.Accepted).received
            }

        fun deliverToHost(messages: List<BattleMessage>) {
            transmit(CLIENT_ID, messages).forEach { received ->
                val transition = host.receive(received)
                host = transition.state
                deliverToClient(transition.send)
            }
        }

        fun deliverToClient(messages: List<BattleMessage>) {
            transmit(HOST_ID, messages).forEach { received ->
                val transition = client.receive(received)
                client = transition.state
                deliverToHost(transition.send)
            }
        }

        fun clientReady() = client.ready().let { client = it.state; deliverToHost(it.send) }

        fun hostStart() = host.start().let { host = it.state; deliverToClient(it.send) }

        fun hostAnswers(text: String) = host.answer(text).let { host = it.state; deliverToClient(it.send) }

        fun clientAnswers(text: String) = client.answer(text).let { client = it.state; deliverToHost(it.send) }

        fun hostLeaves() = host.leave().let { host = it.state; deliverToClient(it.send) }

        fun clientLeaves() = client.leave().let { client = it.state; deliverToHost(it.send) }
    }

    /** Un duel dont les deux joueurs sont prêts, partie lancée. */
    private fun duelEnJeu(): Duel = Duel().apply {
        clientReady()
        hostStart()
    }

    @Test
    fun `apres le join les deux joueurs sont dans le salon et se connaissent`() {
        val duel = Duel()

        assertEquals(RemotePhase.LOBBY, duel.host.phase)
        assertEquals(RemotePhase.LOBBY, duel.client.phase)
        assertEquals(CLIENT_ID, duel.host.opponentId)
        assertEquals(HOST_ID, duel.client.opponentId)
        assertEquals(3, duel.client.opponentGrade)
        assertEquals(1, duel.host.opponentGrade)
    }

    @Test
    fun `le lancement affiche la premiere question chez les deux joueurs`() {
        val duel = duelEnJeu()

        assertEquals(RemotePhase.PLAYING, duel.host.phase)
        assertEquals(RemotePhase.PLAYING, duel.client.phase)
        assertEquals(TEST_QUESTIONS[0].question, duel.host.question)
        assertEquals(TEST_QUESTIONS[0].question, duel.client.question)
        assertEquals(3, duel.client.amount)
    }

    @Test
    fun `l'ordre des messages est celui du protocole`() {
        val duel = duelEnJeu()
        duel.hostAnswers(bonne(0))
        duel.clientAnswers(bonne(0))

        assertEquals(
            listOf(
                "join", "joinACK", "ready", "start_game", "send_question",
                "submit_answer", "end_question", "send_question",
            ),
            duel.traffic.map { it.second.kind },
        )
    }

    @Test
    fun `une partie complete donne le meme resultat des deux cotes`() {
        val duel = duelEnJeu()

        // Question 0 : host juste, client faux. 1 : les deux justes. 2 : client juste seul.
        duel.hostAnswers(bonne(0)); duel.clientAnswers(fausse(0))
        duel.clientAnswers(bonne(1)); duel.hostAnswers(bonne(1))
        duel.hostAnswers(fausse(2)); duel.clientAnswers(bonne(2))

        assertEquals(RemotePhase.FINISHED, duel.host.phase)
        assertEquals(RemotePhase.FINISHED, duel.client.phase)

        // Host : 2 points ; client : 2 points → égalité des deux côtés.
        assertEquals(2, duel.host.myScore)
        assertEquals(2, duel.host.opponentScore)
        assertEquals(2, duel.client.myScore)
        assertEquals(2, duel.client.opponentScore)
        assertEquals(RemoteOutcome.DRAW, duel.host.outcome)
        assertEquals(RemoteOutcome.DRAW, duel.client.outcome)
    }

    @Test
    fun `un vainqueur est vu comme gagnant d'un cote et perdant de l'autre`() {
        val duel = duelEnJeu()

        repeat(3) { index ->
            duel.clientAnswers(bonne(index))
            duel.hostAnswers(fausse(index))
        }

        assertEquals(RemoteOutcome.LOSE, duel.host.outcome)
        assertEquals(RemoteOutcome.WIN, duel.client.outcome)
        assertEquals(3, duel.client.myScore)
        assertEquals(0, duel.client.opponentScore)
        assertEquals(0, duel.host.myScore)
        assertEquals(3, duel.host.opponentScore)
    }

    @Test
    fun `les scores des deux cotes restent identiques a chaque question`() {
        val duel = duelEnJeu()

        duel.hostAnswers(bonne(0)); duel.clientAnswers(bonne(0))
        assertEquals(duel.host.myScore, duel.client.opponentScore)
        assertEquals(duel.host.opponentScore, duel.client.myScore)

        duel.hostAnswers(fausse(1)); duel.clientAnswers(bonne(1))
        assertEquals(duel.host.myScore, duel.client.opponentScore)
        assertEquals(duel.host.opponentScore, duel.client.myScore)
        assertEquals(1, duel.host.myScore)
        assertEquals(2, duel.host.opponentScore)
    }

    @Test
    fun `la correction vue par chaque joueur porte sa propre reponse`() {
        val duel = duelEnJeu()

        duel.hostAnswers(bonne(0))
        duel.clientAnswers(fausse(0))

        assertEquals(Correction(0, bonne(0), bonne(0)), duel.host.lastCorrection)
        assertEquals(Correction(0, bonne(0), fausse(0)), duel.client.lastCorrection)
    }

    @Test
    fun `un double clic du client n'envoie qu'une reponse`() {
        val duel = duelEnJeu()
        val avant = duel.traffic.size

        duel.clientAnswers(bonne(0))
        duel.clientAnswers(fausse(0))

        assertEquals(1, duel.traffic.size - avant)
    }

    @Test
    fun `le host qui part en cours de partie fait abandonner le client`() {
        val duel = duelEnJeu()

        duel.hostLeaves()

        assertEquals(RemotePhase.ABANDONED, duel.host.phase)
        assertEquals(RemotePhase.ABANDONED, duel.client.phase)
        assertNull(duel.client.outcome)
    }

    @Test
    fun `le client qui part en cours de partie fait abandonner le host`() {
        val duel = duelEnJeu()

        duel.clientLeaves()

        assertEquals(RemotePhase.ABANDONED, duel.host.phase)
        assertEquals(RemotePhase.ABANDONED, duel.client.phase)
    }

    @Test
    fun `le client qui part avant le lancement rouvre la room du host`() {
        val duel = Duel()
        duel.clientReady()

        duel.clientLeaves()

        assertEquals(RemotePhase.WAITING_FOR_OPPONENT, duel.host.phase)
        assertNull(duel.host.opponentId)
    }

    @Test
    fun `partir apres la fin ne change pas le resultat`() {
        val duel = duelEnJeu()
        repeat(3) { index ->
            duel.hostAnswers(bonne(index))
            duel.clientAnswers(bonne(index))
        }

        duel.clientLeaves()

        assertEquals(RemotePhase.FINISHED, duel.host.phase)
        assertEquals(RemoteOutcome.DRAW, duel.host.outcome)
        assertTrue(duel.traffic.none { it.second == BattleMessage.Leave })
    }

    @Test
    fun `une reponse de l'autre langue ne bloque pas la partie`() {
        // Deux applications qui n'écrivent pas les réponses pareil : le client
        // ne peut pas envoyer un texte hors des choix qu'il a reçus, mais un
        // client d'un autre groupe le pourrait. La partie doit aller au bout.
        val duel = duelEnJeu()

        duel.hostAnswers(bonne(0))
        duel.deliverToHost(listOf(BattleMessage.SubmitAnswer(0, "Water")))

        assertEquals(1, duel.host.questionNumber)
        assertEquals(0, duel.host.opponentScore)
    }
}
