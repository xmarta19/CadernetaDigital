package pt.cadernetadigital.app.data

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.tasks.await

/** Ao ativar: já existe uma conta com este email, com outra password. */
class ContaJaExisteException : Exception("Já existe uma conta com este email")

/** Login com email e password ou com conta Google (Firebase Authentication). */
class AuthRepository(private val auth: FirebaseAuth) {

    /** UID de quem tem sessão iniciada, ou null. O Firebase guarda a sessão mesmo sem rede. */
    val uidAtual: String? get() = auth.currentUser?.uid

    /** Conta com sessão iniciada, ou null. */
    val contaAtual: FirebaseUser? get() = auth.currentUser

    /** Entra com email e password e devolve o utilizador do Firebase. */
    suspend fun entrar(email: String, password: String): FirebaseUser {
        val resultado = auth.signInWithEmailAndPassword(email.trim(), password).await()
        return resultado.user ?: error("Login sem utilizador")
    }

    /**
     * Para ativar a conta: cria a conta de email e password com a password que a pessoa escolheu.
     * Se a conta já existir (por exemplo, uma ativação que falhou a meio), entra nela com essa password.
     */
    suspend fun criarOuEntrar(email: String, password: String): FirebaseUser {
        val limpo = email.trim()
        val resultado = try {
            auth.createUserWithEmailAndPassword(limpo, password).await()
        } catch (_: FirebaseAuthUserCollisionException) {
            try {
                auth.signInWithEmailAndPassword(limpo, password).await()
            } catch (_: FirebaseAuthInvalidCredentialsException) {
                throw ContaJaExisteException()
            }
        }
        return resultado.user ?: error("Login sem utilizador")
    }

    /**
     * Pede ao Firebase um email com um link para escolher uma password nova.
     * Por segurança, o Firebase não diz se o email tem conta.
     */
    suspend fun pedirNovaPassword(email: String) {
        auth.setLanguageCode("pt")
        auth.sendPasswordResetEmail(email.trim()).await()
    }

    /**
     * Mostra a escolha de conta Google e entra no Firebase com essa conta.
     * Precisa de um contexto de Activity, porque abre a janela do sistema.
     */
    suspend fun entrarComGoogle(activityContext: Context): FirebaseUser {
        val opcao = GetSignInWithGoogleOption.Builder(webClientId(activityContext)).build()
        val pedido = GetCredentialRequest.Builder().addCredentialOption(opcao).build()
        val credencial = CredentialManager.create(activityContext)
            .getCredential(activityContext, pedido)
            .credential

        if (credencial !is CustomCredential ||
            credencial.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            error("Credencial inesperada: ${credencial.type}")
        }
        val idToken = GoogleIdTokenCredential.createFrom(credencial.data).idToken
        val resultado = auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
        return resultado.user ?: error("Login sem utilizador")
    }

    fun sair() = auth.signOut()

    /**
     * ID do cliente web do projeto Firebase. O plugin google-services cria este texto a partir
     * do google-services.json. É lido assim para o projeto compilar mesmo sem esse ficheiro.
     */
    @Suppress("DiscouragedApi") // lido pelo nome de propósito, para compilar sem o google-services.json
    private fun webClientId(context: Context): String {
        val id = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        check(id != 0) { "Falta o default_web_client_id (google-services.json)" }
        return context.getString(id)
    }
}
