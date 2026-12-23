package pt.cadernetadigital.app.ui.login

import android.content.Context
import android.util.Log
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pt.cadernetadigital.app.AppContainer
import pt.cadernetadigital.app.CadernetaApp
import pt.cadernetadigital.app.data.CodigoInvalidoException
import pt.cadernetadigital.app.data.ContaJaExisteException
import pt.cadernetadigital.app.data.ContaDesativadaException
import pt.cadernetadigital.app.data.EmailPorConfirmarException
import pt.cadernetadigital.app.data.SemAcessoException
import pt.cadernetadigital.app.model.Perfil

data class LoginEstado(
    val email: String = "",
    val password: String = "",
    /** Verdadeiro no ecrã "Ativar conta" (primeira vez com email e password). */
    val ativar: Boolean = false,
    val codigo: String = "",
    /** Aviso que não é erro, por exemplo depois de pedir uma password nova. */
    val info: String? = null,
    val aCarregar: Boolean = false,
    val erro: String? = null,
    /** Preenchido quando o login acaba bem. O ecrã navega e depois chama [LoginViewModel.navegou]. */
    val destino: Perfil? = null,
)

class LoginViewModel(private val container: AppContainer) : ViewModel() {

    // Se a app acabou de terminar a sessão por a conta ter sido desativada, mostra porquê.
    private val _estado = MutableStateFlow(LoginEstado(erro = container.consumirAvisoLogin()))
    val estado: StateFlow<LoginEstado> = _estado.asStateFlow()

    fun mudarEmail(valor: String) = _estado.update { it.copy(email = valor, erro = null) }

    fun mudarPassword(valor: String) = _estado.update { it.copy(password = valor, erro = null) }

    fun mudarCodigo(valor: String) = _estado.update { it.copy(codigo = valor.take(12), erro = null) }

    /** Troca entre "Entrar" e "Ativar conta". O email fica, o resto limpa-se. */
    fun mudarParaAtivar(ativar: Boolean) = _estado.update {
        it.copy(ativar = ativar, password = "", codigo = "", erro = null, info = null)
    }

    /** Primeira vez: cria a conta com a password escolhida e ativa-a com o código da escola. */
    fun ativar() {
        val atual = _estado.value
        validarAtivacao(atual.email, atual.codigo, atual.password)?.let { erro ->
            _estado.update { it.copy(erro = erro) }
            return
        }
        concluirLogin(
            autenticar = { container.authRepository.criarOuEntrar(atual.email, atual.password) },
            obterPerfil = { conta -> container.userRepository.ativar(conta, atual.codigo) },
        )
    }

    /** Envia um email com um link para escolher uma password nova. */
    fun pedirNovaPassword() {
        val atual = _estado.value
        if (atual.aCarregar) return
        validarEmail(atual.email)?.let { erro ->
            _estado.update { it.copy(erro = erro, info = null) }
            return
        }
        if (!container.firebaseConfigurado || semInternet()) return
        _estado.update { it.copy(aCarregar = true, erro = null, info = null) }
        viewModelScope.launch {
            try {
                container.authRepository.pedirNovaPassword(atual.email)
                _estado.update {
                    it.copy(aCarregar = false, info = "Se este email tiver conta, vais receber um link para escolher uma password nova. Vê também o spam.")
                }
            } catch (e: Exception) {
                Log.w(TAG, "Pedido de password nova falhou", e)
                _estado.update { it.copy(aCarregar = false, erro = mensagemDeErro(e)) }
            }
        }
    }

    fun entrar() {
        val atual = _estado.value
        validarLogin(atual.email, atual.password)?.let { erro ->
            _estado.update { it.copy(erro = erro) }
            return
        }
        concluirLogin(autenticar = { container.authRepository.entrar(atual.email, atual.password) })
    }

    /** O [activityContext] só é usado durante a chamada, para abrir a janela de escolha de conta. */
    fun entrarComGoogle(activityContext: Context) {
        concluirLogin(autenticar = { container.authRepository.entrarComGoogle(activityContext) })
    }

    fun navegou() = _estado.update { it.copy(destino = null) }

    private fun concluirLogin(
        autenticar: suspend () -> FirebaseUser,
        obterPerfil: suspend (FirebaseUser) -> pt.cadernetadigital.app.model.Utilizador =
            { conta -> container.userRepository.obterUtilizador(conta) },
    ) {
        if (_estado.value.aCarregar) return
        if (!container.firebaseConfigurado) {
            _estado.update { it.copy(erro = "O Firebase não está configurado (falta o google-services.json).") }
            return
        }
        if (semInternet()) return

        _estado.update { it.copy(aCarregar = true, erro = null, info = null) }
        viewModelScope.launch {
            try {
                val conta = autenticar()
                val anterior = container.preferencias.ultimoUid
                val utilizador = obterPerfil(conta)
                // Se entrou outra pessoa sem a anterior ter terminado a sessão, dela só fica o que está por enviar.
                if (anterior != null && anterior != utilizador.uid) container.apagarDadosDoAnterior()

                if (utilizador.perfil == Perfil.SECRETARIA || utilizador.perfil == Perfil.ADMIN) {
                    container.terminarSessaoEApagarDados()
                    _estado.update { it.copy(aCarregar = false, erro = "Este perfil usa o painel web, não a app. Abre o painel no computador.") }
                } else {
                    _estado.update { it.copy(aCarregar = false, destino = utilizador.perfil, password = "", codigo = "") }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Login falhou", e)
                // Se o Auth aceitou mas o perfil falhou, não deixa a sessão meio aberta. O último utilizador
                // continua guardado, para se saber de quem são os dados que estão no telemóvel.
                container.authRepository.sair()
                _estado.update { it.copy(aCarregar = false, erro = mensagemDeErro(e)) }
            }
        }
    }

    /** Sem rede avisa logo, em vez de esperar que o Firebase desista. */
    private fun semInternet(): Boolean {
        if (container.rede.temInternet()) return false
        _estado.update { it.copy(erro = SEM_INTERNET, info = null) }
        return true
    }

    /** Mensagem para o utilizador, ou null quando não há nada a dizer (cancelou a escolha de conta). */
    private fun mensagemDeErro(e: Exception): String? = when (e) {
        is GetCredentialCancellationException -> null
        is NoCredentialException -> "Não há nenhuma conta Google neste telemóvel."
        is GetCredentialException -> "Não foi possível entrar com Google. Tenta outra vez."
        // A password fraca é um tipo de credencial inválida: tem de vir antes.
        is FirebaseAuthWeakPasswordException -> "Essa password é fraca. Usa pelo menos $MIN_PASSWORD caracteres, com letras e números."
        is ContaJaExisteException -> "Já existe uma conta com este email e outra password. Se já a ativaste, volta a \"Entrar\"."
        is FirebaseAuthInvalidCredentialsException,
        is FirebaseAuthInvalidUserException -> "Email ou password errados. Confirma os dois e tenta outra vez."
        is FirebaseNetworkException -> SEM_INTERNET
        is FirebaseTooManyRequestsException -> "Demasiadas tentativas. Espera um pouco e tenta outra vez."
        is SemAcessoException -> "Esta conta não tem acesso. Pede à escola um convite para o teu email."
        is ContaDesativadaException -> AppContainer.MENSAGEM_DESATIVADA
        is EmailPorConfirmarException ->
            "Esta conta ainda não está ativada. Toca em \"Tenho um código da escola\" e usa o código que a escola te deu."
        is CodigoInvalidoException -> "O código não está certo, já foi usado, ou é de outro email. Confirma com a escola."
        is FirebaseFirestoreException ->
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) "Sem permissão para ler o teu perfil. Pede à escola para confirmar o teu acesso."
            else "Não foi possível ler o perfil. Tenta outra vez."
        else -> "Não foi possível entrar. Tenta outra vez."
    }

    companion object {
        private const val TAG = "Login"
        private const val SEM_INTERNET = "Sem ligação à internet. Tenta outra vez."

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as CadernetaApp
                LoginViewModel(app.container)
            }
        }
    }
}
