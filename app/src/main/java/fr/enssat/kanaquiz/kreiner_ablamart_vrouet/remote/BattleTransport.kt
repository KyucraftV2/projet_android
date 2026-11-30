package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote

import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/** Un texte reçu dans la room, avec le nom d'utilisateur que le serveur lui associe. */
data class IncomingMessage(val user: String, val text: String)

/** L'état de la connexion au serveur. */
enum class ConnectionState { DISCONNECTED, CONNECTING, CONNECTED }

/**
 * Un échec de communication avec le serveur, dont le message peut être montré
 * à l'utilisateur tel quel.
 */
class TransportException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Le lien avec le serveur de battle : se connecter, lister les rooms, en
 * rejoindre une, échanger du texte.
 *
 * C'est une interface pour que les ViewModels se testent avec un faux serveur
 * en mémoire : le vrai ([SocketIoBattleTransport]) a besoin du réseau et d'un
 * compte. Le transport ne connaît rien du protocole de jeu : il transporte des
 * **chaînes**, que [ProtocolCodec] sait lire et écrire.
 */
interface BattleTransport {

    val connection: StateFlow<ConnectionState>

    /**
     * Les textes reçus dans la room rejointe.
     *
     * Le serveur peut renvoyer à l'émetteur ses propres messages : c'est aux
     * machines d'état de s'ignorer elles-mêmes.
     */
    val incoming: SharedFlow<IncomingMessage>

    /**
     * Ouvre la connexion : identification auprès du serveur, puis socket.
     * Sans effet si elle est déjà ouverte.
     *
     * @throws TransportException si l'identification est refusée, si les
     *   identifiants manquent ou si le serveur est injoignable.
     */
    suspend fun connect()

    /** Les noms des rooms qui peuvent encore accueillir un joueur. */
    suspend fun rooms(): List<String>

    /**
     * Rejoint la room [room] sous le nom [user], en la créant si elle
     * n'existe pas.
     *
     * @throws TransportException si le serveur refuse (room pleine, nom pris…).
     */
    suspend fun joinRoom(user: String, room: String)

    /**
     * Envoie [text] aux autres joueurs de la room, et attend que le serveur
     * l'ait accepté.
     *
     * @throws TransportException si le serveur refuse ou si la connexion est coupée.
     */
    suspend fun send(text: String)

    /** Ferme la connexion, ce qui fait quitter la room. */
    fun disconnect()
}
