package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Vérifie le format des messages de la battle en remote.
 *
 * Les textes de départ sont **copiés des exemples de `regleProtocole.md`** : si
 * le codec lit ces exemples et en réécrit de strictement équivalents, il parle
 * bien le protocole décrit, et pas seulement un format que lui seul comprend.
 */
class ProtocolCodecTest {

    private fun envelope(kind: String, payload: String, user: String, at: String) = """
        { "version": 1, "kind": "$kind", "payload": $payload,
          "timestamp": "$at", "user": "$user" }
    """.trimIndent()

    private val join = envelope(
        "join", """{ "user": "player2", "grade": 1 }""", "player2", "2026-11-30T10:30:00Z",
    )
    private val joinAck = envelope(
        "joinACK", """{ "user": "player1", "grade": 1 }""", "player1", "2026-11-30T10:30:01Z",
    )
    private val ready = envelope("ready", "{}", "player2", "2026-11-30T10:30:02Z")
    private val startGame = envelope(
        "start_game", """{ "amount": 2, "grade": 1 }""", "player1", "2026-11-30T10:30:03Z",
    )
    private val sendQuestion = envelope(
        "send_question",
        """{ "question": { "kind": "kanji", "answers": ["Eau", "Feu", "Arbre", "Montagne"], "enonce": "水" },
             "question_number": 0 }""",
        "player1", "2026-11-30T10:30:04Z",
    )
    private val submitAnswer = envelope(
        "submit_answer", """{ "question_number": 0, "answer": "Eau" }""",
        "player2", "2026-11-30T10:30:09Z",
    )
    private val endQuestion = envelope(
        "end_question",
        """{ "question_number": 0, "answer": "Eau", "score_host": 0, "score_client": 1 }""",
        "player1", "2026-11-30T10:30:12Z",
    )
    private val endGame = envelope(
        "end_game", """{ "winner": "player2", "score_host": 1, "score_client": 2 }""",
        "player1", "2026-11-30T10:30:30Z",
    )
    private val leave = envelope("leave", "{}", "player2", "2026-11-30T10:30:32Z")

    private fun accepted(text: String): ReceivedMessage =
        (ProtocolCodec.decode(text) as Decoded.Accepted).received

    private fun rejected(text: String): Decoded.Rejected =
        ProtocolCodec.decode(text) as Decoded.Rejected

    /** Compare deux JSON sans tenir compte de la mise en forme ni de l'ordre des champs. */
    private fun assertSameJson(expected: String, actual: String) =
        assertEquals(Json.parseToJsonElement(expected), Json.parseToJsonElement(actual))

    // ---------- Lecture des exemples du document ----------

    @Test
    fun `lit chacun des neuf exemples du protocole`() {
        val attendus = listOf(
            join to BattleMessage.Join("player2", 1),
            joinAck to BattleMessage.JoinAck("player1", 1),
            ready to BattleMessage.Ready,
            startGame to BattleMessage.StartGame(amount = 2, grade = 1),
            sendQuestion to BattleMessage.SendQuestion(
                RemoteQuestion(
                    RemoteQuestionKind.KANJI,
                    listOf("Eau", "Feu", "Arbre", "Montagne"),
                    "水",
                ),
                questionNumber = 0,
            ),
            submitAnswer to BattleMessage.SubmitAnswer(questionNumber = 0, answer = "Eau"),
            endQuestion to BattleMessage.EndQuestion(0, "Eau", scoreHost = 0, scoreClient = 1),
            endGame to BattleMessage.EndGame("player2", scoreHost = 1, scoreClient = 2),
            leave to BattleMessage.Leave,
        )

        attendus.forEach { (texte, message) ->
            assertEquals(message, accepted(texte).message)
        }
    }

    @Test
    fun `l'enveloppe donne l'emetteur et la date`() {
        val received = accepted(sendQuestion)

        assertEquals("player1", received.sender)
        assertEquals("2026-11-30T10:30:04Z", received.timestamp)
    }

    @Test
    fun `une question mot vers kanji est lue avec des kanji en reponses`() {
        val texte = envelope(
            "send_question",
            """{ "question": { "kind": "word", "answers": ["水", "火", "木", "山"], "enonce": "Feu" },
                 "question_number": 1 }""",
            "player1", "2026-11-30T10:30:20Z",
        )

        val message = accepted(texte).message as BattleMessage.SendQuestion

        assertEquals(RemoteQuestionKind.WORD, message.question.kind)
        assertEquals("Feu", message.question.enonce)
        assertEquals(listOf("水", "火", "木", "山"), message.question.answers)
        assertEquals(1, message.questionNumber)
    }

    // ---------- Écriture ----------

    @Test
    fun `ecrit chaque message dans le format du document`() {
        val envois = listOf(
            Triple(BattleMessage.Join("player2", 1), "player2", join),
            Triple(BattleMessage.JoinAck("player1", 1), "player1", joinAck),
            Triple(BattleMessage.Ready, "player2", ready),
            Triple(BattleMessage.StartGame(2, 1), "player1", startGame),
            Triple(
                BattleMessage.SendQuestion(
                    RemoteQuestion(
                        RemoteQuestionKind.KANJI,
                        listOf("Eau", "Feu", "Arbre", "Montagne"),
                        "水",
                    ),
                    0,
                ),
                "player1", sendQuestion,
            ),
            Triple(BattleMessage.SubmitAnswer(0, "Eau"), "player2", submitAnswer),
            Triple(BattleMessage.EndQuestion(0, "Eau", 0, 1), "player1", endQuestion),
            Triple(BattleMessage.EndGame("player2", 1, 2), "player1", endGame),
            Triple(BattleMessage.Leave, "player2", leave),
        )

        envois.forEach { (message, sender, attendu) ->
            val timestamp = Json.parseToJsonElement(attendu).jsonObject["timestamp"]!!.jsonPrimitive.content
            assertSameJson(attendu, ProtocolCodec.encode(message, sender, timestamp))
        }
    }

    @Test
    fun `un message ecrit puis relu est identique`() {
        val messages = listOf(
            BattleMessage.Join("a", 3),
            BattleMessage.JoinAck("b", 5),
            BattleMessage.Ready,
            BattleMessage.StartGame(10, 4),
            BattleMessage.SendQuestion(
                RemoteQuestion(RemoteQuestionKind.WORD, listOf("山", "川"), "Rivière"),
                9,
            ),
            BattleMessage.SubmitAnswer(9, "川"),
            BattleMessage.EndQuestion(9, "川", 7, 6),
            BattleMessage.EndGame(BattleMessage.EndGame.DRAW, 5, 5),
            BattleMessage.Leave,
        )

        messages.forEach { message ->
            val texte = ProtocolCodec.encode(message, "player1", "2026-11-30T10:30:00Z")
            assertEquals(message, accepted(texte).message)
        }
    }

    @Test
    fun `l'enveloppe ecrite porte la version 1`() {
        val texte = ProtocolCodec.encode(BattleMessage.Ready, "player1", "2026-11-30T10:30:00Z")

        assertEquals(
            1,
            Json.parseToJsonElement(texte).jsonObject["version"]!!.jsonPrimitive.content.toInt(),
        )
    }

    @Test
    fun `un message sans donnees a un payload objet vide`() {
        val texte = ProtocolCodec.encode(BattleMessage.Leave, "player2", "2026-11-30T10:30:32Z")

        assertEquals(JsonObject(emptyMap()), Json.parseToJsonElement(texte).jsonObject["payload"])
    }

    @Test
    fun `les kanji et accents ne sont pas alteres`() {
        val message = BattleMessage.SubmitAnswer(2, "Écouter 聞")

        val texte = ProtocolCodec.encode(message, "player2", "2026-11-30T10:30:00Z")

        assertEquals(message, accepted(texte).message)
    }

    @Test
    fun `la date est ecrite en ISO 8601 UTC a la seconde`() {
        assertEquals("2026-11-30T10:30:00Z", ProtocolCodec.timestampOf(1_796_034_600_000L))
        assertEquals("1970-01-01T00:00:00Z", ProtocolCodec.timestampOf(0L))
    }

    // ---------- Tolérance ----------

    @Test
    fun `un champ inconnu dans le payload est ignore`() {
        val texte = envelope(
            "submit_answer",
            """{ "question_number": 3, "answer": "Feu", "latency_ms": 420 }""",
            "player2", "2026-11-30T10:30:00Z",
        )

        assertEquals(BattleMessage.SubmitAnswer(3, "Feu"), accepted(texte).message)
    }

    @Test
    fun `un champ inconnu dans l'enveloppe est ignore`() {
        val texte = """
            { "version": 1, "kind": "ready", "payload": {}, "extra": true,
              "timestamp": "2026-11-30T10:30:00Z", "user": "player2" }
        """.trimIndent()

        assertEquals(BattleMessage.Ready, accepted(texte).message)
    }

    @Test
    fun `un ready avec un payload non vide reste un ready`() {
        val texte = envelope("ready", """{ "grade": 2 }""", "player2", "2026-11-30T10:30:00Z")

        assertEquals(BattleMessage.Ready, accepted(texte).message)
    }

    // ---------- Refus ----------

    @Test
    fun `du texte qui n'est pas du JSON est refuse`() {
        assertEquals(RejectReason.INVALID_JSON, rejected("bonjour").reason)
        assertEquals(RejectReason.INVALID_JSON, rejected("").reason)
        assertEquals(RejectReason.INVALID_JSON, rejected("{ \"version\": 1,").reason)
    }

    @Test
    fun `du JSON qui n'est pas un objet est refuse`() {
        assertEquals(RejectReason.INVALID_JSON, rejected("[1, 2]").reason)
        assertEquals(RejectReason.INVALID_JSON, rejected("42").reason)
        assertEquals(RejectReason.INVALID_JSON, rejected("null").reason)
    }

    @Test
    fun `une enveloppe incomplete est refusee`() {
        val sansKind = """{ "version": 1, "payload": {}, "timestamp": "t", "user": "u" }"""
        val sansUser = """{ "version": 1, "kind": "ready", "payload": {}, "timestamp": "t" }"""
        val sansDate = """{ "version": 1, "kind": "ready", "payload": {}, "user": "u" }"""
        val sansPayload = """{ "version": 1, "kind": "ready", "timestamp": "t", "user": "u" }"""
        val sansVersion = """{ "kind": "ready", "payload": {}, "timestamp": "t", "user": "u" }"""

        listOf(sansKind, sansUser, sansDate, sansPayload, sansVersion).forEach {
            assertEquals(it, RejectReason.INVALID_ENVELOPE, rejected(it).reason)
        }
    }

    @Test
    fun `des champs d'enveloppe mal types sont refuses`() {
        val versionTexte = """{ "version": "1", "kind": "ready", "payload": {}, "timestamp": "t", "user": "u" }"""
        val userNombre = """{ "version": 1, "kind": "ready", "payload": {}, "timestamp": "t", "user": 7 }"""
        val payloadListe = """{ "version": 1, "kind": "ready", "payload": [], "timestamp": "t", "user": "u" }"""

        listOf(versionTexte, userNombre, payloadListe).forEach {
            assertEquals(it, RejectReason.INVALID_ENVELOPE, rejected(it).reason)
        }
    }

    @Test
    fun `une autre version est refusee avant de lire le reste`() {
        // Le payload n'a pas la forme d'un join : c'est la version qui est jugée.
        val texte = """
            { "version": 2, "kind": "join", "payload": { "pseudo": "x" },
              "timestamp": "2026-11-30T10:30:00Z", "user": "player2" }
        """.trimIndent()

        assertEquals(RejectReason.UNSUPPORTED_VERSION, rejected(texte).reason)
    }

    @Test
    fun `un kind inconnu est refuse`() {
        val texte = envelope("surrender", "{}", "player2", "2026-11-30T10:30:00Z")

        val refus = rejected(texte)

        assertEquals(RejectReason.UNKNOWN_KIND, refus.reason)
        assertEquals("surrender", refus.detail)
    }

    @Test
    fun `la casse du kind compte`() {
        // Le protocole écrit joinACK : joinack et Ready sont d'autres types.
        assertEquals(
            RejectReason.UNKNOWN_KIND,
            rejected(envelope("joinack", """{ "user": "a", "grade": 1 }""", "a", "t")).reason,
        )
        assertEquals(
            RejectReason.UNKNOWN_KIND,
            rejected(envelope("Ready", "{}", "a", "t")).reason,
        )
    }

    @Test
    fun `un payload auquel il manque un champ est refuse`() {
        val sansGrade = envelope("join", """{ "user": "player2" }""", "player2", "t")
        val sansReponse = envelope("submit_answer", """{ "question_number": 0 }""", "player2", "t")

        assertEquals(RejectReason.INVALID_PAYLOAD, rejected(sansGrade).reason)
        assertEquals(RejectReason.INVALID_PAYLOAD, rejected(sansReponse).reason)
    }

    @Test
    fun `un payload dont un champ est mal type est refuse`() {
        val gradeTexte = envelope("join", """{ "user": "player2", "grade": "un" }""", "player2", "t")
        val numeroTexte = envelope(
            "submit_answer", """{ "question_number": "zero", "answer": "Eau" }""", "player2", "t",
        )

        assertEquals(RejectReason.INVALID_PAYLOAD, rejected(gradeTexte).reason)
        assertEquals(RejectReason.INVALID_PAYLOAD, rejected(numeroTexte).reason)
    }

    @Test
    fun `une question de nature inconnue est refusee`() {
        val texte = envelope(
            "send_question",
            """{ "question": { "kind": "kana", "answers": ["a"], "enonce": "あ" }, "question_number": 0 }""",
            "player1", "t",
        )

        assertEquals(RejectReason.INVALID_PAYLOAD, rejected(texte).reason)
    }

    @Test
    fun `un refus explique sa cause`() {
        assertTrue(rejected("bonjour").detail.isNotBlank())
    }
}
