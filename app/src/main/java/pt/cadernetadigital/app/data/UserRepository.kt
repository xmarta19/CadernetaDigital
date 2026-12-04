package pt.cadernetadigital.app.data

import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import pt.cadernetadigital.app.model.Perfil
import pt.cadernetadigital.app.model.normalizarCodigo
import pt.cadernetadigital.app.model.Utilizador

/** A conta autenticou-se, mas não tem perfil nem convite da escola. */
class SemAcessoException : Exception("Conta sem perfil nem convite")

/** A escola desativou o acesso desta pessoa. Os dados ficam guardados, mas não pode entrar. */
class ContaDesativadaException : Exception("Conta desativada")

/** O código de ativação não existe, já foi usado, ou é de outro email. */
class CodigoInvalidoException : Exception("Código de ativação inválido")

/**
 * A conta não tem perfil e o email não está confirmado, por isso o convite não pode ser usado.
 * Acontece com contas de email e password criadas na consola (as contas Google vêm confirmadas).
 */
class EmailPorConfirmarException : Exception("Email por confirmar")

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
            if (doc.getBoolean("ativo") == false) throw ContaDesativadaException()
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
        if (email.isNullOrEmpty()) throw SemAcessoException()
        if (!conta.isEmailVerified) throw EmailPorConfirmarException()

        val refConvite = firestore.collection(CONVITES).document(email)
        val convite = refConvite.get().await()
        if (!convite.exists()) throw SemAcessoException()
        val utilizador = paraUtilizador(conta.uid, convite) ?: throw SemAcessoException()

        val dados = buildMap<String, Any> {
            put("nome", utilizador.nome)
            put("role", utilizador.perfil.valor)
            put("email", email)
            utilizador.instrutorId?.let { put("instrutorId", it) }
        }
        // Perfil criado e convite apagado juntos: o convite não volta a servir (as regras exigem as duas coisas).
        firestore.runBatch { lote ->
            lote.set(firestore.collection(USERS).document(conta.uid), dados)
            // Só o nome, para os instrutores marcarem as presenças nas teóricas.
            if (utilizador.perfil == Perfil.ALUNO) lote.set(firestore.collection(NOMES).document(conta.uid), mapOf("nome" to utilizador.nome))
            lote.delete(refConvite)
        }.await()
        return utilizador
    }

    /**
     * Ativa a conta de email e password com o código que a escola deu.
     * Cria o perfil igual ao da ativação e apaga o código no mesmo lote (as regras exigem as duas coisas juntas).
     * Se a pessoa já tiver perfil, devolve-o.
     */
    suspend fun ativar(conta: FirebaseUser, codigoEscrito: String): Utilizador {
        val existente = firestore.collection(USERS).document(conta.uid).get().await()
        if (existente.exists()) {
            if (existente.getBoolean("ativo") == false) throw ContaDesativadaException()
            return (paraUtilizador(conta.uid, existente) ?: throw SemAcessoException())
                .also(preferencias::guardarUtilizador)
        }

        val codigo = normalizarCodigo(codigoEscrito)
        val email = conta.email?.trim()?.lowercase() ?: throw SemAcessoException()
        val refAtivacao = firestore.collection(ATIVACOES).document(codigo)
        // As regras recusam ler um código que não existe ou que é de outro email: as duas coisas dão o mesmo erro.
        val ativacao = try {
            refAtivacao.get().await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) throw CodigoInvalidoException()
            throw e
        }
        if (!ativacao.exists()) throw CodigoInvalidoException()
        val utilizador = paraUtilizador(conta.uid, ativacao) ?: throw CodigoInvalidoException()

        val dados = buildMap<String, Any> {
            put("nome", utilizador.nome)
            put("role", utilizador.perfil.valor)
            put("email", email)
            put("ativacao", codigo)
            utilizador.instrutorId?.let { put("instrutorId", it) }
        }
        firestore.runBatch { lote ->
            lote.set(firestore.collection(USERS).document(conta.uid), dados)
            // Só o nome, para os instrutores marcarem as presenças nas teóricas.
            if (utilizador.perfil == Perfil.ALUNO) lote.set(firestore.collection(NOMES).document(conta.uid), mapOf("nome" to utilizador.nome))
            lote.delete(refAtivacao)
        }.await()
        preferencias.guardarUtilizador(utilizador)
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
                    // Alunos desativados pela escola não aparecem ao instrutor.
                    .filter { it.getBoolean("ativo") != false }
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
        const val NOMES = "nomes"
        const val CONVITES = "convites"
        const val ATIVACOES = "ativacoes"
    }
}
