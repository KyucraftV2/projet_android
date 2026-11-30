package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote

/** Les identifiants des deux joueurs dans les tests, ceux des exemples du protocole. */
internal const val HOST_ID = "player1"
internal const val CLIENT_ID = "player2"

/**
 * Trois questions dont la bonne réponse est toujours la première proposée :
 * « A1 », « B1 » puis « C1 ». Les mauvaises réponses se terminent par 2, 3, 4.
 */
internal val TEST_QUESTIONS: List<HostQuestion> = listOf("A", "B", "C").map { lettre ->
    HostQuestion(
        question = RemoteQuestion(
            kind = RemoteQuestionKind.KANJI,
            answers = listOf("${lettre}1", "${lettre}2", "${lettre}3", "${lettre}4"),
            enonce = lettre,
        ),
        correctAnswer = "${lettre}1",
    )
}

/** La bonne et une mauvaise réponse de la question [index] de [TEST_QUESTIONS]. */
internal fun bonne(index: Int): String = TEST_QUESTIONS[index].correctAnswer
internal fun fausse(index: Int): String = TEST_QUESTIONS[index].question.answers[1]

/** Un message tel que le codec le rendrait après réception. */
internal fun recu(sender: String, message: BattleMessage) =
    ReceivedMessage(sender, "2026-11-30T10:30:00Z", message)

/** Un host neuf, prêt à accueillir un client. */
internal fun newHost() = HostBattle(
    selfId = HOST_ID,
    selfGrade = 3,
    questions = TEST_QUESTIONS,
    gameGrade = 2,
)
