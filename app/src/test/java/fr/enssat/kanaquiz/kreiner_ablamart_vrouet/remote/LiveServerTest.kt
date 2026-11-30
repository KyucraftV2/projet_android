package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote

import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Vérifie le transport **contre le vrai serveur** de l'enseignant.
 *
 * Ces tests ne se lancent que si deux conditions sont réunies, pour qu'un
 * `./gradlew test` ordinaire ne dépende jamais du réseau ni d'un compte :
 *
 * 1. `battle.clientId` et `battle.clientSecret` sont dans `local.properties` ;
 * 2. la variable d'environnement `KANAQUIZ_LIVE=1` est positionnée.
 *
 * ```
 * KANAQUIZ_LIVE=1 ./gradlew :app:testDebugUnitTest --tests '*LiveServerTest'
 * ```
 *
 * Chaque test ouvre ses propres connexions et les ferme ; les rooms portent un
 * nom unique pour ne pas gêner d'autres élèves sur le même serveur.
 */
class LiveServerTest {

    private fun requireLive() {
        assumeTrue("KANAQUIZ_LIVE=1 requis", System.getenv("KANAQUIZ_LIVE") == "1")
        assumeTrue(
            "battle.clientId / battle.clientSecret absents de local.properties",
            BuildConfig.BATTLE_CLIENT_ID.isNotBlank() && BuildConfig.BATTLE_CLIENT_SECRET.isNotBlank(),
        )
    }

    private fun transport() = SocketIoBattleTransport(
        BuildConfig.BATTLE_SERVER_URL,
        BuildConfig.BATTLE_CLIENT_ID,
        BuildConfig.BATTLE_CLIENT_SECRET,
    )

    private fun uniqueRoom() = "kanaquiz-test-${System.currentTimeMillis()}"

    @Test
    fun `de mauvais identifiants sont refuses avec un message clair`(): Unit = runBlocking(Dispatchers.IO) {
        assumeTrue("KANAQUIZ_LIVE=1 requis", System.getenv("KANAQUIZ_LIVE") == "1")
        val transport = SocketIoBattleTransport(BuildConfig.BATTLE_SERVER_URL, "inconnu", "faux")

        val erreur = runCatching { transport.connect() }.exceptionOrNull()

        assertTrue(erreur is TransportException)
        assertTrue(erreur!!.message!!.contains("Identifiants refusés"))
        assertEquals(ConnectionState.DISCONNECTED, transport.connection.value)
    }

    @Test
    fun `la connexion aboutit et les rooms sont listees`(): Unit = runBlocking(Dispatchers.IO) {
        requireLive()
        val transport = transport()
        try {
            transport.connect()

            assertEquals(ConnectionState.CONNECTED, transport.connection.value)
            // Le contenu dépend des autres élèves ; on vérifie que l'appel aboutit.
            transport.rooms()
        } finally {
            transport.disconnect()
        }
    }

    @Test
    fun `une room creee apparait dans la liste et un message y circule`(): Unit = runBlocking(Dispatchers.IO) {
        requireLive()
        val room = uniqueRoom()
        val host = transport()
        val client = transport()
        try {
            host.connect()
            host.joinRoom("live-host", room)
            assertTrue(room in host.rooms())

            client.connect()
            client.joinRoom("live-client", room)

            // Un vrai message du protocole, de bout en bout par le serveur.
            val texte = ProtocolCodec.encode(
                BattleMessage.Join("live-client", 1), "live-client", ProtocolCodec.timestampOf(0),
            )
            client.send(texte)

            val recu = withTimeout(10_000) {
                host.incoming.first { it.text == texte }
            }
            val decode = ProtocolCodec.decode(recu.text) as Decoded.Accepted
            assertEquals(BattleMessage.Join("live-client", 1), decode.received.message)
        } finally {
            host.disconnect()
            client.disconnect()
        }
    }

    @Test
    fun `une room a deux joueurs n'est plus listee`(): Unit = runBlocking(Dispatchers.IO) {
        requireLive()
        val room = uniqueRoom()
        val host = transport()
        val client = transport()
        val observateur = transport()
        try {
            host.connect()
            host.joinRoom("live-host", room)
            client.connect()
            client.joinRoom("live-client", room)

            observateur.connect()
            assertTrue("la room pleine ne doit pas être listée", room !in observateur.rooms())
        } finally {
            host.disconnect()
            client.disconnect()
            observateur.disconnect()
        }
    }
}
