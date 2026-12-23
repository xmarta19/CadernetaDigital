package pt.cadernetadigital.app

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import pt.cadernetadigital.app.data.EscolaFirestore
import pt.cadernetadigital.app.data.ExamesFirestore
import pt.cadernetadigital.app.data.TeoricasFirestore
import pt.cadernetadigital.app.model.DefinicoesEscola
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import pt.cadernetadigital.app.data.AulasFirestore
import pt.cadernetadigital.app.data.ContaDesativadaException
import pt.cadernetadigital.app.data.CopiaLocal
import pt.cadernetadigital.app.data.AuthRepository
import pt.cadernetadigital.app.data.MarcacoesFirestore
import pt.cadernetadigital.app.data.Preferencias
import pt.cadernetadigital.app.data.Rede
import pt.cadernetadigital.app.data.RegistosLocais
import pt.cadernetadigital.app.data.UserRepository
import pt.cadernetadigital.app.data.local.AppDatabase
import pt.cadernetadigital.app.model.Perfil
import pt.cadernetadigital.app.model.Utilizador
import pt.cadernetadigital.app.notificacoes.desligarNotificacoes
import kotlin.time.Duration.Companion.seconds

/**
 * Injeção de dependências manual (sem Hilt).
 * Cria os repositórios uma vez e os ViewModels recebem-nos a partir daqui.
 */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext

    /** Falso quando falta o google-services.json (o projeto compila, mas não há Firebase). */
    val firebaseConfigurado: Boolean = FirebaseApp.getApps(appContext).isNotEmpty()

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }

    /**
     * Tudo o que fala com o Firestore. Guarda no telemóvel o que já se viu, para ler sem rede.
     * Ao terminar a sessão essa cópia é apagada e cria-se outro.
     */
    private inner class Servidor {
        val firestore: FirebaseFirestore = FirebaseFirestore.getInstance().apply {
            firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                .build()
        }
        val utilizadores = UserRepository(firestore, preferencias)
        val aulas = AulasFirestore(firestore)
        val marcacoes = MarcacoesFirestore(firestore)
        val exames = ExamesFirestore(firestore)
        val teoricas = TeoricasFirestore(firestore)
        val escola = EscolaFirestore(firestore)
    }

    private var servidorAtual: Servidor? = null
    private val servidor: Servidor
        get() = synchronized(this) { servidorAtual ?: Servidor().also { servidorAtual = it } }

    val userRepository get() = servidor.utilizadores
    val aulasFirestore get() = servidor.aulas
    val marcacoesFirestore get() = servidor.marcacoes
    val examesFirestore get() = servidor.exames
    val teoricasFirestore get() = servidor.teoricas

    private val db by lazy { AppDatabase.criar(appContext) }
    val alunoDao by lazy { db.alunoDao() }
    val aulaDao by lazy { db.aulaDao() }
    val marcacaoDao by lazy { db.marcacaoDao() }
    val presencasDao by lazy { db.presencasDao() }
    val registos by lazy { RegistosLocais(appContext, aulaDao, presencasDao) }

    val preferencias by lazy { Preferencias(appContext) }
    val authRepository by lazy { AuthRepository(auth) }
    val rede by lazy { Rede(appContext) }

    private val _definicoes by lazy { MutableStateFlow(preferencias.definicoes()) }

    /** Regras da escola (mínimo de aulas, horário, durações). Guardadas no telemóvel para funcionar sem rede. */
    val definicoes: StateFlow<DefinicoesEscola> get() = _definicoes

    private val escopo = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var ouvirDefinicoesJob: Job? = null
    private var emDia = false
    private val _copiaLocal = MutableStateFlow<CopiaLocal?>(null)

    /** Null com os dados em dia. Senão, o que se vê é a cópia do telemóvel. */
    val copiaLocal: StateFlow<CopiaLocal?> = _copiaLocal.asStateFlow()

    /**
     * Ouve as definições da escola (uma vez por sessão). Todos os perfis as leem, por isso esta
     * leitura também diz se há ligação ao servidor.
     */
    fun ouvirDefinicoes() {
        if (!firebaseConfigurado || ouvirDefinicoesJob?.isActive == true) return
        ouvirDefinicoesJob = escopo.launch {
            try {
                servidor.escola.definicoes().collectLatest { leitura ->
                    (leitura.dados ?: DefinicoesEscola().takeIf { leitura.doServidor })?.let { d ->
                        _definicoes.value = d
                        preferencias.guardarDefinicoes(d)
                    }
                    if (leitura.doServidor) {
                        emDia = true
                        marcarAtualizado()
                        _copiaLocal.value = null
                    } else {
                        marcarAtualizado()
                        emDia = false
                        // Ao abrir, a cópia aparece primeiro e o servidor responde logo a seguir.
                        if (rede.temInternet()) delay(5.seconds)
                        _copiaLocal.value = CopiaLocal(preferencias.atualizadoEm)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Escola", "Não foi possível ler as definições da escola", e)
                emDia = false
                _copiaLocal.value = CopiaLocal(preferencias.atualizadoEm)
            }
        }
    }

    /** Com a ligação ativa, o que está no telemóvel está certo até este momento. */
    fun marcarAtualizado() {
        if (emDia) preferencias.atualizadoEm = System.currentTimeMillis()
    }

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
            Log.w("Perfil", "Não foi possível atualizar o perfil", e)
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
     * Termina a sessão e apaga os dados guardados no telemóvel, menos os registos por enviar
     * (ver [apagarDadosLocais]). O botão das Definições só deixa sair depois de enviados.
     */
    suspend fun terminarSessaoEApagarDados() {
        terminarSessao()
        apagarDadosLocais()
        apagarCopiaDoFirestore()
    }

    /** Liga o Firestore de novo, sem esperar pela próxima tentativa dele (pode demorar 1 minuto). */
    suspend fun religarFirestore() {
        servidor.firestore.disableNetwork().await()
        servidor.firestore.enableNetwork().await()
    }

    /**
     * Aulas, alunos, marcações e fichas em PDF guardados no telemóvel. As aulas e as presenças que ainda não
     * chegaram ao servidor ficam: só o instrutor que as registou as vê e envia, quando voltar a entrar.
     */
    suspend fun apagarDadosLocais() {
        pt.cadernetadigital.app.ui.ficha.FichaPdf.apagarTodas(appContext)
        alunoDao.apagarTudo()
        aulaDao.apagarEnviadas()
        marcacaoDao.apagarTudo()
    }

    private suspend fun apagarCopiaDoFirestore() {
        if (!firebaseConfigurado) return
        try {
            servidor.firestore.terminate().await()
            servidor.firestore.clearPersistence().await()
        } catch (e: Exception) {
            Log.w("Sessao", "A cópia do Firestore não foi apagada", e)
        } finally {
            // Só agora: um Servidor novo a meio abria a cópia que se está a apagar.
            synchronized(this) { servidorAtual = null }
        }
    }

    /** Toque numa notificação com a app aberta: volta ao primeiro separador. */
    val abrirPrincipal = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    fun terminarSessao() {
        pararDeOuvir()
        if (firebaseConfigurado) authRepository.sair()
        userRepository.limparUtilizadorGuardado()
        // Depois de sair: uma verificação a meio já não volta a pôr nada.
        desligarNotificacoes(appContext, this)
    }

    /** Entrou outra pessoa sem a anterior ter terminado a sessão: dela só fica o que está por enviar, sem se ver. */
    suspend fun apagarDadosDoAnterior() {
        pararDeOuvir()
        desligarNotificacoes(appContext, this)
        apagarDadosLocais()
        apagarCopiaDoFirestore()
    }

    private fun pararDeOuvir() {
        ouvirDefinicoesJob?.cancel()
        emDia = false
        _copiaLocal.value = null
        preferencias.atualizadoEm = null
    }
}
