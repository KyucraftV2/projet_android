package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.BattleRole
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.ClientBattle
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.Correction
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.PlayerId
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.RemoteBattleView
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.RemoteOutcome
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.RemotePhase
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.RemoteQuestion
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.RemoteQuestionKind
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.ui.theme.KanaQuizTheme

/**
 * Une battle en ligne, vue de son propre téléphone : l'interface est celle d'un
 * quiz, avec en plus le score de l'adversaire et les étapes de la mise en
 * relation (attente, prêt, lancement).
 *
 * Le composable suit la phase de la partie : chaque phase a un panneau, et
 * tout ce qui est propre au host ou au client (lancer la partie, dire qu'on est
 * prêt) y est décidé par le rôle.
 *
 * Quitter, par la flèche comme par le geste retour, passe par [onLeave] : le
 * ViewModel doit prévenir l'adversaire avant que l'écran disparaisse.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteBattleScreen(
    state: RemoteBattleUiState,
    onReady: () -> Unit,
    onStart: () -> Unit,
    onAnswer: (String) -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onLeave)

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Battle · ${state.room}") },
                navigationIcon = { BackButton(onLeave) },
            )
        },
    ) { innerPadding ->
        val battle = state.battle
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
        ) {
            when {
                state.errorMessage != null -> MessagePanel(
                    modifier = Modifier.weight(1f),
                    text = state.errorMessage,
                    isError = true,
                ) {
                    OutlinedButton(onClick = onLeave) { Text("Quitter") }
                }

                state.isConnecting || battle == null -> MessagePanel(
                    modifier = Modifier.weight(1f),
                    text = "Connexion à la room « ${state.room} »…",
                    showProgress = true,
                )

                else -> BattleContent(
                    role = state.role,
                    room = state.room,
                    battle = battle,
                    onReady = onReady,
                    onStart = onStart,
                    onAnswer = onAnswer,
                    onLeave = onLeave,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun BattleContent(
    role: BattleRole,
    room: String,
    battle: RemoteBattleView,
    onReady: () -> Unit,
    onStart: () -> Unit,
    onAnswer: (String) -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val opponent = battle.opponentId?.let(PlayerId::displayName) ?: "l'adversaire"

    when (battle.phase) {
        RemotePhase.WAITING_FOR_OPPONENT -> MessagePanel(
            modifier = modifier,
            text = if (role == BattleRole.HOST) {
                "En attente d'un adversaire dans la room « $room »…"
            } else {
                "Connexion à l'adversaire…"
            },
            showProgress = true,
        )

        RemotePhase.LOBBY -> MessagePanel(
            modifier = modifier,
            title = "$opponent a rejoint la partie",
            text = if (role == BattleRole.CLIENT) {
                "Dites que vous êtes prêt : le créateur de la room pourra alors lancer la partie."
            } else {
                "En attente qu'il se déclare prêt…"
            },
            showProgress = role == BattleRole.HOST,
        ) {
            if (role == BattleRole.CLIENT) Button(onClick = onReady) { Text("Je suis prêt") }
        }

        RemotePhase.READY -> MessagePanel(
            modifier = modifier,
            title = if (role == BattleRole.HOST) "$opponent est prêt" else "Vous êtes prêt",
            text = if (role == BattleRole.HOST) {
                "Vous pouvez lancer la partie."
            } else {
                "En attente du lancement par $opponent…"
            },
            showProgress = role == BattleRole.CLIENT,
        ) {
            if (role == BattleRole.HOST) Button(onClick = onStart) { Text("Lancer la partie") }
        }

        RemotePhase.PLAYING -> PlayingPanel(
            battle = battle,
            opponent = opponent,
            onAnswer = onAnswer,
            modifier = modifier,
        )

        RemotePhase.FINISHED -> FinishedPanel(
            battle = battle,
            opponent = opponent,
            onLeave = onLeave,
            modifier = modifier,
        )

        RemotePhase.ABANDONED -> MessagePanel(
            modifier = modifier,
            title = "Partie interrompue",
            text = "$opponent a quitté la partie, ou vous l'avez quittée. Aucun résultat n'est conservé.",
        ) {
            OutlinedButton(onClick = onLeave) { Text("Terminer") }
        }
    }
}

/** Les scores, la correction de la question précédente, la question et ses réponses. */
@Composable
private fun PlayingPanel(
    battle: RemoteBattleView,
    opponent: String,
    onAnswer: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val question = battle.question
    val position = minOf(battle.questionNumber + 1, battle.amount)

    Column(modifier = modifier.fillMaxWidth()) {
        ScoreHeader(
            myScore = battle.myScore,
            opponentScore = battle.opponentScore,
            opponent = opponent,
            position = "$position / ${battle.amount}",
        )
        battle.lastCorrection?.let { CorrectionBanner(it) }

        if (question == null) {
            // Entre deux questions : le host a clos la précédente, la suivante arrive.
            MessagePanel(
                modifier = Modifier.weight(1f),
                text = "Question suivante…",
                showProgress = true,
            )
        } else {
            QuestionBody(question = question, modifier = Modifier.weight(1f))
            if (battle.myAnswer != null) {
                Text(
                    text = "En attente de l'adversaire…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                )
            }
            AnswerList(question = question, chosen = battle.myAnswer, onAnswer = onAnswer)
        }
    }
}

/** « Vous 2 — 1 Marie », avec la position dans la partie. */
@Composable
private fun ScoreHeader(myScore: Int, opponentScore: Int, opponent: String, position: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        ScoreBlock(label = "Vous", score = myScore, horizontal = Alignment.Start)
        Text(text = position, style = MaterialTheme.typography.titleMedium)
        ScoreBlock(label = opponent, score = opponentScore, horizontal = Alignment.End)
    }
}

@Composable
private fun ScoreBlock(label: String, score: Int, horizontal: Alignment.Horizontal) {
    Column(horizontalAlignment = horizontal) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Text(text = score.toString(), fontSize = 32.sp, fontWeight = FontWeight.Bold)
    }
}

/**
 * La correction de la question qui vient de se clore.
 *
 * Le texte dit la même chose que l'icône : la couleur seule ne suffit pas pour
 * qui ne la distingue pas.
 */
@Composable
private fun CorrectionBanner(correction: Correction) {
    val good = correction.isCorrect
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (good) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.errorContainer
            },
            contentColor = if (good) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onErrorContainer
            },
        ),
    ) {
        Text(
            text = if (good) {
                "✓ Question précédente : bonne réponse (${correction.correctAnswer})"
            } else {
                "✗ Question précédente : la réponse était ${correction.correctAnswer}"
            },
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(12.dp),
        )
    }
}

/** L'énoncé : un kanji en grand, ou une signification. */
@Composable
private fun QuestionBody(question: RemoteQuestion, modifier: Modifier = Modifier) {
    val isKanjiPrompt = question.kind == RemoteQuestionKind.KANJI
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = if (isKanjiPrompt) "Que signifie ce kanji ?" else "Quel kanji a cette signification ?",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = question.enonce,
            fontSize = if (isKanjiPrompt) 110.sp else 40.sp,
            fontWeight = if (isKanjiPrompt) FontWeight.Normal else FontWeight.Medium,
            textAlign = TextAlign.Center,
            lineHeight = if (isKanjiPrompt) 120.sp else 48.sp,
        )
    }
}

/** Les réponses ; celle choisie reste marquée une fois la réponse donnée. */
@Composable
private fun AnswerList(question: RemoteQuestion, chosen: String?, onAnswer: (String) -> Unit) {
    val answered = chosen != null
    val answersAreKanji = question.kind == RemoteQuestionKind.WORD
    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp, top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        question.answers.forEach { answer ->
            val label: @Composable () -> Unit = {
                Text(
                    text = answer,
                    fontSize = if (answersAreKanji) 32.sp else 18.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }
            if (answer == chosen) {
                FilledTonalButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) { label() }
            } else {
                OutlinedButton(
                    onClick = { onAnswer(answer) },
                    enabled = !answered,
                    modifier = Modifier.fillMaxWidth(),
                ) { label() }
            }
        }
    }
}

/** Le résultat : victoire, défaite ou égalité, avec les deux scores. */
@Composable
private fun FinishedPanel(
    battle: RemoteBattleView,
    opponent: String,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = when (battle.outcome) {
        RemoteOutcome.WIN -> "Victoire !"
        RemoteOutcome.LOSE -> "Défaite"
        RemoteOutcome.DRAW -> "Égalité"
        null -> "Partie terminée"
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            fontSize = 40.sp,
            fontWeight = FontWeight.Bold,
            color = if (battle.outcome == RemoteOutcome.LOSE) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.primary
            },
        )
        Text(
            text = "${battle.myScore} – ${battle.opponentScore}",
            fontSize = 56.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "Vous contre $opponent, sur ${battle.amount} questions",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "Cette battle n'est pas enregistrée.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
        Button(onClick = onLeave, modifier = Modifier.padding(top = 24.dp)) { Text("Terminer") }
    }
}

/** Un message au centre : attente, étape de mise en relation ou erreur. */
@Composable
private fun MessagePanel(
    modifier: Modifier = Modifier,
    text: String,
    title: String? = null,
    showProgress: Boolean = false,
    isError: Boolean = false,
    actions: @Composable () -> Unit = {},
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (title != null) {
            Text(text = title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (showProgress) CircularProgressIndicator()
        actions()
    }
}

// ---------- Aperçus ----------

private val apercuQuestion = RemoteQuestion(
    kind = RemoteQuestionKind.KANJI,
    answers = listOf("Water", "Fire", "Tree", "Mountain"),
    enonce = "水",
)

private fun apercu(
    phase: RemotePhase,
    question: RemoteQuestion? = null,
    myAnswer: String? = null,
    outcome: RemoteOutcome? = null,
) = ClientBattle(
    selfId = "Killian-4f2a",
    selfGrade = 2,
    phase = phase,
    opponentId = "Marie-00ff",
    amount = 10,
    questionNumber = 3,
    question = question,
    myAnswer = myAnswer,
    myScore = 2,
    opponentScore = 3,
    lastCorrection = Correction(2, "Fire", "Water"),
    outcome = outcome,
)

private fun state(role: BattleRole, battle: RemoteBattleView?) = RemoteBattleUiState(
    role = role, room = "kanji-1", battle = battle, isConnecting = false,
)

@Preview(showBackground = true, name = "Question en cours")
@Composable
private fun RemoteBattlePlayingPreview() {
    KanaQuizTheme {
        RemoteBattleScreen(
            state = state(BattleRole.CLIENT, apercu(RemotePhase.PLAYING, apercuQuestion)),
            onReady = {}, onStart = {}, onAnswer = {}, onLeave = {},
        )
    }
}

@Preview(showBackground = true, name = "Réponse donnée")
@Composable
private fun RemoteBattleAnsweredPreview() {
    KanaQuizTheme {
        RemoteBattleScreen(
            state = state(BattleRole.CLIENT, apercu(RemotePhase.PLAYING, apercuQuestion, myAnswer = "Water")),
            onReady = {}, onStart = {}, onAnswer = {}, onLeave = {},
        )
    }
}

@Preview(showBackground = true, name = "Client prêt à jouer")
@Composable
private fun RemoteBattleLobbyPreview() {
    KanaQuizTheme {
        RemoteBattleScreen(
            state = state(BattleRole.CLIENT, apercu(RemotePhase.LOBBY)),
            onReady = {}, onStart = {}, onAnswer = {}, onLeave = {},
        )
    }
}

@Preview(showBackground = true, name = "Host : lancer")
@Composable
private fun RemoteBattleReadyPreview() {
    KanaQuizTheme {
        RemoteBattleScreen(
            state = state(BattleRole.HOST, apercu(RemotePhase.READY)),
            onReady = {}, onStart = {}, onAnswer = {}, onLeave = {},
        )
    }
}

@Preview(showBackground = true, name = "Victoire")
@Composable
private fun RemoteBattleFinishedPreview() {
    KanaQuizTheme {
        RemoteBattleScreen(
            state = state(BattleRole.CLIENT, apercu(RemotePhase.FINISHED, outcome = RemoteOutcome.WIN)),
            onReady = {}, onStart = {}, onAnswer = {}, onLeave = {},
        )
    }
}

@Preview(showBackground = true, name = "Erreur")
@Composable
private fun RemoteBattleErrorPreview() {
    KanaQuizTheme {
        RemoteBattleScreen(
            state = RemoteBattleUiState(
                role = BattleRole.CLIENT, room = "kanji-1", isConnecting = false,
                errorMessage = "Connexion au serveur perdue.",
            ),
            onReady = {}, onStart = {}, onAnswer = {}, onLeave = {},
        )
    }
}
