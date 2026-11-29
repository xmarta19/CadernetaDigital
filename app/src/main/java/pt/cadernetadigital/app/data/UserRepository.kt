package pt.cadernetadigital.app.data

import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import pt.cadernetadigital.app.model.Perfil
import pt.cadernetadigital.app.model.Utilizador

/** A conta autenticou-se, mas não tem perfil nem convite da escola. */
class SemAcessoException : Exception("Conta sem perfil nem convite")

/**
 * Documentos `users/{uid}` e `convites/{email}` no Firestore.
 *
 * Como funciona o acesso:
 * - Contas criadas pela escola na consola já têm o documento `users/{uid}`.
 * - Com Google, a conta aparece sozinha e sem perfil. A escola cria antes um convite com o email
 *   (`convites/{email}`, com nome, role e instrutorId). No primeiro login, a app copia o convite
 *   para `users/{uid}`. As regras do Firestore só deixam criar o perfil se for igual ao convite.
 */
class UserRepository(
    private val firestore: FirebaseFirestore,
    private val preferencias: Preferencias,
) {

    /** Lê o perfil (ou cria-o a partir do convite) e guarda-o no telemóvel. */
    suspend fun obterUtilizador(conta: FirebaseUser): Utilizador {
        val doc = firestore.collection(USERS).document(conta.uid).get().await()
        val utilizador = if (doc.exists()) {
            paraUtilizador(conta.uid, doc) ?: throw SemAcessoException()
        } else {
            criarAPartirDoConvite(conta)
        }
        preferencias.guardarUtilizador(utilizador)
        return utilizador
    }

    private suspend fun criarAPartirDoConvite(conta: FirebaseUser): Utilizador {
        val email = conta.email?.trim()?.lowercase()
        // O email tem de estar verificado (as contas Google estão). Senão qualquer pessoa
        // podia criar uma conta com o email de outra e usar o convite dela.
        if (email.isNullOrEmpty() || !conta.isEmailVerified) throw SemAcessoException()

        val convite = firestore.collection(CONVITES).document(email).get().await()
        if (!convite.exists()) throw SemAcessoException()
        val utilizador = paraUtilizador(conta.uid, convite) ?: throw SemAcessoException()

        val dados = buildMap<String, Any> {
            put("nome", utilizador.nome)
            put("role", utilizador.perfil.valor)
            put("email", email)
            utilizador.instrutorId?.let { put("instrutorId", it) }
        }
        firestore.collection(USERS).document(conta.uid).set(dados).await()
        return utilizador
    }

    private fun paraUtilizador(uid: String, doc: DocumentSnapshot): Utilizador? {
        val perfil = Perfil.deValor(doc.getString("role")) ?: return null
        return Utilizador(
            uid = uid,
            nome = doc.getString("nome") ?: "",
            perfil = perfil,
            instrutorId = doc.getString("instrutorId"),
        )
    }

    /** Alunos de um instrutor, atualizados em tempo real, por ordem alfabética. */
    fun alunosDoInstrutor(instrutorId: String): Flow<List<Utilizador>> = callbackFlow {
        // O filtro por instrutorId é obrigatório: as regras recusam consultas sem ele.
        val registo = firestore.collection(USERS)
            .whereEqualTo("instrutorId", instrutorId)
            .addSnapshotListener { snap, erro ->
                if (erro != null) {
                    close(erro)
                    return@addSnapshotListener
                }
                val alunos = snap?.documents.orEmpty()
                    .mapNotNull { paraUtilizador(it.id, it) }
                    .filter { it.perfil == Perfil.ALUNO }
                    .sortedBy { it.nome.lowercase() }
                trySend(alunos)
            }
        awaitClose { registo.remove() }
    }

    fun utilizadorGuardado(uid: String): Utilizador? = preferencias.utilizadorGuardado(uid)

    fun limparUtilizadorGuardado() = preferencias.limparUtilizador()

    private companion object {
        const val USERS = "users"
        const val CONVITES = "convites"
    }
}
