package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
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
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ConnectionStatus(state, onRefresh)

            LobbySection("Votre pseudo") {
                OutlinedTextField(
                    value = state.pseudo,
                    onValueChange = onPseudoChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Pseudo") },
                    singleLine = true,
                    supportingText = {
                        Text("Un suffixe est ajouté pour distinguer deux joueurs du même nom.")
                    },
                )
            }

            LobbySection("Rejoindre une room") {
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

            LobbySection("Créer une room") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.roomName,
                        onValueChange = onRoomNameChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Nom de la room") },
                        singleLine = true,
                    )

                    Text("Questions", style = MaterialTheme.typography.titleSmall)
                    RemoteQuiz.questionTypes.forEach { type ->
                        DirectionRow(
                            label = type.label,
                            selected = type == state.questionType,
                            onSelect = { onQuestionTypeSelected(type) },
                        )
                    }

                    if (state.availableGrades.isNotEmpty()) {
                        Text("Difficulté", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.availableGrades.forEach { grade ->
                                FilterChip(
                                    selected = grade == state.grade,
                                    onClick = { onGradeSelected(grade) },
                                    label = { Text("Grade $grade") },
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
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Créer la room")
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

/** L'état de la connexion : chargement en cours, ou erreur avec de quoi réessayer. */
@Composable
private fun ConnectionStatus(state: RemoteLobbyUiState, onRetry: () -> Unit) {
    when {
        state.isLoading -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Text(
                text = "Connexion au serveur…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        state.errorMessage != null -> Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(text = state.errorMessage, style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = onRetry) { Text("Réessayer") }
            }
        }
    }
}

/** Une room ouverte, avec son bouton pour la rejoindre. */
@Composable
private fun RoomRow(name: String, enabled: Boolean, onJoin: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = onJoin, enabled = enabled) { Text("Rejoindre") }
        }
    }
}

@Composable
private fun DirectionRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun LobbySection(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        content()
        HorizontalDivider()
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
