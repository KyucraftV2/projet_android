package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.data.JapaneseDataSource
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.QuizGenerator
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.QuizSettings
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.BattleMessage
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.BattleRole
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.BattleTransport
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.ClientBattle
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.ConnectionState
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.Decoded
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.HostBattle
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.IncomingMessage
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.ProtocolCodec
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.RemoteBattleEngine
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.RemoteBattleView
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.RemotePhase
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.RemoteQuiz
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.Transition
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.remote.TransportException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.random.Random

/**
 * Ce que l'écran de battle en remote affiche.
 *
 * @param battle la partie vue du joueur, `null` tant qu'elle n'existe pas.
 * @param isConnecting vrai tant que la connexion au serveur et à la room n'est
 *   pas établie.
 * @param errorMessage ce qui a fait échouer la connexion ou la partie : le
 *   serveur injoignable, la room refusée, la connexion perdue.
 */
data class RemoteBattleUiState(
    val role: BattleRole,
    val room: String,
    val battle: RemoteBattleView? = null,
    val isConnecting: Boolean = true,
    val errorMessage: String? = null,
)

/**
 * Pilote une battle en remote : relie le transport à la machine d'état du host
 * ou du client.
 *
 * Tout le jeu est dans [HostBattle] et [ClientBattle], qui ne connaissent pas
 * le réseau. Ce ViewModel ne fait que le branchement : un texte reçu est décodé
 * et donné à la machine d'état, les messages qu'elle rend sont encodés et
 * envoyés **dans l'ordre**, un seul à la fois.
 *
 * @param user l'identifiant du joueur, utilisé comme nom dans la room et comme
 *   `user` de chaque message.
 * @param selfGrade le niveau de l'utilisateur, annoncé à l'adversaire.
 * @param settings les réglages de la partie ; seul le host s'en sert, c'est lui
 *   qui tire les questions.
 */
class RemoteBattleViewModel(
    private val role: BattleRole,
    private val user: String,
    private val room: String,
    private val selfGrade: Int,
    private val settings: QuizSettings,
    private val dataSource: JapaneseDataSource,
    private val transport: BattleTransport,
    private val random: Random = Random.Default,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val _uiState = MutableStateFlow(RemoteBattleUiState(role = role, room = room))
    val uiState: StateFlow<RemoteBattleUiState> = _uiState.asStateFlow()

    private var engine: RemoteBattleEngine? = null

    /** Vrai une fois la room rejointe : avant, une déconnexion n'est qu'un échec de connexion. */
    private var joined = false

    private var leaving = false

    /**
     * Les messages à envoyer, dans l'ordre. Un seul consommateur les poste un à
     * un : `end_question` doit partir avant la question suivante, ce que des
     * envois lancés en parallèle ne garantiraient pas.
     */
    private val outbox = Channel<String>(Channel.UNLIMITED)

    private val senderJob: Job = viewModelScope.launch {
        for (text in outbox) {
            try {
                transport.send(text)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: TransportException) {
                fail(error.message ?: "Message non envoyé.")
                return@launch
            }
        }
    }

    private val openJob: Job

    init {
        // `UNDISPATCHED` : la collecte est branchée avant toute connexion, pour
        // ne perdre aucun message arrivé dès l'entrée dans la room.
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            transport.incoming.collect(::onIncoming)
        }
        viewModelScope.launch {
            transport.connection.collect(::onConnection)
        }
        openJob = viewModelScope.launch { open() }
    }

    // ---------- Ouverture ----------

    private suspend fun open() {
        try {
            if (role == BattleRole.HOST) {
                // Le host tire ses questions avant de rejoindre : un client
                // qui arrive aussitôt trouve une partie prête.
                val quiz = QuizGenerator(dataSource.load()).generate(settings, random)
                val questions = RemoteQuiz.hostQuestions(quiz)
                if (questions.isEmpty()) {
                    return fail("Aucun kanji ne correspond à ces réglages.")
                }
                val host = HostBattle(user, selfGrade, questions, gameGrade = settings.grade)
                engine = host
                _uiState.update { it.copy(battle = host) }
            }

            transport.connect()
            transport.joinRoom(user, room)
            joined = true

            if (role == BattleRole.CLIENT) commit(ClientBattle.join(user, selfGrade))
            _uiState.update { it.copy(isConnecting = false) }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: TransportException) {
            fail(error.message ?: "Connexion impossible.")
        } catch (error: Exception) {
            Log.e(TAG, "Echec de la preparation de la battle", error)
            fail(error.message ?: "Impossible de préparer la battle.")
        }
    }

    // ---------- Réception ----------

    private fun onIncoming(message: IncomingMessage) {
        val current = engine ?: return
        // Tout ce qui n'est pas un message du protocole est ignoré : une room
        // peut voir passer autre chose que nos messages.
        val decoded = ProtocolCodec.decode(message.text) as? Decoded.Accepted ?: return
        commit(current.receive(decoded.received))
    }

    private fun onConnection(state: ConnectionState) {
        if (state != ConnectionState.DISCONNECTED || !joined || leaving) return
        val phase = engine?.phase
        if (phase == RemotePhase.FINISHED || phase == RemotePhase.ABANDONED) return
        fail("Connexion au serveur perdue.")
    }

    // ---------- Actions du joueur ----------

    /** Le host lance la partie. Sans effet pour un client ou avant que l'adversaire soit prêt. */
    fun startGame() {
        (engine as? HostBattle)?.let { commit(it.start()) }
    }

    /** Le client annonce qu'il est prêt. Sans effet pour un host. */
    fun ready() {
        (engine as? ClientBattle)?.let { commit(it.ready()) }
    }

    /** Répond à la question en cours. */
    fun answer(text: String) {
        engine?.let { commit(it.answer(text)) }
    }

    /**
     * Quitte la partie : prévient l'adversaire, attend que le message soit
     * parti, ferme la connexion, puis appelle [onDone].
     *
     * L'écran ne doit pas quitter avant [onDone] : détruire le ViewModel
     * annulerait l'envoi du message d'adieu.
     */
    fun leave(onDone: () -> Unit) {
        if (leaving) return
        leaving = true
        openJob.cancel()
        viewModelScope.launch {
            engine?.let { commit(it.leave()) }
            outbox.close()
            withTimeoutOrNull(LEAVE_TIMEOUT_MS) { senderJob.join() }
            transport.disconnect()
            onDone()
        }
    }

    // ---------- Mécanique interne ----------

    /** Adopte le nouvel état de la machine et met ses messages en file d'envoi. */
    private fun commit(transition: Transition<out RemoteBattleEngine>) {
        engine = transition.state
        _uiState.update { it.copy(battle = transition.state) }
        transition.send.forEach(::enqueue)
    }

    private fun enqueue(message: BattleMessage) {
        val text = ProtocolCodec.encode(message, user, ProtocolCodec.timestampOf(now()))
        outbox.trySend(text)
    }

    private fun fail(message: String) {
        _uiState.update { it.copy(isConnecting = false, errorMessage = message) }
    }

    override fun onCleared() {
        outbox.close()
        // Après `leave`, la connexion est déjà fermée : la fermer encore couperait
        // celle que le lobby vient de rouvrir sur le même transport partagé.
        // Quitter l'écran par un autre chemin (pile vidée par le système) ferme
        // la connexion ici, ce qui libère la room côté serveur.
        if (!leaving) transport.disconnect()
    }

    companion object {

        private const val TAG = "KanaQuizBattle"
        private const val LEAVE_TIMEOUT_MS = 3_000L

        fun factory(
            role: BattleRole,
            user: String,
            room: String,
            selfGrade: Int,
            settings: QuizSettings,
            dataSource: JapaneseDataSource,
            transport: BattleTransport,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                RemoteBattleViewModel(role, user, room, selfGrade, settings, dataSource, transport)
            }
        }
    }
}
