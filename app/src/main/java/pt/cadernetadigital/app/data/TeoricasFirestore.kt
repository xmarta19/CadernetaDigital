package pt.cadernetadigital.app.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import pt.cadernetadigital.app.model.MudancasTeorica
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

    private fun ouvir(query: Query): Flow<List<Teorica>> =
        query.ouvir { docs -> docs.mapNotNull(::paraTeorica).sortedBy { it.inicio } }.dados()

    /** Nomes de todos os alunos da escola (só o nome e se estão ativos). */
    fun nomesDosAlunos(): Flow<List<NomeAluno>> = db.collection("nomes").ouvir { docs ->
        docs.mapNotNull { d ->
            NomeAluno(d.id, d.getString("nome") ?: return@mapNotNull null, d.getBoolean("ativo") != false)
        }.sortedBy { it.nome }
    }.dados()

    /**
     * Junta as mudanças ao que está no Firestore (numa transação), para não apagar o que outra
     * pessoa mudou entretanto. Se a teórica já foi cancelada, não há nada a gravar.
     */
    suspend fun guardar(id: String, mudancas: MudancasTeorica) {
        val ref = teoricas.document(id)
        db.runTransaction { t ->
            val doc = t.get(ref)
            if (!doc.exists()) return@runTransaction null
            val atual = (doc.get("presencas") as? List<*>)?.filterIsInstance<String>().orEmpty()
            t.update(
                ref,
                buildMap<String, Any> {
                    put("presencas", mudancas.aplicarA(atual))
                    mudancas.sumario?.let { put("sumario", it) }
                },
            )
            null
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
