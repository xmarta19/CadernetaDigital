package pt.cadernetadigital.app

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import pt.cadernetadigital.app.data.AulasFirestore
import pt.cadernetadigital.app.data.AuthRepository
import pt.cadernetadigital.app.data.LessonRepository
import pt.cadernetadigital.app.data.OnlineLessonRepository
import pt.cadernetadigital.app.data.Rede
import pt.cadernetadigital.app.data.Preferencias
import pt.cadernetadigital.app.data.UserRepository
import pt.cadernetadigital.app.model.Perfil
import pt.cadernetadigital.app.model.Utilizador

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

    val preferencias by lazy { Preferencias(appContext) }
    val authRepository by lazy { AuthRepository(auth) }
    val userRepository by lazy { UserRepository(firestore, preferencias) }
    val rede by lazy { Rede(appContext) }
    val aulasFirestore by lazy { AulasFirestore(firestore) }

    /** Abordagem usada para gravar as aulas. A abordagem B (offline-first) entra no passo seguinte. */
    val lessonRepository: LessonRepository by lazy { OnlineLessonRepository(aulasFirestore, rede) }

    /** Quem já tem sessão iniciada (guardado no telemóvel), ou null se tiver de fazer login. */
    fun utilizadorAtual(): Utilizador? {
        if (!firebaseConfigurado) return null
        val uid = authRepository.uidAtual ?: return null
        return userRepository.utilizadorGuardado(uid)
    }

    /** Perfil de quem já tem sessão iniciada, para abrir a app no ecrã certo. */
    fun perfilComSessao(): Perfil? = utilizadorAtual()?.perfil

    fun terminarSessao() {
        if (firebaseConfigurado) authRepository.sair()
        userRepository.limparUtilizadorGuardado()
    }
}
