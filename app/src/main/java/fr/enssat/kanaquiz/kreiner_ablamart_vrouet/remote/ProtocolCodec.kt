package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Un message décodé, avec ce que porte son enveloppe. */
data class ReceivedMessage(
    /** L'identifiant du joueur émetteur (champ `user` de l'enveloppe). */
    val sender: String,
    /** La date d'émission, telle qu'envoyée : chaîne ISO 8601 en UTC. */
    val timestamp: String,
    val message: BattleMessage,
)

/** Pourquoi un texte reçu n'a pas pu être lu comme un message du protocole. */
enum class RejectReason {
    /** Ce n'est pas du JSON, ou pas un objet JSON. */
    INVALID_JSON,

    /** L'objet JSON n'a pas la forme d'une enveloppe (champ absent ou mal typé). */
    INVALID_ENVELOPE,

    /** La version du protocole n'est pas celle que l'on parle. */
    UNSUPPORTED_VERSION,

    /** Le `kind` n'est pas l'un des neuf types du protocole. */
    UNKNOWN_KIND,

    /** Le `kind` est connu mais son `payload` ne correspond pas. */
    INVALID_PAYLOAD,
}

/** Le résultat du décodage d'un texte reçu : un message, ou le motif du refus. */
sealed interface Decoded {

    data class Accepted(val received: ReceivedMessage) : Decoded

    /**
     * Le texte est ignoré.
     *
     * Le protocole ne dit pas quoi faire d'un message invalide (point ouvert de
     * la section 8) ; la proposition retenue est de l'ignorer sans casser la
     * partie, un salon pouvant voir passer autre chose que nos messages.
     */
    data class Rejected(val reason: RejectReason, val detail: String) : Decoded
}

/**
 * Passe des [BattleMessage] au texte JSON échangé sur le serveur, et inversement.
 *
 * Le format est celui de `regleProtocole.md` :
 *
 * ```json
 * { "version": 1, "kind": "ready", "payload": {},
 *   "timestamp": "2026-11-30T10:30:00Z", "user": "player2" }
 * ```
 *
 * Tout le format est concentré ici : si les groupes se mettent d'accord sur un
 * autre nommage ou une autre date, c'est le seul fichier à toucher. La classe
 * ne dépend pas d'Android et se teste en JVM.
 *
 * **Lecture tolérante, écriture stricte** : on ignore les champs inconnus d'un
 * message reçu, pour qu'un autre groupe puisse ajouter une information sans
 * casser notre application, mais on n'envoie que ceux du protocole.
 */
object ProtocolCodec {

    /** La version du protocole applicatif que l'on parle. */
    const val VERSION = 1

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /** Le texte JSON de [message], envoyé par [sender] à [timestamp]. */
    fun encode(message: BattleMessage, sender: String, timestamp: String): String {
        val envelope = JsonObject(
            mapOf(
                "version" to JsonPrimitive(VERSION),
                "kind" to JsonPrimitive(message.kind),
                "payload" to payloadOf(message),
                "timestamp" to JsonPrimitive(timestamp),
                "user" to JsonPrimitive(sender),
            )
        )
        return json.encodeToString(JsonElement.serializer(), envelope)
    }

    /** Lit [text] comme un message du protocole. Ne lève jamais d'exception. */
    fun decode(text: String): Decoded {
        val root = try {
            json.parseToJsonElement(text)
        } catch (error: SerializationException) {
            return reject(RejectReason.INVALID_JSON, error.message)
        } catch (error: IllegalArgumentException) {
            return reject(RejectReason.INVALID_JSON, error.message)
        }
        val envelope = root as? JsonObject
            ?: return reject(RejectReason.INVALID_JSON, "ce n'est pas un objet JSON")

        // `intOrNull` convertit aussi la chaîne "1" : on exige un vrai nombre JSON.
        val version = (envelope["version"] as? JsonPrimitive)
            ?.takeIf { !it.isString }?.intOrNull
            ?: return reject(RejectReason.INVALID_ENVELOPE, "`version` absent ou pas un entier")
        // La version est contrôlée avant le reste : un message d'une autre
        // version peut avoir un payload d'une autre forme.
        if (version != VERSION) {
            return reject(RejectReason.UNSUPPORTED_VERSION, "version $version, attendue $VERSION")
        }

        val kind = envelope.stringField("kind")
            ?: return reject(RejectReason.INVALID_ENVELOPE, "`kind` absent ou pas une chaîne")
        val sender = envelope.stringField("user")
            ?: return reject(RejectReason.INVALID_ENVELOPE, "`user` absent ou pas une chaîne")
        val timestamp = envelope.stringField("timestamp")
            ?: return reject(RejectReason.INVALID_ENVELOPE, "`timestamp` absent ou pas une chaîne")
        val payload = envelope["payload"] as? JsonObject
            ?: return reject(RejectReason.INVALID_ENVELOPE, "`payload` absent ou pas un objet")

        val message = try {
            messageOf(kind, payload)
        } catch (error: SerializationException) {
            return reject(RejectReason.INVALID_PAYLOAD, "$kind : ${error.message}")
        } catch (error: IllegalArgumentException) {
            return reject(RejectReason.INVALID_PAYLOAD, "$kind : ${error.message}")
        } ?: return reject(RejectReason.UNKNOWN_KIND, kind)

        return Decoded.Accepted(ReceivedMessage(sender, timestamp, message))
    }

    /**
     * La date au format du protocole : ISO 8601 en UTC, à la seconde
     * (`2026-11-30T10:30:00Z`).
     *
     * `java.time` n'existe qu'à partir de l'API 26 et l'application vise
     * l'API 24 ; `SimpleDateFormat` est créé à chaque appel car il n'est pas
     * thread-safe.
     */
    fun timestampOf(epochMillis: Long): String =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(Date(epochMillis))

    private fun payloadOf(message: BattleMessage): JsonElement = when (message) {
        is BattleMessage.Join -> json.encodeToJsonElement(BattleMessage.Join.serializer(), message)
        is BattleMessage.JoinAck -> json.encodeToJsonElement(BattleMessage.JoinAck.serializer(), message)
        BattleMessage.Ready -> JsonObject(emptyMap())
        is BattleMessage.StartGame -> json.encodeToJsonElement(BattleMessage.StartGame.serializer(), message)
        is BattleMessage.SendQuestion -> json.encodeToJsonElement(BattleMessage.SendQuestion.serializer(), message)
        is BattleMessage.SubmitAnswer -> json.encodeToJsonElement(BattleMessage.SubmitAnswer.serializer(), message)
        is BattleMessage.EndQuestion -> json.encodeToJsonElement(BattleMessage.EndQuestion.serializer(), message)
        is BattleMessage.EndGame -> json.encodeToJsonElement(BattleMessage.EndGame.serializer(), message)
        BattleMessage.Leave -> JsonObject(emptyMap())
    }

    /** Le message de type [kind], `null` si ce type n'existe pas. */
    private fun messageOf(kind: String, payload: JsonObject): BattleMessage? = when (kind) {
        BattleMessage.Join.KIND -> json.decodeFromJsonElement(BattleMessage.Join.serializer(), payload)
        BattleMessage.JoinAck.KIND -> json.decodeFromJsonElement(BattleMessage.JoinAck.serializer(), payload)
        BattleMessage.Ready.KIND -> BattleMessage.Ready
        BattleMessage.StartGame.KIND -> json.decodeFromJsonElement(BattleMessage.StartGame.serializer(), payload)
        BattleMessage.SendQuestion.KIND -> json.decodeFromJsonElement(BattleMessage.SendQuestion.serializer(), payload)
        BattleMessage.SubmitAnswer.KIND -> json.decodeFromJsonElement(BattleMessage.SubmitAnswer.serializer(), payload)
        BattleMessage.EndQuestion.KIND -> json.decodeFromJsonElement(BattleMessage.EndQuestion.serializer(), payload)
        BattleMessage.EndGame.KIND -> json.decodeFromJsonElement(BattleMessage.EndGame.serializer(), payload)
        BattleMessage.Leave.KIND -> BattleMessage.Leave
        else -> null
    }

    /** Le champ [name] s'il existe et s'il est une chaîne JSON, `null` sinon. */
    private fun JsonObject.stringField(name: String): String? {
        val primitive = this[name] as? JsonPrimitive ?: return null
        return if (primitive.isString) primitive.content else null
    }

    private fun reject(reason: RejectReason, detail: String?): Decoded.Rejected =
        Decoded.Rejected(reason, detail ?: reason.name)
}
