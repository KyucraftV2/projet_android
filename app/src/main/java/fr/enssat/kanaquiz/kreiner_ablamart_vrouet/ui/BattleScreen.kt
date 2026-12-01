package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.data.model.Kana
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.data.model.KanaType
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.BattleOutcome
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.BattlePlayer
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.BattleSession
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.Quiz
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.QuizQuestion
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.QuizQuestionType
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.QuizSettings
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.ui.theme.KanaQuizTheme

/**
 * La battle : le téléphone est posé entre deux joueurs, chacun voit un quiz
 * orienté vers lui.
 *
 * L'écran est coupé en deux moitiés identiques. Celle du haut est pivotée de
 * 180° avec [rotate] : son texte se lit depuis l'autre côté du téléphone. La
 * rotation passe par le calque graphique, donc les appuis sont eux aussi
 * retournés — le joueur du haut touche ce qu'il voit, sans calcul de notre part.
 *
 * Pas de barre d'application : elle serait lisible d'un seul côté. Un fin
 * séparateur central porte le bouton pour quitter, et le geste retour système
 * fonctionne comme ailleurs.
 */
@Composable
fun BattleScreen(
    state: BattleUiState,
    onAnswer: (BattlePlayer, Int) -> Unit,
    onRestart: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val battle = state.battle

    Surface(modifier = modifier.fillMaxSize()) {
        // Chaque joueur a sa teinte : vermillon en haut, indigo en bas. Elle
        // couvre aussi les barres système, d'où une couche de fond séparée du
        // contenu, lui-même contenu dans la zone sûre.
        Column(modifier = Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth().background(playerTint(BattlePlayer.TOP)))
            Box(Modifier.weight(1f).fillMaxWidth().background(playerTint(BattlePlayer.BOTTOM)))
        }
        when {
            state.isLoading -> CenteredMessage(onBack) { CircularProgressIndicator() }

            state.errorMessage != null -> CenteredMessage(onBack) {
                Text(
                    text = state.errorMessage,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
            }

            battle == null -> CenteredMessage(onBack) { Text("Aucune question à poser.") }

            else -> Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                PlayerHalf(
                    player = BattlePlayer.TOP,
                    battle = battle,
                    onAnswer = onAnswer,
                    onRestart = onRestart,
                    onBack = onBack,
                    modifier = Modifier.weight(1f).rotate(180f),
                )
                Divider(onBack)
                PlayerHalf(
                    player = BattlePlayer.BOTTOM,
                    battle = battle,
                    onAnswer = onAnswer,
                    onRestart = onRestart,
                    onBack = onBack,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * La moitié d'écran d'un joueur : sa progression, puis soit sa question, soit
 * son bilan.
 *
 * La mise en page est écrite une seule fois, dans le sens « bas » ; c'est
 * l'appelant qui retourne la moitié du haut.
 */
@Composable
private fun PlayerHalf(
    player: BattlePlayer,
    battle: BattleSession,
    onAnswer: (BattlePlayer, Int) -> Unit,
    onRestart: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val session = battle.sessionOf(player)
    val question = session.current

    // Pas de fond ici : la teinte vient de la couche placée derrière tout l'écran.
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        ResultsStrip(session, compact = true)

        if (question == null) {
            PlayerSummary(
                player = player,
                battle = battle,
                onRestart = onRestart,
                onBack = onBack,
                modifier = Modifier.weight(1f),
            )
        } else {
            Text(
                text = "Question ${session.positionLabel}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            QuestionCard(
                question = question,
                // Pas de vocalisation en battle : voir Destination.Battle.
                canSpeak = false,
                onSpeak = {},
                modifier = Modifier.weight(1f),
                // Une moitié d'écran : le caractère plein format serait coupé.
                characterSize = 72.sp,
                framed = false,
            )
            AnswerButtons(
                question = question,
                onAnswer = { onAnswer(player, it) },
                compact = true,
            )
        }
    }
}

/**
 * Le bilan d'un joueur : son score, puis l'attente de l'adversaire ou l'issue
 * de la battle.
 *
 * Les boutons de fin sont dans chaque moitié, retournés avec elle : celui qui
 * a fini en premier n'a pas à attendre pour les trouver, et chacun les lit à
 * l'endroit.
 */
@Composable
private fun PlayerSummary(
    player: BattlePlayer,
    battle: BattleSession,
    onRestart: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val outcome = battle.outcome
    val score = "${battle.scoreOf(player)} / ${battle.quiz.size}"

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = when (outcome) {
                null -> "Terminé !"
                BattleOutcome.Draw -> "Égalité"
                is BattleOutcome.Win -> if (outcome.player == player) "Victoire !" else "Défaite"
            },
            fontSize = 40.sp,
            fontWeight = FontWeight.Bold,
            color = when {
                outcome is BattleOutcome.Win && outcome.player == player ->
                    MaterialTheme.colorScheme.tertiary
                outcome is BattleOutcome.Win -> MaterialTheme.colorScheme.secondary
                else -> MaterialTheme.colorScheme.primary
            },
        )
        Text(text = score, fontSize = 56.sp, fontWeight = FontWeight.Bold)
        Text(text = "bonnes réponses", style = MaterialTheme.typography.bodyMedium)

        if (outcome == null) {
            Text(
                text = "En attente de l'adversaire…",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 24.dp),
            )
        } else {
            val opponentScore = battle.scoreOf(player.opponent)
            Text(
                text = "Adversaire : $opponentScore / ${battle.quiz.size}",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) {
                    Text("Terminer")
                }
                Button(onClick = onRestart, modifier = Modifier.weight(1f)) {
                    Text("Revanche")
                }
            }
        }
    }
}

/**
 * Le séparateur central, avec le bouton pour quitter la battle.
 *
 * Un `TextButton` réserverait 48 dp de haut : c'est sur cette bande qu'on gagne
 * de la place pour les deux moitiés, d'où un simple texte cliquable. La bande
 * est pleine (indigo) : elle masque la jonction des deux teintes.
 */
@Composable
private fun Divider(onBack: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(32.dp)
            .background(MaterialTheme.colorScheme.primary)
            .clickable(role = Role.Button, onClick = onBack),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "Quitter la battle",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

/** La teinte de fond d'un joueur : de quoi savoir de quel côté on joue d'un coup d'œil. */
@Composable
private fun playerTint(player: BattlePlayer): Color = when (player) {
    BattlePlayer.TOP -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
    BattlePlayer.BOTTOM -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
}

/** Un message au centre, avec de quoi quitter : utilisé avant que la battle existe. */
@Composable
private fun CenteredMessage(onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        content()
        TextButton(onClick = onBack, modifier = Modifier.padding(top = 16.dp)) {
            Text("Retour")
        }
    }
}

// ---------- Aperçus ----------

private val apercuQuestion = QuizQuestion(
    character = Kana("か", "ka", KanaType.HIRAGANA, "hiragana_alphabet", "line_K"),
    type = QuizQuestionType.CHARACTER_TO_ROMAJI,
    prompt = "か",
    hint = "Alphabet de base · ligne K",
    promptSpeech = null,
    choices = listOf("ki", "ka", "sa", "na"),
    correctIndex = 1,
)

private val apercuBattle = BattleSession(
    Quiz(settings = QuizSettings(), questions = List(Quiz.QUESTION_COUNT) { apercuQuestion }),
)

@Preview(showBackground = true, name = "Battle en cours", heightDp = 800)
@Composable
private fun BattleScreenPreview() {
    KanaQuizTheme {
        BattleScreen(
            state = BattleUiState(
                settings = QuizSettings(hintsEnabled = true),
                battle = apercuBattle.answer(BattlePlayer.BOTTOM, 1).answer(BattlePlayer.TOP, 0),
                isLoading = false,
            ),
            onAnswer = { _, _ -> },
            onRestart = {},
            onBack = {},
        )
    }
}

@Preview(showBackground = true, name = "Battle terminée", heightDp = 800)
@Composable
private fun BattleScreenFinishedPreview() {
    KanaQuizTheme {
        var battle = apercuBattle
        repeat(Quiz.QUESTION_COUNT) {
            battle = battle.answer(BattlePlayer.BOTTOM, 1)
                .answer(BattlePlayer.TOP, if (it % 3 == 0) 1 else 0)
        }
        BattleScreen(
            state = BattleUiState(
                settings = QuizSettings(),
                battle = battle,
                isLoading = false,
            ),
            onAnswer = { _, _ -> },
            onRestart = {},
            onBack = {},
        )
    }
}
