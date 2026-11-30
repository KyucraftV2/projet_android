package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.ui

import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.data.JapaneseData
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.data.JapaneseDataSource
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.QuizGenerator
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.QuizQuestionType
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.TestJapaneseData
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.BattleMessage
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.BattleRole
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.FakeBattleServer
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.ProtocolCodec
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.RemoteBattleView
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.RemoteOutcome
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.RemotePhase
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.RemoteQuiz
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.random.Random

/**
 * Vérifie la battle en remote de bout en bout : deux ViewModels, un host et un
 * client, jouent l'un contre l'autre à travers un faux serveur en mémoire, en
 * s'envoyant de vrais messages JSON et de vraies questions de kanji.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RemoteBattleViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val seed = 42
    private val type = QuizQuestionType.CHARACTER_TO_MEANING
    private val settings = RemoteQuiz.settings(type, grade = 2)

    private class FakeDataSource(private val data: JapaneseData) : JapaneseDataSource {
        override suspend fun load(): JapaneseData = data
    }

    private val data = FakeDataSource(TestJapaneseData.real)

    /** Les mêmes questions que le host tirera : même réglages, même graine. */
    private val expected = QuizGenerator(TestJapaneseData.real)
        .generate(settings, Random(seed)).questions

    private fun host(server: FakeBattleServer.Endpoint, room: String = "salon") =
        RemoteBattleViewModel(
            role = BattleRole.HOST, user = "Hote-0001", room = room, selfGrade = 3,
            settings = settings, dataSource = data, transport = server,
            random = Random(seed), now = { 0L },
        )

    private fun client(server: FakeBattleServer.Endpoint, room: String = "salon") =
        RemoteBattleViewModel(
            role = BattleRole.CLIENT, user = "Client-0002", room = room, selfGrade = 1,
            settings = settings, dataSource = data, transport = server,
            random = Random(seed + 1), now = { 0L },
        )

    private val RemoteBattleViewModel.view: RemoteBattleView? get() = uiState.value.battle

    /** Un host dans sa room, un client qui l'a rejointe : tous deux au salon. */
    private suspend fun TestScope.salon(echo: Boolean = false): Triple<FakeBattleServer, RemoteBattleViewModel, RemoteBattleViewModel> {
        val server = FakeBattleServer(echoToSender = echo)
        val host = host(server.newTransport())
        advanceUntilIdle()
        val client = client(server.newTransport())
        advanceUntilIdle()
        return Triple(server, host, client)
    }

    /** Un salon dont la partie est lancée, sur la première question. */
    private suspend fun TestScope.partieLancee(echo: Boolean = false): Triple<FakeBattleServer, RemoteBattleViewModel, RemoteBattleViewModel> {
        val (server, host, client) = salon(echo)
        client.ready(); advanceUntilIdle()
        host.startGame(); advanceUntilIdle()
        return Triple(server, host, client)
    }

    // ---------- Connexion ----------

    @Test
    fun `le host cree sa room et attend un adversaire`() = runTest {
        val server = FakeBattleServer()
        val host = host(server.newTransport())
        assertTrue(host.uiState.value.isConnecting)

        advanceUntilIdle()

        assertFalse(host.uiState.value.isConnecting)
        assertNull(host.uiState.value.errorMessage)
        assertEquals(listOf("salon"), server.openRooms())
        assertEquals(RemotePhase.WAITING_FOR_OPPONENT, host.view!!.phase)
        assertEquals(BattleRole.HOST, host.uiState.value.role)
    }

    @Test
    fun `le client rejoint la room et les deux joueurs se connaissent`() = runTest {
        val (_, host, client) = salon()

        assertEquals(RemotePhase.LOBBY, host.view!!.phase)
        assertEquals(RemotePhase.LOBBY, client.view!!.phase)
        assertEquals("Client-0002", host.view!!.opponentId)
        assertEquals("Hote-0001", client.view!!.opponentId)
    }

    @Test
    fun `un serveur injoignable est signale et la partie ne demarre pas`() = runTest {
        val server = FakeBattleServer()
        val transport = server.newTransport().apply { connectFailure = "Serveur injoignable : timeout" }

        val client = client(transport)
        advanceUntilIdle()

        assertFalse(client.uiState.value.isConnecting)
        assertEquals("Serveur injoignable : timeout", client.uiState.value.errorMessage)
        assertTrue(server.openRooms().isEmpty())
    }

    @Test
    fun `une room pleine est refusee avec le message du serveur`() = runTest {
        val (server, _, _) = salon()

        val troisieme = client(server.newTransport())
        advanceUntilIdle()

        assertTrue(troisieme.uiState.value.errorMessage!!.contains("pleine"))
    }

    // ---------- Partie ----------

    @Test
    fun `le client doit etre pret avant que le host puisse lancer`() = runTest {
        val (_, host, client) = salon()

        host.startGame(); advanceUntilIdle()
        assertEquals(RemotePhase.LOBBY, host.view!!.phase)

        client.ready(); advanceUntilIdle()
        assertEquals(RemotePhase.READY, host.view!!.phase)
        assertEquals(RemotePhase.READY, client.view!!.phase)
    }

    @Test
    fun `le lancement affiche la meme premiere question aux deux joueurs`() = runTest {
        val (_, host, client) = partieLancee()

        assertEquals(RemotePhase.PLAYING, host.view!!.phase)
        assertEquals(RemotePhase.PLAYING, client.view!!.phase)
        assertNotNull(host.view!!.question)
        assertEquals(host.view!!.question, client.view!!.question)
        assertEquals(expected.size, client.view!!.amount)
        assertEquals(expected.first().prompt, client.view!!.question!!.enonce)
        assertEquals(expected.first().choices, client.view!!.question!!.answers)
    }

    @Test
    fun `une partie complete donne les bons scores et le meme resultat des deux cotes`() = runTest {
        val (_, host, client) = partieLancee()

        // Le host répond toujours juste ; le client juste une fois sur deux.
        expected.forEachIndexed { index, question ->
            host.answer(question.correctAnswer)
            client.answer(
                if (index % 2 == 0) question.correctAnswer
                else question.choices[(question.correctIndex + 1) % question.choices.size]
            )
            advanceUntilIdle()
        }

        val clientJuste = (expected.size + 1) / 2
        assertEquals(RemotePhase.FINISHED, host.view!!.phase)
        assertEquals(RemotePhase.FINISHED, client.view!!.phase)
        assertEquals(expected.size, host.view!!.myScore)
        assertEquals(clientJuste, host.view!!.opponentScore)
        assertEquals(clientJuste, client.view!!.myScore)
        assertEquals(expected.size, client.view!!.opponentScore)
        assertEquals(RemoteOutcome.WIN, host.view!!.outcome)
        assertEquals(RemoteOutcome.LOSE, client.view!!.outcome)
    }

    @Test
    fun `la partie va au bout meme si le serveur renvoie chaque message a son emetteur`() = runTest {
        val (_, host, client) = partieLancee(echo = true)

        expected.forEach { question ->
            host.answer(question.correctAnswer)
            client.answer(question.correctAnswer)
            advanceUntilIdle()
        }

        assertEquals(RemotePhase.FINISHED, host.view!!.phase)
        assertEquals(RemoteOutcome.DRAW, host.view!!.outcome)
        assertEquals(RemoteOutcome.DRAW, client.view!!.outcome)
        assertEquals(expected.size, host.view!!.myScore)
    }

    @Test
    fun `les messages partent dans l'ordre du protocole`() = runTest {
        val (server, host, client) = partieLancee()

        host.answer(expected[0].correctAnswer)
        client.answer(expected[0].correctAnswer)
        advanceUntilIdle()

        assertEquals(
            listOf(
                "join", "joinACK", "ready", "start_game", "send_question",
                "submit_answer", "end_question", "send_question",
            ),
            server.kinds,
        )
    }

    @Test
    fun `chaque message envoye est du protocole valide signe par son emetteur`() = runTest {
        val (server, _, _) = partieLancee()

        assertTrue(server.traffic.isNotEmpty())
        server.traffic.forEach { (emetteur, texte) ->
            val decode = ProtocolCodec.decode(texte)
            assertTrue(texte, decode is fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.Decoded.Accepted)
            val recu = (decode as fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.Decoded.Accepted).received
            assertEquals(emetteur, recu.sender)
        }
    }

    @Test
    fun `un texte qui n'est pas du protocole est ignore`() = runTest {
        val server = FakeBattleServer()
        val transport = server.newTransport()
        val host = host(transport)
        advanceUntilIdle()
        val avant = host.view

        transport.injectIncoming("quelqu'un", "salut tout le monde")
        transport.injectIncoming("quelqu'un", """{"version": 9, "kind": "join", "payload": {}}""")
        advanceUntilIdle()

        assertEquals(avant, host.view)
        assertNull(host.uiState.value.errorMessage)
    }

    // ---------- Départs et pannes ----------

    @Test
    fun `le client qui quitte previent le host et ferme sa connexion`() = runTest {
        val (server, host, client) = partieLancee()
        var termine = false

        client.leave { termine = true }
        advanceUntilIdle()

        assertTrue(termine)
        assertEquals(RemotePhase.ABANDONED, client.view!!.phase)
        assertEquals(RemotePhase.ABANDONED, host.view!!.phase)
        assertEquals("leave", server.kinds.last())
        assertEquals(1, server.membersOf("salon"))
    }

    @Test
    fun `quitter apres la fin n'abandonne rien`() = runTest {
        val (server, host, client) = partieLancee()
        expected.forEach { question ->
            host.answer(question.correctAnswer)
            client.answer(question.correctAnswer)
            advanceUntilIdle()
        }

        client.leave {}
        advanceUntilIdle()

        assertEquals(RemotePhase.FINISHED, host.view!!.phase)
        assertEquals(RemoteOutcome.DRAW, host.view!!.outcome)
        assertFalse(server.kinds.contains("leave"))
    }

    @Test
    fun `quitter pendant la connexion ne laisse pas de room ouverte`() = runTest {
        val server = FakeBattleServer()
        val host = host(server.newTransport())

        host.leave {}
        advanceUntilIdle()

        assertTrue(server.openRooms().isEmpty())
    }

    @Test
    fun `une connexion perdue en cours de partie est signalee`() = runTest {
        val server = FakeBattleServer()
        val transport = server.newTransport()
        val host = host(transport)
        advanceUntilIdle()

        transport.dropConnection()
        advanceUntilIdle()

        assertEquals("Connexion au serveur perdue.", host.uiState.value.errorMessage)
    }

    @Test
    fun `une deconnexion apres la fin de partie n'est pas une erreur`() = runTest {
        val server = FakeBattleServer()
        val hostTransport = server.newTransport()
        val host = host(hostTransport)
        advanceUntilIdle()
        val client = client(server.newTransport())
        advanceUntilIdle()
        client.ready(); advanceUntilIdle()
        host.startGame(); advanceUntilIdle()
        expected.forEach { question ->
            host.answer(question.correctAnswer)
            client.answer(question.correctAnswer)
            advanceUntilIdle()
        }

        hostTransport.dropConnection()
        advanceUntilIdle()

        assertNull(host.uiState.value.errorMessage)
    }

    @Test
    fun `un envoi refuse par le serveur est signale`() = runTest {
        val server = FakeBattleServer()
        val host = host(server.newTransport())
        advanceUntilIdle()
        val transportClient = server.newTransport()
        val client = client(transportClient)
        advanceUntilIdle()
        assertEquals(RemotePhase.LOBBY, client.view!!.phase)

        transportClient.sendFailure = "Message refusé : trop long"
        client.ready(); advanceUntilIdle()

        assertEquals("Message refusé : trop long", client.uiState.value.errorMessage)
        assertEquals(RemotePhase.LOBBY, host.view!!.phase)
    }

    @Test
    fun `un client ne peut pas lancer la partie ni un host se declarer pret`() = runTest {
        val (_, host, client) = salon()

        client.startGame(); host.ready(); advanceUntilIdle()

        assertEquals(RemotePhase.LOBBY, host.view!!.phase)
        assertEquals(RemotePhase.LOBBY, client.view!!.phase)
    }
}
