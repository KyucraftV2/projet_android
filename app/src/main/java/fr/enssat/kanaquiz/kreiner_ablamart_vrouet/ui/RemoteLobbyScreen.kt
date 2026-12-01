package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.data.model.gradeLabel
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.QuizQuestionType
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.RemoteQuiz
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.ui.theme.KanaQuizTheme

/**
 * Le lobby de la battle en ligne : son pseudo, les rooms ouvertes à rejoindre,
 * et de quoi en créer une.
 *
 * Comme les autres écrans, le composable ne reçoit que des données et des
 * lambdas. Rejoindre et créer restent grisés tant que la connexion au serveur
 * n'est pas établie : le message d'erreur dit pourquoi, et « Réessayer » relance
 * la connexion.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RemoteLobbyScreen(
    state: RemoteLobbyUiState,
    onPseudoChange: (String) -> Unit,
    onRoomNameChange: (String) -> Unit,
    onGradeSelected: (Int) -> Unit,
    onQuestionTypeSelected: (QuizQuestionType) -> Unit,
    onCreate: () -> Unit,
    onJoin: (String) -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Battle en ligne") },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    TextButton(onClick = onRefresh, enabled = !state.isLoading) {
                        Text("Actualiser")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ConnectionStatus(state, onRefresh)

            Section("Votre pseudo") {
                OutlinedTextField(
                    value = state.pseudo,
                    onValueChange = onPseudoChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Pseudo") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    supportingText = {
                        Text("Un suffixe est ajouté pour distinguer deux joueurs du même nom.")
                    },
                )
            }

            Section("Rejoindre une room") {
                when {
                    state.rooms.isEmpty() -> Text(
                        text = if (state.isOnline) "Aucune room ouverte pour le moment." else "—",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.rooms.forEach { room ->
                            RoomRow(
                                name = room,
                                enabled = state.isOnline,
                                onJoin = { onJoin(room) },
                            )
                        }
                    }
                }
            }

            Section("Créer une room") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.roomName,
                        onValueChange = onRoomNameChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Nom de la room") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                    )

                    Text("Questions", style = MaterialTheme.typography.labelLarge)
                    RemoteQuiz.questionTypes.forEach { type ->
                        ChoiceRow(
                            label = type.label,
                            selected = type == state.questionType,
                            onSelect = { onQuestionTypeSelected(type) },
                        )
                    }

                    if (state.availableGrades.isNotEmpty()) {
                        Text("Difficulté", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.availableGrades.forEach { grade ->
                                FilterChip(
                                    selected = grade == state.grade,
                                    onClick = { onGradeSelected(grade) },
                                    label = { Text("Grade $grade") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor =
                                            MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor =
                                            MaterialTheme.colorScheme.onPrimaryContainer,
                                    ),
                                )
                            }
                        }
                        Text(
                            text = "Kanji appris jusqu'à ce niveau : " +
                                gradeLabel(state.grade).lowercase() + ". " +
                                "Les significations sont en anglais, comme dans le reste de l'application.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Button(
                        onClick = onCreate,
                        enabled = state.isOnline,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) {
                        Text("Créer la room", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }

            if (state.formError != null) {
                Text(
                    text = state.formError,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

/**
 * L'état de la connexion : une pastille (en cours, ou connecté), ou une carte
 * d'erreur avec de quoi réessayer.
 */
@Composable
private fun ConnectionStatus(state: RemoteLobbyUiState, onRetry: () -> Unit) {
    when {
        state.isLoading -> Column(
            modifier = Modifier.padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(6.dp),
                strokeCap = StrokeCap.Round,
                gapSize = 0.dp,
            )
            Text(
                text = "Connexion au serveur…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        state.errorMessage != null -> Surface(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(text = state.errorMessage, style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = onRetry) { Text("Réessayer") }
            }
        }

        else -> Surface(
            modifier = Modifier.padding(vertical = 4.dp),
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.tertiary),
                )
                Text("Connecté au serveur", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** Une room ouverte, avec son bouton pour la rejoindre. */
@Composable
private fun RoomRow(name: String, enabled: Boolean, onJoin: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        // Un cran au-dessus de la carte qui la contient, sinon la ligne s'y fond en mode sombre.
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 部 : « salle ».
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "部",
                    fontSize = 22.sp,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = onJoin, enabled = enabled) { Text("Rejoindre") }
        }
    }
}

@Preview(showBackground = true, name = "Lobby connecté", heightDp = 900)
@Composable
private fun RemoteLobbyPreview() {
    KanaQuizTheme {
        RemoteLobbyScreen(
            state = RemoteLobbyUiState(
                pseudo = "Killian",
                rooms = listOf("kanji-1", "salle-de-test"),
                isLoading = false,
                availableGrades = listOf(1, 2, 3, 4, 5, 6, 8),
                grade = 2,
            ),
            onPseudoChange = {}, onRoomNameChange = {}, onGradeSelected = {},
            onQuestionTypeSelected = {}, onCreate = {}, onJoin = {}, onRefresh = {}, onBack = {},
        )
    }
}

@Preview(showBackground = true, name = "Lobby hors ligne")
@Composable
private fun RemoteLobbyErrorPreview() {
    KanaQuizTheme {
        RemoteLobbyScreen(
            state = RemoteLobbyUiState(
                isLoading = false,
                errorMessage = "Identifiants du serveur absents : ajoutez battle.clientId et " +
                    "battle.clientSecret dans local.properties, puis recompilez.",
                formError = "Choisissez un pseudo.",
            ),
            onPseudoChange = {}, onRoomNameChange = {}, onGradeSelected = {},
            onQuestionTypeSelected = {}, onCreate = {}, onJoin = {}, onRefresh = {}, onBack = {},
        )
    }
}
