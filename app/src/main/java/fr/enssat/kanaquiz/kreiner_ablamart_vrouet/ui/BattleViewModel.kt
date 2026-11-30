package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.data.JapaneseDataSource
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.BattleOutcome
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.BattlePlayer
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.BattleSession
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.QuizGenerator
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.QuizQuestion
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.QuizSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * Ce que l'écran de battle affiche.
 *
 * @param battle les deux séries de réponses, `null` pendant le tirage.
 */
data class BattleUiState(
    val settings: QuizSettings,
    val battle: BattleSession? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
) {

    /** La question en cours pour [player], `null` s'il a fini ou si rien n'est prêt. */
    fun questionOf(player: BattlePlayer): QuizQuestion? = battle?.sessionOf(player)?.current

    /** Vrai quand les deux joueurs ont répondu à toutes les questions. */
    val isFinished: Boolean get() = battle?.isFinished == true

    /** Le vainqueur ou l'égalité, `null` tant que la battle n'est pas terminée. */
    val outcome: BattleOutcome? get() = battle?.outcome
}

/**
 * Pilote une battle : tirage du quiz commun, réponses des deux joueurs, revanche.
 *
 * Contrairement à [QuizViewModel], aucun résultat n'est enregistré : le sujet
 * précise que les battles ne sont pas stockées dans la base de données, et un
 * duel entre deux personnes ne dit rien du niveau d'un apprenant seul. Le
 * ViewModel n'a donc pas de source de résultats.
 *
 * Le quiz est tiré une seule fois et conservé : il survit aux rotations
 * d'écran, comme pour le quiz solo.
 *
 * @param random injectable pour que les tests fixent le tirage.
 */
class BattleViewModel(
    private val settings: QuizSettings,
    private val dataSource: JapaneseDataSource,
    private val random: Random = Random.Default,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BattleUiState(settings = settings))
    val uiState: StateFlow<BattleUiState> = _uiState.asStateFlow()

    private var generator: QuizGenerator? = null

    init {
        draw()
    }

    /** Tire un quiz pour les deux joueurs, en chargeant les données la première fois. */
    private fun draw() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            try {
                val quizGenerator = generator
                    ?: QuizGenerator(dataSource.load()).also { generator = it }
                _uiState.value = _uiState.value.copy(
                    battle = BattleSession(quizGenerator.generate(settings, random)),
                    isLoading = false,
                )
            } catch (cancellation: CancellationException) {
                // L'annulation doit remonter pour que la coroutine se termine.
                throw cancellation
            } catch (error: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = error.message ?: "Impossible de préparer la battle.",
                )
            }
        }
    }

    /**
     * Enregistre la réponse de [player] à sa question courante.
     *
     * [BattleSession] ignore d'elle-même un appui répété ou hors des choix : les
     * deux joueurs peuvent taper en même temps sans se gêner.
     */
    fun answer(player: BattlePlayer, choiceIndex: Int) {
        val battle = _uiState.value.battle ?: return
        _uiState.value = _uiState.value.copy(battle = battle.answer(player, choiceIndex))
    }

    /** Lance la revanche : un quiz neuf avec les mêmes réglages. */
    fun restart() = draw()

    companion object {

        fun factory(
            settings: QuizSettings,
            dataSource: JapaneseDataSource,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { BattleViewModel(settings, dataSource) }
        }
    }
}
