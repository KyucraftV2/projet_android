package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Un serveur de battle en mémoire, pour tester les ViewModels sans réseau.
 *
 * Il imite ce qu'on sait du vrai : des rooms, deux joueurs au plus par room, une
 * liste qui n'affiche que les rooms qui peuvent encore accueillir quelqu'un, et
 * un message envoyé qui arrive aux joueurs de la room.
 *
 * @param echoToSender renvoie aussi chaque message à son émetteur. On ne sait
 *   pas si le vrai serveur le fait : les tests jouent les deux cas.
 */
internal class FakeBattleServer(private val echoToSender: Boolean = false) {

    private val rooms = linkedMapOf<String, MutableList<Endpoint>>()

    /** Tout ce qui a été envoyé, dans l'ordre : (nom de l'émetteur, texte). */
    val traffic = mutableListOf<Pair<String, String>>()

    /** Les types (`kind`) des messages du protocole envoyés, dans l'ordre. */
    val kinds: List<String>
        get() = traffic.mapNotNull { (_, text) ->
            (ProtocolCodec.decode(text) as? Decoded.Accepted)?.received?.message?.kind
        }

    fun openRooms(): List<String> = rooms.filterValues { it.size < 2 }.keys.toList()

    fun membersOf(room: String): Int = rooms[room]?.size ?: 0

    fun newTransport(): Endpoint = Endpoint()

    inner class Endpoint : BattleTransport {

        private val _connection = MutableStateFlow(ConnectionState.DISCONNECTED)
        override val connection: StateFlow<ConnectionState> = _connection.asStateFlow()

        private val _incoming = MutableSharedFlow<IncomingMessage>(extraBufferCapacity = 256)
        override val incoming: SharedFlow<IncomingMessage> = _incoming.asSharedFlow()

        /** Fait échouer `connect` avec ce message, pour tester le cas serveur injoignable. */
        var connectFailure: String? = null

        /** Fait refuser `send` avec ce message. */
        var sendFailure: String? = null

        var connectCount = 0
            private set

        private var user: String? = null
        private var room: String? = null

        override suspend fun connect() {
            connectCount++
            connectFailure?.let { throw TransportException(it) }
            _connection.value = ConnectionState.CONNECTED
        }

        override suspend fun rooms(): List<String> {
            check(_connection.value == ConnectionState.CONNECTED) { "non connecté" }
            return openRooms()
        }

        override suspend fun joinRoom(user: String, room: String) {
            val members = rooms.getOrPut(room) { mutableListOf() }
            if (members.size >= 2) throw TransportException("Room refusée : la room est pleine")
            members += this
            this.user = user
            this.room = room
        }

        override suspend fun send(text: String) {
            sendFailure?.let { throw TransportException(it) }
            val sender = user ?: throw TransportException("Pas dans une room")
            traffic += sender to text
            rooms[room]?.forEach { member ->
                if (member !== this || echoToSender) {
                    member._incoming.tryEmit(IncomingMessage(sender, text))
                }
            }
        }

        override fun disconnect() {
            room?.let { name ->
                rooms[name]?.remove(this)
                if (rooms[name].isNullOrEmpty()) rooms.remove(name)
            }
            room = null
            _connection.value = ConnectionState.DISCONNECTED
        }

        /** Simule une coupure réseau : la connexion tombe sans que le joueur l'ait voulu. */
        fun dropConnection() {
            _connection.value = ConnectionState.DISCONNECTED
        }

        /** Fait arriver un texte quelconque, comme s'il venait de la room. */
        fun injectIncoming(from: String, text: String) {
            _incoming.tryEmit(IncomingMessage(from, text))
        }
    }
}
