package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Vérifie la partie vue du host : accueil du client, questions, points, fin. */
class HostBattleTest {

    private val join = recu(CLIENT_ID, BattleMessage.Join(CLIENT_ID, grade = 1))
    private val ready = recu(CLIENT_ID, BattleMessage.Ready)

    private fun soumet(numero: Int, reponse: String, de: String = CLIENT_ID) =
        recu(de, BattleMessage.SubmitAnswer(numero, reponse))

    /** Un host dont le client a rejoint et est prêt, partie non lancée. */
    private fun hostPret(): HostBattle =
        newHost().receive(join).state.receive(ready).state

    /** Un host dont la partie est lancée, sur la question 0. */
    private fun hostEnJeu(): HostBattle = hostPret().start().state

    // ---------- Accueil du client ----------

    @Test
    fun `un host neuf attend un adversaire`() {
        val host = newHost()

        assertEquals(RemotePhase.WAITING_FOR_OPPONENT, host.phase)
        assertNull(host.opponentId)
        assertNull(host.question)
        assertEquals(3, host.amount)
    }

    @Test
    fun `le join est confirme par un joinACK qui porte le grade du host`() {
        val transition = newHost().receive(join)

        assertEquals(RemotePhase.LOBBY, transition.state.phase)
        assertEquals(CLIENT_ID, transition.state.opponentId)
        assertEquals(1, transition.state.opponentGrade)
        assertEquals(listOf(BattleMessage.JoinAck(HOST_ID, 3)), transition.send)
    }

    @Test
    fun `un join repete renvoie la confirmation sans rien changer`() {
        val lobby = newHost().receive(join).state

        val transition = lobby.receive(join)

        assertEquals(lobby, transition.state)
        assertEquals(listOf(BattleMessage.JoinAck(HOST_ID, 3)), transition.send)
    }

    @Test
    fun `un second joueur ne prend pas la place du premier`() {
        val lobby = newHost().receive(join).state

        val transition = lobby.receive(recu("player3", BattleMessage.Join("player3", 5)))

        assertEquals(lobby, transition.state)
        assertTrue(transition.send.isEmpty())
        assertEquals(CLIENT_ID, transition.state.opponentId)
    }

    @Test
    fun `le ready fait passer le host a l'etat pret`() {
        assertEquals(RemotePhase.READY, hostPret().phase)
    }

    @Test
    fun `un ready avant tout join est ignore`() {
        val transition = newHost().receive(ready)

        assertEquals(RemotePhase.WAITING_FOR_OPPONENT, transition.state.phase)
        assertTrue(transition.send.isEmpty())
    }

    @Test
    fun `un message du host lui-meme est ignore`() {
        // Le serveur peut renvoyer à l'émetteur ses propres messages.
        val host = newHost()

        val transition = host.receive(recu(HOST_ID, BattleMessage.Join(HOST_ID, 3)))

        assertSame(host, transition.state)
        assertTrue(transition.send.isEmpty())
    }

    // ---------- Lancement ----------

    @Test
    fun `la partie ne se lance pas avant que le client soit pret`() {
        val lobby = newHost().receive(join).state

        val transition = lobby.start()

        assertEquals(RemotePhase.LOBBY, transition.state.phase)
        assertTrue(transition.send.isEmpty())
    }

    @Test
    fun `le lancement annonce la partie puis envoie la premiere question`() {
        val transition = hostPret().start()

        assertEquals(RemotePhase.PLAYING, transition.state.phase)
        assertEquals(
            listOf(
                BattleMessage.StartGame(amount = 3, grade = 2),
                BattleMessage.SendQuestion(TEST_QUESTIONS[0].question, 0),
            ),
            transition.send,
        )
    }

    @Test
    fun `lancer deux fois ne renvoie pas la premiere question`() {
        val enJeu = hostEnJeu()

        val transition = enJeu.start()

        assertSame(enJeu, transition.state)
        assertTrue(transition.send.isEmpty())
    }

    // ---------- Déroulement d'une question ----------

    @Test
    fun `la question reste ouverte tant que les deux n'ont pas repondu`() {
        val apresClient = hostEnJeu().receive(soumet(0, bonne(0)))

        assertTrue(apresClient.send.isEmpty())
        assertEquals(RemotePhase.PLAYING, apresClient.state.phase)
        assertEquals(0, apresClient.state.questionNumber)
        assertTrue(apresClient.state.opponentHasAnswered)

        val apresHost = hostEnJeu().answer(bonne(0))

        assertTrue(apresHost.send.isEmpty())
        assertEquals(bonne(0), apresHost.state.myAnswer)
    }

    @Test
    fun `la question se clot quand les deux ont repondu, le client en dernier`() {
        val transition = hostEnJeu().answer(bonne(0)).state.receive(soumet(0, fausse(0)))

        assertEquals(
            listOf(
                BattleMessage.EndQuestion(0, bonne(0), scoreHost = 1, scoreClient = 0),
                BattleMessage.SendQuestion(TEST_QUESTIONS[1].question, 1),
            ),
            transition.send,
        )
        assertEquals(1, transition.state.questionNumber)
        assertEquals(1, transition.state.myScore)
        assertEquals(0, transition.state.opponentScore)
    }

    @Test
    fun `la question se clot aussi quand le host repond en dernier`() {
        val transition = hostEnJeu().receive(soumet(0, bonne(0))).state.answer(fausse(0))

        assertEquals(
            listOf(
                BattleMessage.EndQuestion(0, bonne(0), scoreHost = 0, scoreClient = 1),
                BattleMessage.SendQuestion(TEST_QUESTIONS[1].question, 1),
            ),
            transition.send,
        )
    }

    @Test
    fun `chaque bonne reponse vaut un point, sans bonus de rapidite`() {
        val transition = hostEnJeu().answer(bonne(0)).state.receive(soumet(0, bonne(0)))

        val fin = transition.send.filterIsInstance<BattleMessage.EndQuestion>().single()
        assertEquals(1, fin.scoreHost)
        assertEquals(1, fin.scoreClient)
    }

    @Test
    fun `la correction est gardee pour l'affichage`() {
        val state = hostEnJeu().answer(fausse(0)).state.receive(soumet(0, bonne(0))).state

        assertEquals(Correction(0, bonne(0), fausse(0)), state.lastCorrection)
        assertFalse(state.lastCorrection!!.isCorrect)
    }

    @Test
    fun `seule la premiere reponse du client compte, meme fausse`() {
        val apresPremiere = hostEnJeu().receive(soumet(0, fausse(0))).state

        // La seconde est la bonne, mais trop tard.
        val transition = apresPremiere.receive(soumet(0, bonne(0)))

        assertSame(apresPremiere, transition.state)
        assertTrue(transition.send.isEmpty())

        val fin = transition.state.answer(bonne(0)).send.filterIsInstance<BattleMessage.EndQuestion>().single()
        assertEquals(0, fin.scoreClient)
    }

    @Test
    fun `seule la premiere reponse du host compte`() {
        val apresPremiere = hostEnJeu().answer(fausse(0)).state

        val transition = apresPremiere.answer(bonne(0))

        assertSame(apresPremiere, transition.state)
        assertEquals(fausse(0), transition.state.myAnswer)
    }

    @Test
    fun `une reponse a une autre question est ignoree`() {
        val enJeu = hostEnJeu()

        // En avance (question 1 alors qu'on est à la 0), et en retard.
        assertSame(enJeu, enJeu.receive(soumet(1, bonne(1))).state)
        assertSame(enJeu, enJeu.receive(soumet(-1, bonne(0))).state)

        val surQuestion1 = enJeu.answer(bonne(0)).state.receive(soumet(0, bonne(0))).state
        assertEquals(1, surQuestion1.questionNumber)
        assertSame(surQuestion1, surQuestion1.receive(soumet(0, bonne(0))).state)
    }

    @Test
    fun `une reponse hors des choix du client compte comme fausse et ne bloque pas la partie`() {
        val transition = hostEnJeu().answer(bonne(0)).state.receive(soumet(0, "Water"))

        val fin = transition.send.filterIsInstance<BattleMessage.EndQuestion>().single()
        assertEquals(0, fin.scoreClient)
        assertEquals(1, transition.state.questionNumber)
    }

    @Test
    fun `une reponse locale hors des choix est ignoree`() {
        val enJeu = hostEnJeu()

        assertSame(enJeu, enJeu.answer("n'importe quoi").state)
    }

    @Test
    fun `le host ne peut pas repondre avant le lancement`() {
        val pret = hostPret()

        assertSame(pret, pret.answer(bonne(0)).state)
    }

    @Test
    fun `une reponse d'un tiers pendant la partie est ignoree`() {
        val enJeu = hostEnJeu()

        val transition = enJeu.receive(soumet(0, bonne(0), de = "player3"))

        assertSame(enJeu, transition.state)
        assertFalse(transition.state.opponentHasAnswered)
    }

    // ---------- Fin de partie ----------

    /** Joue les trois questions : la liste donne (réponse du host, réponse du client). */
    private fun joue(vararg reponses: Pair<String, String>): Transition<HostBattle> {
        var transition = Transition(hostEnJeu())
        reponses.forEachIndexed { index, (duHost, duClient) ->
            transition = transition.state.answer(duHost).state.receive(soumet(index, duClient))
        }
        return transition
    }

    @Test
    fun `la derniere question est suivie de la fin de partie, pas d'une autre question`() {
        val transition = joue(
            bonne(0) to bonne(0), bonne(1) to bonne(1), bonne(2) to bonne(2),
        )

        assertEquals(
            listOf(
                BattleMessage.EndQuestion(2, bonne(2), scoreHost = 3, scoreClient = 3),
                BattleMessage.EndGame(BattleMessage.EndGame.DRAW, scoreHost = 3, scoreClient = 3),
            ),
            transition.send,
        )
        assertEquals(RemotePhase.FINISHED, transition.state.phase)
        assertNull(transition.state.question)
    }

    @Test
    fun `le host gagne avec plus de bonnes reponses`() {
        val state = joue(
            bonne(0) to fausse(0), bonne(1) to bonne(1), bonne(2) to fausse(2),
        )

        val fin = state.send.filterIsInstance<BattleMessage.EndGame>().single()
        assertEquals(HOST_ID, fin.winner)
        assertEquals(3, fin.scoreHost)
        assertEquals(1, fin.scoreClient)
        assertEquals(RemoteOutcome.WIN, state.state.outcome)
    }

    @Test
    fun `le client gagne avec plus de bonnes reponses`() {
        val state = joue(
            fausse(0) to bonne(0), bonne(1) to bonne(1), fausse(2) to bonne(2),
        )

        val fin = state.send.filterIsInstance<BattleMessage.EndGame>().single()
        assertEquals(CLIENT_ID, fin.winner)
        assertEquals(1, fin.scoreHost)
        assertEquals(3, fin.scoreClient)
        assertEquals(RemoteOutcome.LOSE, state.state.outcome)
    }

    @Test
    fun `une egalite est annoncee par draw`() {
        val state = joue(
            bonne(0) to fausse(0), fausse(1) to bonne(1), bonne(2) to bonne(2),
        )

        val fin = state.send.filterIsInstance<BattleMessage.EndGame>().single()
        assertEquals(BattleMessage.EndGame.DRAW, fin.winner)
        assertEquals(RemoteOutcome.DRAW, state.state.outcome)
    }

    @Test
    fun `une fois la partie finie, plus rien n'est accepte`() {
        val fini = joue(bonne(0) to bonne(0), bonne(1) to bonne(1), bonne(2) to bonne(2)).state

        assertSame(fini, fini.receive(soumet(2, fausse(2))).state)
        assertSame(fini, fini.answer(bonne(2)).state)
        assertSame(fini, fini.start().state)
    }

    // ---------- Départs ----------

    @Test
    fun `le client qui part avant le lancement libere la room`() {
        val transition = hostPret().receive(recu(CLIENT_ID, BattleMessage.Leave))

        assertEquals(RemotePhase.WAITING_FOR_OPPONENT, transition.state.phase)
        assertNull(transition.state.opponentId)
        assertTrue(transition.send.isEmpty())

        // Un autre joueur peut alors rejoindre.
        val suivant = transition.state.receive(recu("player3", BattleMessage.Join("player3", 2)))
        assertEquals("player3", suivant.state.opponentId)
    }

    @Test
    fun `le client qui part en cours de partie la fait abandonner`() {
        val transition = hostEnJeu().receive(recu(CLIENT_ID, BattleMessage.Leave))

        assertEquals(RemotePhase.ABANDONED, transition.state.phase)
        assertNull(transition.state.question)
    }

    @Test
    fun `le client qui part apres la fin ne change pas le resultat`() {
        val fini = joue(bonne(0) to bonne(0), bonne(1) to bonne(1), bonne(2) to fausse(2)).state

        val transition = fini.receive(recu(CLIENT_ID, BattleMessage.Leave))

        assertEquals(RemotePhase.FINISHED, transition.state.phase)
        assertEquals(RemoteOutcome.WIN, transition.state.outcome)
    }

    @Test
    fun `le host qui quitte previent le client`() {
        val transition = hostEnJeu().leave()

        assertEquals(RemotePhase.ABANDONED, transition.state.phase)
        assertEquals(listOf(BattleMessage.Leave), transition.send)
    }

    @Test
    fun `quitter apres la fin n'envoie rien`() {
        val fini = joue(bonne(0) to bonne(0), bonne(1) to bonne(1), bonne(2) to bonne(2)).state

        val transition = fini.leave()

        assertEquals(RemotePhase.FINISHED, transition.state.phase)
        assertTrue(transition.send.isEmpty())
    }

    @Test
    fun `une partie sans question est refusee`() {
        val erreur = runCatching {
            HostBattle(selfId = HOST_ID, selfGrade = 1, questions = emptyList(), gameGrade = 1)
        }.exceptionOrNull()

        assertTrue(erreur is IllegalArgumentException)
    }

    @Test
    fun `une bonne reponse absente des choix est refusee`() {
        val erreur = runCatching {
            HostQuestion(TEST_QUESTIONS[0].question, correctAnswer = "ailleurs")
        }.exceptionOrNull()

        assertTrue(erreur is IllegalArgumentException)
    }
}
