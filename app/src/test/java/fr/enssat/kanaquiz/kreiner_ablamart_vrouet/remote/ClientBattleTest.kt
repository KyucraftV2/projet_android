package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Vérifie la partie vue du client : rejoindre, afficher, répondre, suivre le host. */
class ClientBattleTest {

    private val ack = recu(HOST_ID, BattleMessage.JoinAck(HOST_ID, grade = 3))
    private val start = recu(HOST_ID, BattleMessage.StartGame(amount = 3, grade = 2))

    private fun question(index: Int) =
        recu(HOST_ID, BattleMessage.SendQuestion(TEST_QUESTIONS[index].question, index))

    private fun fin(index: Int, scoreHost: Int, scoreClient: Int) =
        recu(HOST_ID, BattleMessage.EndQuestion(index, bonne(index), scoreHost, scoreClient))

    private fun neuf(): ClientBattle = ClientBattle.join(CLIENT_ID, selfGrade = 1).state

    private fun accueilli(): ClientBattle = neuf().receive(ack).state

    private fun pret(): ClientBattle = accueilli().ready().state

    private fun enJeu(): ClientBattle = pret().receive(start).state

    /** Sur la question 0, affichée. */
    private fun surQuestion0(): ClientBattle = enJeu().receive(question(0)).state

    // ---------- Rejoindre ----------

    @Test
    fun `rejoindre envoie un join avec l'identifiant et le grade`() {
        val transition = ClientBattle.join(CLIENT_ID, selfGrade = 1)

        assertEquals(listOf(BattleMessage.Join(CLIENT_ID, 1)), transition.send)
        assertEquals(RemotePhase.WAITING_FOR_OPPONENT, transition.state.phase)
        assertNull(transition.state.opponentId)
    }

    @Test
    fun `le joinACK apprend qui est le host`() {
        val transition = neuf().receive(ack)

        assertEquals(RemotePhase.LOBBY, transition.state.phase)
        assertEquals(HOST_ID, transition.state.opponentId)
        assertEquals(3, transition.state.opponentGrade)
        assertTrue(transition.send.isEmpty())
    }

    @Test
    fun `avant la confirmation, seul le joinACK est pris en compte`() {
        val client = neuf()

        assertSame(client, client.receive(start).state)
        assertSame(client, client.receive(question(0)).state)
        assertSame(client, client.receive(recu(HOST_ID, BattleMessage.Leave)).state)
    }

    @Test
    fun `son propre joinACK renvoye par le serveur est ignore`() {
        val client = neuf()

        val echo = recu(CLIENT_ID, BattleMessage.JoinAck(CLIENT_ID, 1))

        assertSame(client, client.receive(echo).state)
    }

    @Test
    fun `un second joinACK d'un autre joueur ne change pas de host`() {
        val accueilli = accueilli()

        val transition = accueilli.receive(recu("player3", BattleMessage.JoinAck("player3", 9)))

        assertSame(accueilli, transition.state)
        assertEquals(HOST_ID, transition.state.opponentId)
    }

    // ---------- Être prêt ----------

    @Test
    fun `le client dit qu'il est pret apres la confirmation`() {
        val transition = accueilli().ready()

        assertEquals(RemotePhase.READY, transition.state.phase)
        assertEquals(listOf(BattleMessage.Ready), transition.send)
    }

    @Test
    fun `etre pret avant la confirmation ou deux fois est sans effet`() {
        val client = neuf()
        assertSame(client, client.ready().state)
        assertTrue(client.ready().send.isEmpty())

        val pret = pret()
        assertSame(pret, pret.ready().state)
        assertTrue(pret.ready().send.isEmpty())
    }

    // ---------- Lancement et questions ----------

    @Test
    fun `le start_game lance la partie avec son nombre de questions`() {
        val state = pret().receive(start).state

        assertEquals(RemotePhase.PLAYING, state.phase)
        assertEquals(3, state.amount)
        assertEquals(2, state.gameGrade)
        assertNull(state.question)
    }

    @Test
    fun `un host qui lance sans attendre le pret est suivi quand meme`() {
        val state = accueilli().receive(start).state

        assertEquals(RemotePhase.PLAYING, state.phase)
    }

    @Test
    fun `un start_game sans question est ignore`() {
        val pret = pret()

        val transition = pret.receive(recu(HOST_ID, BattleMessage.StartGame(amount = 0, grade = 1)))

        assertSame(pret, transition.state)
    }

    @Test
    fun `la question recue est affichee`() {
        val state = enJeu().receive(question(0)).state

        assertEquals(TEST_QUESTIONS[0].question, state.question)
        assertEquals(0, state.questionNumber)
        assertNull(state.myAnswer)
    }

    @Test
    fun `une question en avance ou en double est ignoree`() {
        val enJeu = enJeu()

        // La 1 avant la 0.
        assertSame(enJeu, enJeu.receive(question(1)).state)

        // La 0 deux fois : la seconde ne remet pas la réponse à zéro.
        val repondu = surQuestion0().answer(bonne(0)).state
        assertSame(repondu, repondu.receive(question(0)).state)
    }

    @Test
    fun `une question au-dela du nombre annonce est ignoree`() {
        // La partie annonce 3 questions : une 4e (numéro 3) n'existe pas.
        val apres3 = enJeu()
            .receive(question(0)).state.receive(fin(0, 0, 0)).state
            .receive(question(1)).state.receive(fin(1, 0, 0)).state
            .receive(question(2)).state.receive(fin(2, 0, 0)).state

        val transition = apres3.receive(recu(HOST_ID, BattleMessage.SendQuestion(TEST_QUESTIONS[0].question, 3)))

        assertSame(apres3, transition.state)
    }

    // ---------- Répondre ----------

    @Test
    fun `repondre envoie le texte de la reponse avec le numero de la question`() {
        val transition = surQuestion0().answer(fausse(0))

        assertEquals(listOf(BattleMessage.SubmitAnswer(0, fausse(0))), transition.send)
        assertEquals(fausse(0), transition.state.myAnswer)
    }

    @Test
    fun `une seconde reponse n'est pas envoyee`() {
        val repondu = surQuestion0().answer(fausse(0)).state

        val transition = repondu.answer(bonne(0))

        assertSame(repondu, transition.state)
        assertTrue(transition.send.isEmpty())
    }

    @Test
    fun `une reponse hors des choix n'est pas envoyee`() {
        val client = surQuestion0()

        val transition = client.answer("Water")

        assertSame(client, transition.state)
        assertTrue(transition.send.isEmpty())
    }

    @Test
    fun `repondre sans question affichee est sans effet`() {
        val enJeu = enJeu()

        assertSame(enJeu, enJeu.answer(bonne(0)).state)
        assertTrue(enJeu.answer(bonne(0)).send.isEmpty())
    }

    // ---------- Clôture ----------

    @Test
    fun `la correction du host donne les scores du point de vue du client`() {
        val repondu = surQuestion0().answer(bonne(0)).state

        // Le host compte score_client : c'est celui du client qui lit.
        val state = repondu.receive(fin(0, scoreHost = 0, scoreClient = 1)).state

        assertEquals(1, state.myScore)
        assertEquals(0, state.opponentScore)
        assertEquals(Correction(0, bonne(0), myAnswer = bonne(0)), state.lastCorrection)
    }

    @Test
    fun `la question se ferme et la suivante est attendue`() {
        val state = surQuestion0().answer(bonne(0)).state.receive(fin(0, 0, 1)).state

        assertNull(state.question)
        assertNull(state.myAnswer)
        assertEquals(1, state.questionNumber)

        val suivante = state.receive(question(1)).state
        assertEquals(TEST_QUESTIONS[1].question, suivante.question)
    }

    @Test
    fun `la correction d'une question sans reponse du client garde l'absence de reponse`() {
        val state = surQuestion0().receive(fin(0, 1, 0)).state

        assertNull(state.lastCorrection!!.myAnswer)
    }

    @Test
    fun `une correction pour une autre question est ignoree`() {
        val client = surQuestion0()

        assertSame(client, client.receive(fin(1, 1, 1)).state)
    }

    // ---------- Fin de partie ----------

    private fun finDePartie(winner: String, scoreHost: Int, scoreClient: Int): ClientBattle =
        surQuestion0().receive(
            recu(HOST_ID, BattleMessage.EndGame(winner, scoreHost, scoreClient))
        ).state

    @Test
    fun `le client gagne quand le host le designe`() {
        val state = finDePartie(CLIENT_ID, scoreHost = 1, scoreClient = 2)

        assertEquals(RemotePhase.FINISHED, state.phase)
        assertEquals(RemoteOutcome.WIN, state.outcome)
        assertEquals(2, state.myScore)
        assertEquals(1, state.opponentScore)
        assertNull(state.question)
    }

    @Test
    fun `le client perd quand le host gagne`() {
        assertEquals(RemoteOutcome.LOSE, finDePartie(HOST_ID, 3, 0).outcome)
    }

    @Test
    fun `une egalite annoncee par draw est une egalite`() {
        assertEquals(
            RemoteOutcome.DRAW,
            finDePartie(BattleMessage.EndGame.DRAW, 2, 2).outcome,
        )
    }

    @Test
    fun `le client n'accepte pas un end_game avant le lancement`() {
        val pret = pret()

        val transition = pret.receive(recu(HOST_ID, BattleMessage.EndGame(HOST_ID, 3, 0)))

        assertSame(pret, transition.state)
    }

    // ---------- Départs et tiers ----------

    @Test
    fun `le host qui part en cours de partie la fait abandonner`() {
        val state = surQuestion0().receive(recu(HOST_ID, BattleMessage.Leave)).state

        assertEquals(RemotePhase.ABANDONED, state.phase)
    }

    @Test
    fun `le host qui part avant le lancement fait aussi abandonner`() {
        assertEquals(
            RemotePhase.ABANDONED,
            pret().receive(recu(HOST_ID, BattleMessage.Leave)).state.phase,
        )
    }

    @Test
    fun `le host qui part apres la fin ne change pas le resultat`() {
        val fini = finDePartie(CLIENT_ID, 1, 2)

        val state = fini.receive(recu(HOST_ID, BattleMessage.Leave)).state

        assertEquals(RemotePhase.FINISHED, state.phase)
        assertEquals(RemoteOutcome.WIN, state.outcome)
    }

    @Test
    fun `un message d'un tiers pendant la partie est ignore`() {
        val client = surQuestion0()

        val intrus = recu("player3", BattleMessage.EndGame("player3", 0, 3))

        assertSame(client, client.receive(intrus).state)
    }

    @Test
    fun `le client qui quitte previent le host`() {
        val transition = surQuestion0().leave()

        assertEquals(RemotePhase.ABANDONED, transition.state.phase)
        assertEquals(listOf(BattleMessage.Leave), transition.send)
    }

    @Test
    fun `quitter apres la fin n'envoie rien`() {
        val transition = finDePartie(CLIENT_ID, 1, 2).leave()

        assertEquals(RemotePhase.FINISHED, transition.state.phase)
        assertTrue(transition.send.isEmpty())
    }
}
