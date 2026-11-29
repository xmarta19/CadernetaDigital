package pt.cadernetadigital.app.data

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.tasks.await

/** Login com email e password ou com conta Google (Firebase Authentication). */
class AuthRepository(private val auth: FirebaseAuth) {

    /** UID de quem tem sessão iniciada, ou null. O Firebase guarda a sessão mesmo sem rede. */
    val uidAtual: String? get() = auth.currentUser?.uid

    /** Entra com email e password e devolve o utilizador do Firebase. */
    suspend fun entrar(email: String, password: String): FirebaseUser {
        val resultado = auth.signInWithEmailAndPassword(email.trim(), password).await()
        return resultado.user ?: error("Login sem utilizador")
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
