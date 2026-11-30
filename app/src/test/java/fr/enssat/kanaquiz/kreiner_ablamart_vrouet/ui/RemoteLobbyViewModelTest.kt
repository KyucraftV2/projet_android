package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.ui

import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.data.JapaneseData
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.data.JapaneseDataSource
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.QuizQuestionType
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.TestJapaneseData
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.BattleRole
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.FakeBattleServer
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

/** Vérifie le lobby : connexion, rooms ouvertes, création et jonction. */
@OptIn(ExperimentalCoroutinesApi::class)
class RemoteLobbyViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private class FakeDataSource(private val data: JapaneseData) : JapaneseDataSource {
        override suspend fun load(): JapaneseData = data
    }

    private val data = FakeDataSource(TestJapaneseData.real)

    private fun lobby(transport: FakeBattleServer.Endpoint) =
        RemoteLobbyViewModel(transport, data, Random(7))

    /** Ouvre une room occupée par un seul joueur, donc visible dans la liste. */
    private suspend fun FakeBattleServer.ouvre(room: String) {
        newTransport().joinRoom("autre-0001", room)
    }

    // ---------- Chargement ----------

    @Test
    fun `le lobby se connecte et liste les rooms ouvertes triees`() = runTest {
        val server = FakeBattleServer()
        server.ouvre("zebre"); server.ouvre("alpha")

        val vm = lobby(server.newTransport())
        assertTrue(vm.uiState.value.isLoading)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertTrue(state.isOnline)
        assertEquals(listOf("alpha", "zebre"), state.rooms)
    }

    @Test
    fun `une room a deux joueurs n'est pas proposee`() = runTest {
        val server = FakeBattleServer()
        server.ouvre("libre")
        server.ouvre("pleine")
        server.newTransport().joinRoom("second-0002", "pleine")

        val vm = lobby(server.newTransport())
        advanceUntilIdle()

        assertEquals(listOf("libre"), vm.uiState.value.rooms)
    }

    @Test
    fun `les grades proposes sont ceux du jeu de donnees`() = runTest {
        val vm = lobby(FakeBattleServer().newTransport())
        advanceUntilIdle()

        // Le jeu de données ne contient ni grade 7 ni grade 9.
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 8), vm.uiState.value.availableGrades)
        assertEquals(1, vm.uiState.value.grade)
    }

    @Test
    fun `un serveur injoignable est signale et on peut reessayer`() = runTest {
        val transport = FakeBattleServer().newTransport().apply { connectFailure = "Serveur injoignable" }
        val vm = lobby(transport)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isOnline)
        assertEquals("Serveur injoignable", vm.uiState.value.errorMessage)

        transport.connectFailure = null
        vm.refresh()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isOnline)
        assertNull(vm.uiState.value.errorMessage)
    }

    @Test
    fun `une actualisation pendant le chargement ne reconnecte pas une seconde fois`() = runTest {
        val transport = FakeBattleServer().newTransport()
        val vm = lobby(transport)

        // L'écran redemande une actualisation à sa reprise, juste après sa création.
        vm.refresh()
        vm.refresh()
        advanceUntilIdle()

        assertEquals(1, transport.connectCount)
    }

    @Test
    fun `actualiser relit les rooms apparues entre temps`() = runTest {
        val server = FakeBattleServer()
        val vm = lobby(server.newTransport())
        advanceUntilIdle()
        assertTrue(vm.uiState.value.rooms.isEmpty())

        server.ouvre("nouvelle")
        vm.refresh()
        advanceUntilIdle()

        assertEquals(listOf("nouvelle"), vm.uiState.value.rooms)
    }

    // ---------- Création ----------

    private fun FakeBattleServer.lobbyPret() = lobby(newTransport())

    @Test
    fun `creer une room valide donne la destination du host`() = runTest {
        val vm = FakeBattleServer().lobbyPret()
        advanceUntilIdle()
        vm.setPseudo("  Killian  ")
        vm.setRoomName("kanji-1")
        vm.selectGrade(3)
        vm.selectQuestionType(QuizQuestionType.MEANING_TO_CHARACTER)
        var destination: Destination.RemoteBattle? = null

        vm.create(selfGrade = 4) { destination = it }
        advanceUntilIdle()

        val route = destination!!
        assertEquals(BattleRole.HOST, route.role)
        assertEquals("kanji-1", route.room)
        assertTrue(route.user.matches(Regex("Killian-[0-9a-f]{4}")))
        assertEquals(4, route.selfGrade)
        assertEquals(3, route.grade)
        assertEquals(QuizQuestionType.MEANING_TO_CHARACTER, route.questionType)
    }

    @Test
    fun `sans pseudo on ne peut ni creer ni rejoindre`() = runTest {
        val vm = FakeBattleServer().lobbyPret()
        advanceUntilIdle()
        vm.setRoomName("salon")
        var lance = false

        vm.create(1) { lance = true }
        advanceUntilIdle()
        assertEquals("Choisissez un pseudo.", vm.uiState.value.formError)

        vm.setPseudo("   ")
        vm.join("autre", 1) { lance = true }

        assertFalse(lance)
        assertEquals("Choisissez un pseudo.", vm.uiState.value.formError)
    }

    @Test
    fun `sans nom de room on ne peut pas creer`() = runTest {
        val vm = FakeBattleServer().lobbyPret()
        advanceUntilIdle()
        vm.setPseudo("Killian")
        var lance = false

        vm.create(1) { lance = true }
        advanceUntilIdle()
        assertFalse(lance)
        assertNotNull(vm.uiState.value.formError)

        vm.setRoomName("x".repeat(RemoteLobbyViewModel.MAX_ROOM_LENGTH + 1))
        vm.create(1) { lance = true }
        advanceUntilIdle()
        assertFalse(lance)
    }

    @Test
    fun `on ne cree pas une room dont le nom est deja pris`() = runTest {
        val server = FakeBattleServer()
        server.ouvre("salon")
        val vm = server.lobbyPret()
        advanceUntilIdle()
        vm.setPseudo("Killian")
        vm.setRoomName("salon")
        var lance = false

        vm.create(1) { lance = true }
        advanceUntilIdle()

        assertFalse(lance)
        assertTrue(vm.uiState.value.formError!!.contains("déjà"))
    }

    @Test
    fun `la liste est relue avant de creer pour voir une room prise entre temps`() = runTest {
        val server = FakeBattleServer()
        val vm = server.lobbyPret()
        advanceUntilIdle()
        vm.setPseudo("Killian")
        vm.setRoomName("salon")
        // La room apparaît après l'affichage du lobby, sans actualisation.
        server.ouvre("salon")
        var lance = false

        vm.create(1) { lance = true }
        advanceUntilIdle()

        assertFalse(lance)
    }

    @Test
    fun `modifier un champ efface l'erreur du formulaire`() = runTest {
        val vm = FakeBattleServer().lobbyPret()
        advanceUntilIdle()
        vm.create(1) {}
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.formError)

        vm.setPseudo("K")

        assertNull(vm.uiState.value.formError)
    }

    @Test
    fun `seuls les deux sens du protocole sont acceptes`() = runTest {
        val vm = FakeBattleServer().lobbyPret()
        advanceUntilIdle()

        vm.selectQuestionType(QuizQuestionType.CHARACTER_TO_READING)

        assertEquals(QuizQuestionType.CHARACTER_TO_MEANING, vm.uiState.value.questionType)
    }

    // ---------- Jonction ----------

    @Test
    fun `rejoindre une room donne la destination du client`() = runTest {
        val vm = FakeBattleServer().lobbyPret()
        advanceUntilIdle()
        vm.setPseudo("Marie")
        var destination: Destination.RemoteBattle? = null

        vm.join("salon", selfGrade = 2) { destination = it }

        val route = destination!!
        assertEquals(BattleRole.CLIENT, route.role)
        assertEquals("salon", route.room)
        assertEquals(2, route.selfGrade)
        assertTrue(route.user.startsWith("Marie-"))
    }

    @Test
    fun `deux joueurs au meme pseudo ont des identifiants differents`() = runTest {
        val a = FakeBattleServer().lobbyPret().apply { setPseudo("Killian") }
        val b = lobby(FakeBattleServer().newTransport(), Random(99)).apply { setPseudo("Killian") }
        var idA = ""
        var idB = ""

        a.join("x", 1) { idA = it.user }
        b.join("x", 1) { idB = it.user }

        assertTrue(idA != idB)
    }

    private fun lobby(transport: FakeBattleServer.Endpoint, random: Random) =
        RemoteLobbyViewModel(transport, data, random)
}
