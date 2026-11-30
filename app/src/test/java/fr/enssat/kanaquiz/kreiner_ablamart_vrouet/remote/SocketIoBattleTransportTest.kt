package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Vérifie ce que le transport réel fait *sans réseau* : lire les réponses du
 * serveur et refuser de démarrer sans identifiants. La connexion elle-même est
 * vérifiée par [LiveServerTest].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SocketIoBattleTransportTest {

    private val parse = SocketIoBattleTransport.Companion::parseLoginResponse

    private fun refus(block: () -> Unit): TransportException =
        runCatching(block).exceptionOrNull() as TransportException

    // ---------- Identification ----------

    @Test
    fun `le jeton est lu dans la reponse du login`() {
        assertEquals("abc.def", parse(200, """{"token":"abc.def"}"""))
    }

    @Test
    fun `les champs en plus dans la reponse du login sont ignores`() {
        assertEquals("t", parse(200, """{"token":"t","expires":3600}"""))
    }

    @Test
    fun `un refus 403 donne un message sur les identifiants, pas du JSON`() {
        // La réponse réelle du serveur à un mauvais login.
        val erreur = refus { parse(403, """{"error":"Not Authorised"}""") }

        assertTrue(erreur.message!!.contains("Identifiants refusés"))
        assertTrue(!erreur.message!!.contains("{"))
    }

    @Test
    fun `un refus 401 est traite comme un 403`() {
        assertTrue(refus { parse(401, "") }.message!!.contains("Identifiants refusés"))
    }

    @Test
    fun `une autre erreur du serveur donne son code`() {
        assertTrue(refus { parse(500, "") }.message!!.contains("500"))
    }

    @Test
    fun `une reponse 200 sans jeton est refusee`() {
        listOf("""{}""", """{"token":""}""", """{"token":42}""", "pas du json", "").forEach {
            assertTrue(it, refus { parse(200, it) }.message!!.contains("pas de jeton"))
        }
    }

    // ---------- Rooms ----------

    @Test
    fun `la liste des rooms est lue depuis un tableau JSON`() {
        val rooms = SocketIoBattleTransport.roomNamesOf(JSONArray(listOf("salon", "kanji-1")))

        assertEquals(listOf("salon", "kanji-1"), rooms)
    }

    @Test
    fun `une liste de rooms vide ou inattendue donne aucune room`() {
        assertEquals(emptyList<String>(), SocketIoBattleTransport.roomNamesOf(JSONArray()))
        assertEquals(emptyList<String>(), SocketIoBattleTransport.roomNamesOf(null))
        assertEquals(emptyList<String>(), SocketIoBattleTransport.roomNamesOf("autre chose"))
    }

    @Test
    fun `les valeurs nulles d'une liste de rooms sont ecartees`() {
        val rooms = SocketIoBattleTransport.roomNamesOf(
            JSONArray().put("a").put(JSONObject.NULL).put("b")
        )

        assertEquals(listOf("a", "b"), rooms)
    }

    // ---------- Accusés ----------

    @Test
    fun `un accuse sans erreur est un succes, quelle que soit la facon de l'ecrire`() {
        assertNull(SocketIoBattleTransport.errorOf(emptyArray()))
        assertNull(SocketIoBattleTransport.errorOf(arrayOf(null)))
        assertNull(SocketIoBattleTransport.errorOf(arrayOf(JSONObject.NULL, JSONObject())))
        assertNull(SocketIoBattleTransport.errorOf(arrayOf("")))
    }

    @Test
    fun `une erreur textuelle est rendue telle quelle`() {
        assertEquals("Room full", SocketIoBattleTransport.errorOf(arrayOf("Room full")))
    }

    @Test
    fun `une erreur sous forme d'objet rend son message`() {
        val erreur = JSONObject().put("message", "Username taken")

        assertEquals("Username taken", SocketIoBattleTransport.errorOf(arrayOf(erreur)))
    }

    // ---------- Messages reçus ----------

    @Test
    fun `un message de la room est lu avec son auteur et son texte`() {
        val brut = JSONObject().put("user", "player1").put("text", """{"kind":"ready"}""")

        val message = SocketIoBattleTransport.readMessage(brut)

        assertEquals(IncomingMessage("player1", """{"kind":"ready"}"""), message)
    }

    @Test
    fun `un evenement sans texte n'est pas un message`() {
        assertNull(SocketIoBattleTransport.readMessage(JSONObject().put("user", "x")))
        assertNull(SocketIoBattleTransport.readMessage("texte"))
        assertNull(SocketIoBattleTransport.readMessage(null))
    }

    // ---------- Démarrage ----------

    @Test
    fun `sans identifiants la connexion explique ce qu'il manque`() = runTest {
        val transport = SocketIoBattleTransport("https://example.invalid", clientId = "", clientSecret = "")

        val erreur = runCatching { transport.connect() }.exceptionOrNull()

        assertTrue(erreur is TransportException)
        assertTrue(erreur!!.message!!.contains("local.properties"))
        assertEquals(ConnectionState.DISCONNECTED, transport.connection.value)
    }

    @Test
    fun `envoyer sans etre connecte est refuse proprement`() = runTest {
        val transport = SocketIoBattleTransport("https://example.invalid", "id", "secret")

        val erreur = runCatching { transport.send("bonjour") }.exceptionOrNull()

        assertTrue(erreur is TransportException)
    }
}
