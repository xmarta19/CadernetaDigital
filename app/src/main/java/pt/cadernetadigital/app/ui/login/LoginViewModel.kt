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
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pt.cadernetadigital.app.AppContainer
import pt.cadernetadigital.app.CadernetaApp
import pt.cadernetadigital.app.data.SemAcessoException
import pt.cadernetadigital.app.model.Perfil

data class LoginEstado(
    val email: String = "",
    val password: String = "",
    val aCarregar: Boolean = false,
    val erro: String? = null,
    /** Preenchido quando o login acaba bem. O ecrã navega e depois chama [LoginViewModel.navegou]. */
    val destino: Perfil? = null,
)

class LoginViewModel(private val container: AppContainer) : ViewModel() {

    private val _estado = MutableStateFlow(LoginEstado())
    val estado: StateFlow<LoginEstado> = _estado.asStateFlow()

    fun mudarEmail(valor: String) = _estado.update { it.copy(email = valor, erro = null) }

    fun mudarPassword(valor: String) = _estado.update { it.copy(password = valor, erro = null) }

    fun entrar() {
        val atual = _estado.value
        validarLogin(atual.email, atual.password)?.let { erro ->
            _estado.update { it.copy(erro = erro) }
            return
        }
        concluirLogin { container.authRepository.entrar(atual.email, atual.password) }
    }

    /** O [activityContext] só é usado durante a chamada, para abrir a janela de escolha de conta. */
    fun entrarComGoogle(activityContext: Context) {
        concluirLogin { container.authRepository.entrarComGoogle(activityContext) }
    }

    fun navegou() = _estado.update { it.copy(destino = null) }

    private fun concluirLogin(autenticar: suspend () -> FirebaseUser) {
        if (_estado.value.aCarregar) return
        if (!container.firebaseConfigurado) {
            _estado.update { it.copy(erro = "O Firebase não está configurado (falta o google-services.json).") }
            return
        }

        _estado.update { it.copy(aCarregar = true, erro = null) }
        viewModelScope.launch {
            try {
                val conta = autenticar()
                val utilizador = container.userRepository.obterUtilizador(conta)

                if (utilizador.perfil == Perfil.SECRETARIA || utilizador.perfil == Perfil.ADMIN) {
                    container.terminarSessao()
                    _estado.update { it.copy(aCarregar = false, erro = "Este perfil usa o painel web, não a app.") }
                } else {
                    _estado.update { it.copy(aCarregar = false, destino = utilizador.perfil, password = "") }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Login falhou", e)
                // Se o Auth aceitou mas o perfil falhou, não deixa a sessão meio aberta.
                container.terminarSessao()
                _estado.update { it.copy(aCarregar = false, erro = mensagemDeErro(e)) }
            }
        }
    }

    /** Mensagem para o utilizador, ou null quando não há nada a dizer (cancelou a escolha de conta). */
    private fun mensagemDeErro(e: Exception): String? = when (e) {
        is GetCredentialCancellationException -> null
        is NoCredentialException -> "Não há nenhuma conta Google neste telemóvel."
        is GetCredentialException -> "Não foi possível entrar com Google. Tenta outra vez."
        is FirebaseAuthInvalidCredentialsException,
        is FirebaseAuthInvalidUserException -> "Email ou password errados."
        is FirebaseNetworkException -> "Sem ligação à internet. Tenta outra vez."
        is FirebaseTooManyRequestsException -> "Demasiadas tentativas. Espera um pouco e tenta outra vez."
        is SemAcessoException -> "Esta conta não tem acesso. Pede à escola um convite para o teu email."
        is FirebaseFirestoreException ->
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) "Sem permissão para ler o perfil."
            else "Não foi possível ler o perfil. Tenta outra vez."
        else -> "Não foi possível entrar. Tenta outra vez."
    }

    companion object {
        private const val TAG = "Login"

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as CadernetaApp
                LoginViewModel(app.container)
            }
        }
    }
}
