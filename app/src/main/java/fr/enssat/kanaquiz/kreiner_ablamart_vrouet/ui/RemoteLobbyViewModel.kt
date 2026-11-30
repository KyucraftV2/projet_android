package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.data.JapaneseDataSource
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.QuizQuestionType
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.BattleRole
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.BattleTransport
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.PlayerId
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.RemoteQuiz
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.TransportException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * Ce que le lobby de la battle en remote affiche : la connexion au serveur, les
 * rooms ouvertes et le formulaire de création.
 *
 * @param errorMessage pourquoi la connexion ou la liste des rooms a échoué.
 * @param formError ce qui empêche de lancer une battle (pseudo vide, room déjà
 *   prise), affiché près du formulaire.
 */
data class RemoteLobbyUiState(
    val pseudo: String = "",
    val roomName: String = "",
    val rooms: List<String> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val formError: String? = null,
    val availableGrades: List<Int> = emptyList(),
    val grade: Int = 1,
    val questionType: QuizQuestionType = RemoteQuiz.questionTypes.first(),
) {

    /** Vrai quand la connexion est établie et que l'on peut agir. */
    val isOnline: Boolean get() = !isLoading && errorMessage == null
}

/**
 * Le lobby : se connecter au serveur, voir les rooms ouvertes, en créer une ou
 * en rejoindre une.
 *
 * Il ne lance pas la partie : il valide ce que l'utilisateur a saisi et rend la
 * destination vers laquelle naviguer. La connexion au serveur est celle du
 * transport partagé, que l'écran de battle réutilise sans se reconnecter.
 */
class RemoteLobbyViewModel(
    private val transport: BattleTransport,
    private val dataSource: JapaneseDataSource,
    private val random: Random = Random.Default,
) : ViewModel() {

    private val _uiState = MutableStateFlow(RemoteLobbyUiState())
    val uiState: StateFlow<RemoteLobbyUiState> = _uiState.asStateFlow()

    private var gradesLoaded = false
    private var refreshJob: Job? = null

    init {
        refresh()
    }

    /** Se (re)connecte au serveur et relit la liste des rooms. */
    fun refresh() {
        // L'écran redemande une actualisation à chaque reprise, y compris juste
        // après sa création : une seule connexion à la fois.
        if (refreshJob?.isActive == true) return
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        refreshJob = viewModelScope.launch {
            try {
                loadGrades()
                transport.connect()
                val rooms = transport.rooms()
                _uiState.update { it.copy(rooms = rooms.sorted(), isLoading = false) }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: TransportException) {
                _uiState.update { it.copy(isLoading = false, errorMessage = error.message) }
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = error.message ?: "Erreur inattendue.")
                }
            }
        }
    }

    /** Les grades proposés, lus dans le jeu de données comme pour un quiz. */
    private suspend fun loadGrades() {
        if (gradesLoaded) return
        val grades = dataSource.load().kanji.mapNotNull { it.grade }.distinct().sorted()
        gradesLoaded = true
        _uiState.update {
            it.copy(availableGrades = grades, grade = grades.firstOrNull() ?: it.grade)
        }
    }

    fun setPseudo(value: String) = _uiState.update { it.copy(pseudo = value, formError = null) }

    fun setRoomName(value: String) = _uiState.update { it.copy(roomName = value, formError = null) }

    fun selectGrade(grade: Int) = _uiState.update { it.copy(grade = grade) }

    fun selectQuestionType(type: QuizQuestionType) {
        if (type in RemoteQuiz.questionTypes) _uiState.update { it.copy(questionType = type) }
    }

    /**
     * Crée une room, après avoir vérifié qu'aucune room ouverte ne porte déjà ce
     * nom : sinon on rejoindrait celle d'un autre sans le savoir.
     *
     * @param selfGrade le niveau de l'utilisateur, annoncé à l'adversaire.
     * @param onLaunch reçoit la destination de la battle quand tout est valide.
     */
    fun create(selfGrade: Int, onLaunch: (Destination.RemoteBattle) -> Unit) {
        val state = _uiState.value
        val id = PlayerId.of(state.pseudo, random)
            ?: return fail("Choisissez un pseudo.")
        val room = state.roomName.trim().takeIf { it.isNotEmpty() && it.length <= MAX_ROOM_LENGTH }
            ?: return fail("Donnez un nom à la room (jusqu'à $MAX_ROOM_LENGTH caractères).")

        viewModelScope.launch {
            try {
                val open = transport.rooms()
                _uiState.update { it.copy(rooms = open.sorted()) }
                if (room in open) {
                    return@launch fail("Une room porte déjà ce nom : choisissez-en un autre.")
                }
                onLaunch(
                    Destination.RemoteBattle(
                        role = BattleRole.HOST,
                        room = room,
                        user = id,
                        selfGrade = selfGrade,
                        grade = state.grade,
                        questionType = state.questionType,
                    )
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: TransportException) {
                fail(error.message ?: "Le serveur ne répond pas.")
            }
        }
    }

    /** Rejoint la room [room] d'un autre joueur. */
    fun join(room: String, selfGrade: Int, onLaunch: (Destination.RemoteBattle) -> Unit) {
        val id = PlayerId.of(_uiState.value.pseudo, random)
            ?: return fail("Choisissez un pseudo.")
        onLaunch(
            Destination.RemoteBattle(
                role = BattleRole.CLIENT,
                room = room,
                user = id,
                selfGrade = selfGrade,
                // Le client ne tire rien : le niveau de la partie vient de `start_game`.
                grade = _uiState.value.grade,
                questionType = _uiState.value.questionType,
            )
        )
    }

    private fun fail(message: String) = _uiState.update { it.copy(formError = message) }

    override fun onCleared() {
        // On quitte le lobby pour de bon : la connexion n'a plus d'utilité.
        // Aller vers une battle ne passe pas par ici, le lobby reste en pile.
        transport.disconnect()
    }

    companion object {

        /** Le serveur limite le nom d'une room à 50 caractères. */
        const val MAX_ROOM_LENGTH = 50

        fun factory(
            transport: BattleTransport,
            dataSource: JapaneseDataSource,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { RemoteLobbyViewModel(transport, dataSource) }
        }
    }
}
