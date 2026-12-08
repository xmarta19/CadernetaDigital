package pt.cadernetadigital.app

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import pt.cadernetadigital.app.data.EscolaFirestore
import pt.cadernetadigital.app.data.ExamesFirestore
import pt.cadernetadigital.app.data.TeoricasFirestore
import pt.cadernetadigital.app.model.DefinicoesEscola
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import pt.cadernetadigital.app.data.AulasFirestore
import pt.cadernetadigital.app.data.ContaDesativadaException
import pt.cadernetadigital.app.data.AuthRepository
import pt.cadernetadigital.app.data.LessonRepository
import pt.cadernetadigital.app.data.MarcacoesFirestore
import pt.cadernetadigital.app.data.OfflineLessonRepository
import pt.cadernetadigital.app.data.OnlineLessonRepository
import pt.cadernetadigital.app.data.Preferencias
import pt.cadernetadigital.app.data.Rede
import pt.cadernetadigital.app.data.UserRepository
import pt.cadernetadigital.app.data.local.AppDatabase
import pt.cadernetadigital.app.model.Perfil
import pt.cadernetadigital.app.model.Utilizador
import pt.cadernetadigital.app.notificacoes.desligarNotificacoes

/**
 * Injeção de dependências manual (sem Hilt).
 * Cria os repositórios uma vez e os ViewModels recebem-nos a partir daqui.
 */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext

    /** Falso quando falta o google-services.json (o projeto compila, mas não há Firebase). */
    val firebaseConfigurado: Boolean = FirebaseApp.getApps(appContext).isNotEmpty()

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }

    // Sem cache em disco: as definições do Firestore não podem mudar depois do primeiro uso,
    // por isso a cache offline do modo B é feita com o Room (ver docs/decisoes.md).
    private val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance().apply {
            firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                .build()
        }
    }

    private val db by lazy { AppDatabase.criar(appContext) }
    val alunoDao by lazy { db.alunoDao() }
    val aulaDao by lazy { db.aulaDao() }
    val marcacaoDao by lazy { db.marcacaoDao() }

    val preferencias by lazy { Preferencias(appContext) }
    val authRepository by lazy { AuthRepository(auth) }
    val userRepository by lazy { UserRepository(firestore, preferencias) }
    val rede by lazy { Rede(appContext) }
    val aulasFirestore by lazy { AulasFirestore(firestore) { _definicoes.value } }
    private val escolaFirestore by lazy { EscolaFirestore(firestore) }

    private val _definicoes by lazy { MutableStateFlow(preferencias.definicoes()) }

    /** Regras da escola (mínimo de aulas, horário, durações). Guardadas no telemóvel para funcionar sem rede. */
    val definicoes: StateFlow<DefinicoesEscola> get() = _definicoes

    private val escopo = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var ouvirDefinicoesJob: Job? = null

    /** Começa a ouvir as definições da escola no Firestore (uma vez por sessão). Sem rede, fica o que está guardado. */
    fun ouvirDefinicoes() {
        if (!firebaseConfigurado || ouvirDefinicoesJob?.isActive == true) return
        ouvirDefinicoesJob = escopo.launch {
            try {
                escolaFirestore.definicoes().collect { d ->
                    _definicoes.value = d
                    preferencias.guardarDefinicoes(d)
                }
            } catch (e: Exception) {
                android.util.Log.w("Escola", "Não foi possível ler as definições da escola", e)
            }
        }
    }
    val marcacoesFirestore by lazy { MarcacoesFirestore(firestore) }
    val examesFirestore by lazy { ExamesFirestore(firestore) }
    val teoricasFirestore by lazy { TeoricasFirestore(firestore) }

    private val online by lazy { OnlineLessonRepository(aulasFirestore, aulaDao, rede) }
    private val offline by lazy { OfflineLessonRepository(appContext, aulaDao) }

    private val _modoGravacao = MutableStateFlow(preferencias.modoGravacao)

    /** "A" (só online) ou "B" (offline-first). Trocado nas definições, para comparar as duas abordagens. */
    val modoGravacao: StateFlow<String> = _modoGravacao.asStateFlow()

    fun mudarModoGravacao(modo: String) {
        require(modo == "A" || modo == "B")
        preferencias.modoGravacao = modo
        _modoGravacao.value = modo
    }

    /** Repositório da abordagem escolhida neste momento. */
    val lessonRepository: LessonRepository
        get() = if (_modoGravacao.value == "A") online else offline

    /** Quem já tem sessão iniciada (guardado no telemóvel), ou null se tiver de fazer login. */
    fun utilizadorAtual(): Utilizador? {
        if (!firebaseConfigurado) return null
        val uid = authRepository.uidAtual ?: return null
        return userRepository.utilizadorGuardado(uid)
    }

    /**
     * Volta a ler o perfil do Firestore e atualiza a cópia no telemóvel.
     * Assim, se a escola mudar o nome ou o instrutor de um aluno, a app fica a saber
     * (os ecrãs usam o perfil novo da próxima vez que abrirem). Sem rede, fica o que estava.
     */
    suspend fun atualizarPerfil(): Boolean {
        if (!firebaseConfigurado) return true
        val conta = authRepository.contaAtual ?: return true
        return try {
            userRepository.obterUtilizador(conta)
            true
        } catch (_: ContaDesativadaException) {
            avisoLogin = MENSAGEM_DESATIVADA
            false
        } catch (e: Exception) {
            android.util.Log.w("Perfil", "Não foi possível atualizar o perfil", e)
            true
        }
    }

    /** Mensagem para mostrar no ecrã de login (por exemplo, depois de a conta ser desativada). Lê-se uma vez. */
    private var avisoLogin: String? = null

    fun consumirAvisoLogin(): String? = avisoLogin.also { avisoLogin = null }

    companion object {
        const val MENSAGEM_DESATIVADA = "A tua conta foi desativada. Fala com a escola."
    }

    /** Perfil de quem já tem sessão iniciada, para abrir a app no ecrã certo. */
    fun perfilComSessao(): Perfil? = utilizadorAtual()?.perfil

    /**
     * Termina a sessão e apaga os dados guardados no telemóvel.
     * Quem chama tem de garantir antes que não há aulas pendentes (ver Definições).
     */
    suspend fun terminarSessaoEApagarDados() {
        terminarSessao()
        pt.cadernetadigital.app.ui.ficha.FichaPdf.apagarTodas(appContext)
        alunoDao.apagarTudo()
        aulaDao.apagarTudo()
        marcacaoDao.apagarTudo()
    }

    /** Toque numa notificação com a app aberta: volta ao primeiro separador. */
    val abrirPrincipal = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    fun terminarSessao() {
        ouvirDefinicoesJob?.cancel()
        if (firebaseConfigurado) authRepository.sair()
        userRepository.limparUtilizadorGuardado()
        // Depois de sair: uma verificação a meio já não volta a pôr nada.
        desligarNotificacoes(appContext, this)
    }
}
