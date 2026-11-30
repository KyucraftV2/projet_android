package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote

import io.socket.client.Ack
import io.socket.client.IO
import io.socket.client.Socket
import io.socket.emitter.Emitter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Le transport réel : le serveur de l'enseignant, qui parle **Socket.IO** et
 * non du WebSocket brut. Ce que dit son client web (`/index.js`) :
 *
 * 1. `POST /auth/login` avec `{username, password}` rend `{token}` ;
 * 2. la socket s'ouvre en `websocket` avec `auth: {token}` ;
 * 3. `getRooms` (avec accusé) rend la liste des rooms ;
 * 4. `signin {user, room}` rejoint ou crée une room, avec un accusé
 *    `(erreur, historique)` ;
 * 5. `sendMessage <texte>` envoie un texte, `message {user, text}` en reçoit.
 *
 * Le `username` et le `password` du login sont le `clientID` et le
 * `clientSecret` de l'application, fournis par l'enseignant.
 *
 * La reconnexion automatique est coupée : un client qui se reconnecte a
 * perdu sa room côté serveur, et une partie reprise à moitié serait pire
 * qu'une partie signalée comme interrompue.
 */
class SocketIoBattleTransport(
    private val serverUrl: String,
    private val clientId: String,
    private val clientSecret: String,
) : BattleTransport {

    private val _connection = MutableStateFlow(ConnectionState.DISCONNECTED)
    override val connection: StateFlow<ConnectionState> = _connection.asStateFlow()

    // Les callbacks de la socket arrivent sur ses propres threads : le tampon
    // évite de perdre un message si le collecteur est un instant occupé.
    private val _incoming = MutableSharedFlow<IncomingMessage>(extraBufferCapacity = 256)
    override val incoming: SharedFlow<IncomingMessage> = _incoming.asSharedFlow()

    private var socket: Socket? = null

    override suspend fun connect() {
        if (socket?.connected() == true) return
        if (clientId.isBlank() || clientSecret.isBlank()) {
            throw TransportException(MISSING_CREDENTIALS)
        }

        _connection.value = ConnectionState.CONNECTING
        try {
            val token = login()
            openSocket(token)
            _connection.value = ConnectionState.CONNECTED
        } catch (error: Throwable) {
            _connection.value = ConnectionState.DISCONNECTED
            socket?.let { it.off(); it.disconnect() }
            socket = null
            if (error is CancellationException || error is TransportException) throw error
            throw TransportException("Connexion impossible : ${error.message ?: error.javaClass.simpleName}", error)
        }
    }

    override suspend fun rooms(): List<String> {
        val args = emitWithAck("getRooms", emptyArray())
        return roomNamesOf(args.firstOrNull())
    }

    override suspend fun joinRoom(user: String, room: String) {
        val request = JSONObject().put("user", user).put("room", room)
        val args = emitWithAck("signin", arrayOf(request))
        // L'accusé est `(erreur, historique)`. L'historique des messages
        // passés de la room est ignoré : il ne contient pas notre partie.
        errorOf(args)?.let { throw TransportException("Room refusée : $it") }
    }

    override suspend fun send(text: String) {
        val args = emitWithAck("sendMessage", arrayOf(text))
        errorOf(args)?.let { throw TransportException("Message refusé : $it") }
    }

    override fun disconnect() {
        socket?.let {
            it.off()
            it.disconnect()
        }
        socket = null
        _connection.value = ConnectionState.DISCONNECTED
    }

    // ---------- Identification ----------

    private suspend fun login(): String = withContext(Dispatchers.IO) {
        val connection = URL("${serverUrl.trimEnd('/')}/auth/login").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.doOutput = true
            connection.setRequestProperty("content-type", "application/json")
            connection.setRequestProperty("accept", "application/json")
            val body = buildJsonObject {
                put("username", clientId)
                put("password", clientSecret)
            }.toString()
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }

            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            parseLoginResponse(status, response)
        } catch (error: IOException) {
            throw TransportException("Serveur injoignable : ${error.message ?: "erreur réseau"}", error)
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun openSocket(token: String) {
        val options = IO.Options.builder()
            .setTransports(arrayOf("websocket"))
            .setAuth(mapOf("token" to token))
            .setReconnection(false)
            .setForceNew(true)
            .build()
        val newSocket = IO.socket(URI.create(serverUrl), options)
        socket = newSocket

        newSocket.on("message", Emitter.Listener { args ->
            readMessage(args.firstOrNull())?.let { _incoming.tryEmit(it) }
        })
        newSocket.on(Socket.EVENT_DISCONNECT, Emitter.Listener {
            if (socket === newSocket) _connection.value = ConnectionState.DISCONNECTED
        })

        try {
            withTimeout(TIMEOUT_MS.toLong()) {
                suspendCancellableCoroutine<Unit> { continuation ->
                    newSocket.once(Socket.EVENT_CONNECT, Emitter.Listener {
                        if (continuation.isActive) continuation.resume(Unit)
                    })
                    newSocket.once(Socket.EVENT_CONNECT_ERROR, Emitter.Listener { args ->
                        if (continuation.isActive) {
                            continuation.resumeWithException(
                                TransportException(connectErrorMessage(args.firstOrNull()))
                            )
                        }
                    })
                    continuation.invokeOnCancellation { newSocket.off() }
                    newSocket.connect()
                }
            }
        } catch (timeout: TimeoutCancellationException) {
            throw TransportException("Le serveur ne répond pas.", timeout)
        }
    }

    /** Émet [event] et attend l'accusé du serveur ; rend les arguments de cet accusé. */
    private suspend fun emitWithAck(event: String, payload: Array<Any>): Array<Any?> {
        val current = socket?.takeIf { it.connected() }
            ?: throw TransportException("Connexion au serveur perdue.")
        return try {
            withTimeout(TIMEOUT_MS.toLong()) {
                suspendCancellableCoroutine<Array<Any?>> { continuation ->
                    current.emit(event, payload, Ack { args ->
                        if (continuation.isActive) continuation.resume(args.map { it }.toTypedArray())
                    })
                }
            }
        } catch (timeout: TimeoutCancellationException) {
            throw TransportException("Le serveur n'a pas répondu à « $event ».", timeout)
        }
    }

    companion object {

        private const val TIMEOUT_MS = 15_000

        const val MISSING_CREDENTIALS =
            "Identifiants du serveur absents : ajoutez battle.clientId et " +
                "battle.clientSecret dans local.properties, puis recompilez."

        private val json = Json { ignoreUnknownKeys = true }

        /**
         * Le jeton d'une réponse de `/auth/login`.
         *
         * Un refus rend `403 {"error":"Not Authorised"}` : on le traduit en
         * message lisible plutôt que de montrer du JSON.
         */
        internal fun parseLoginResponse(status: Int, body: String): String {
            if (status in 200..299) {
                val token = try {
                    (json.parseToJsonElement(body) as? JsonObject)
                        ?.get("token")?.let { it as? JsonPrimitive }
                        ?.takeIf { it.isString }?.content
                } catch (error: SerializationException) {
                    null
                }
                return token?.takeIf { it.isNotBlank() }
                    ?: throw TransportException("Réponse du serveur inattendue : pas de jeton.")
            }
            throw TransportException(
                when (status) {
                    401, 403 ->
                        "Identifiants refusés par le serveur (clientID ou clientSecret incorrect)."
                    else -> "Le serveur a répondu $status à l'identification."
                }
            )
        }

        /** Les noms de rooms d'un accusé `getRooms`, quelle que soit la forme reçue. */
        internal fun roomNamesOf(value: Any?): List<String> = when (value) {
            is JSONArray -> (0 until value.length()).mapNotNull { index ->
                value.opt(index)?.takeIf { it != JSONObject.NULL }?.toString()
            }
            is Collection<*> -> value.mapNotNull { it?.toString() }
            else -> emptyList()
        }

        /**
         * L'erreur d'un accusé `(erreur, …)`, `null` si tout s'est bien passé.
         *
         * Le serveur répond sans erreur par un premier argument absent, `null`
         * ou `JSONObject.NULL` selon la version de la bibliothèque.
         */
        internal fun errorOf(args: Array<Any?>): String? {
            val first = args.firstOrNull() ?: return null
            if (first == JSONObject.NULL) return null
            if (first is JSONObject) return first.optString("message").ifBlank { first.toString() }
            return first.toString().takeIf { it.isNotBlank() }
        }

        /** Le message `{user, text}` reçu, `null` si ce n'en est pas un. */
        internal fun readMessage(value: Any?): IncomingMessage? {
            val message = value as? JSONObject ?: return null
            val text = message.optString("text", "").takeIf { message.has("text") } ?: return null
            return IncomingMessage(user = message.optString("user", ""), text = text)
        }

        private fun connectErrorMessage(error: Any?): String {
            val detail = when (error) {
                is JSONObject -> error.optString("message").ifBlank { error.toString() }
                is Throwable -> error.message
                else -> error?.toString()
            }.orEmpty()
            return if (detail.contains("auth", ignoreCase = true) ||
                detail.contains("unauthor", ignoreCase = true)
            ) {
                "Le serveur a refusé la connexion : identifiants invalides."
            } else {
                "Connexion au serveur impossible${if (detail.isBlank()) "." else " : $detail"}"
            }
        }
    }
}
