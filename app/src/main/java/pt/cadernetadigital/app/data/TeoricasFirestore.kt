package pt.cadernetadigital.app.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import pt.cadernetadigital.app.model.NomeAluno
import pt.cadernetadigital.app.model.Teorica

/** Aulas teóricas e nomes dos alunos no Firestore. Quem as marca é a secretaria, no painel. */
class TeoricasFirestore(private val db: FirebaseFirestore) {

    private val teoricas get() = db.collection("teoricas")

    /** Teóricas dadas pelo instrutor. */
    fun doInstrutor(instrutorId: String): Flow<List<Teorica>> = ouvir(teoricas.whereEqualTo("instrutorId", instrutorId))

    /** Teóricas que ainda não acabaram (qualquer aluno pode ir). Começa no início do dia, para incluir a de agora. */
    fun aPartirDe(inicio: Long): Flow<List<Teorica>> = ouvir(teoricas.whereGreaterThanOrEqualTo("inicio", inicio))

    /** Teóricas do instrutor a partir de [desde], lidas de uma vez do servidor (notificações). */
    suspend fun lerDoInstrutor(instrutorId: String, desde: Long): List<Teorica> =
        teoricas.whereGreaterThanOrEqualTo("inicio", desde).get(Source.SERVER).await().documents
            .mapNotNull(::paraTeorica).filter { it.instrutorId == instrutorId }

    /** Teóricas a que o aluno foi. */
    fun doAluno(alunoId: String): Flow<List<Teorica>> = ouvir(teoricas.whereArrayContains("presencas", alunoId))

    private fun ouvir(query: Query): Flow<List<Teorica>> = callbackFlow {
        val registo = query.addSnapshotListener { snap, erro ->
            if (erro != null) {
                close(erro)
                return@addSnapshotListener
            }
            trySend(snap?.documents.orEmpty().mapNotNull(::paraTeorica).sortedBy { it.inicio })
        }
        awaitClose { registo.remove() }
    }

    /** Nomes de todos os alunos da escola (só o nome e se estão ativos). */
    fun nomesDosAlunos(): Flow<List<NomeAluno>> = callbackFlow {
        val registo = db.collection("nomes").addSnapshotListener { snap, erro ->
            if (erro != null) {
                close(erro)
                return@addSnapshotListener
            }
            trySend(
                snap?.documents.orEmpty().mapNotNull { d ->
                    NomeAluno(d.id, d.getString("nome") ?: return@mapNotNull null, d.getBoolean("ativo") != false)
                }.sortedBy { it.nome },
            )
        }
        awaitClose { registo.remove() }
    }

    /**
     * Junta e tira presenças sobre a lista que está no Firestore (numa transação), para não apagar
     * o que outra pessoa mudou entretanto. O sumário fica o que se escreveu.
     */
    suspend fun guardar(id: String, adicionar: List<String>, remover: List<String>, sumario: String) {
        val ref = teoricas.document(id)
        db.runTransaction { t ->
            val atual = (t.get(ref).get("presencas") as? List<*>)?.filterIsInstance<String>().orEmpty()
            val novas = (atual - remover.toSet()) + adicionar.filter { it !in atual }
            t.update(ref, mapOf("presencas" to novas, "sumario" to sumario))
        }.await()
    }

    private fun paraTeorica(doc: DocumentSnapshot): Teorica? = Teorica(
        id = doc.id,
        instrutorId = doc.getString("instrutorId") ?: return null,
        inicio = doc.getLong("inicio") ?: return null,
        blocos = doc.getLong("blocos")?.toInt() ?: 1,
        tema = doc.getString("tema").orEmpty(),
        sumario = doc.getString("sumario").orEmpty(),
        presencas = (doc.get("presencas") as? List<*>)?.filterIsInstance<String>().orEmpty(),
    )
}
