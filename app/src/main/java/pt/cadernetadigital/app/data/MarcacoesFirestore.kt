package pt.cadernetadigital.app.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import pt.cadernetadigital.app.model.EstadoMarcacao
import pt.cadernetadigital.app.model.Marcacao

/** O bloco já tem uma marcação (de outro aluno ou um pedido). */
class HorarioOcupadoException : Exception("Horário ocupado")

/**
 * Marcações no Firestore.
 *
 * - `marcacoes/{instrutorId_inicio}`: a marcação completa (aluno, estado...). Só a veem o instrutor,
 *   o aluno dessa marcação, a secretaria e o admin.
 * - `ocupacao/{instrutorId_inicio}`: só diz que o bloco está ocupado (instrutor e hora, sem aluno).
 *   É o que o aluno lê para ver os horários livres, sem ficar a saber quem são os outros alunos.
 *
 * Os dois documentos são sempre criados e apagados juntos, numa transação.
 */
class MarcacoesFirestore(private val db: FirebaseFirestore) {

    private val marcacoes get() = db.collection("marcacoes")
    private val ocupacao get() = db.collection("ocupacao")

    fun doInstrutor(instrutorId: String): Flow<List<Marcacao>> = ouvir("instrutorId", instrutorId)

    fun doAluno(alunoId: String): Flow<List<Marcacao>> = ouvir("alunoId", alunoId)

    private fun ouvir(campo: String, valor: String): Flow<List<Marcacao>> = callbackFlow {
        val registo = marcacoes.whereEqualTo(campo, valor).addSnapshotListener { snap, erro ->
            if (erro != null) {
                close(erro)
                return@addSnapshotListener
            }
            trySend(snap?.documents.orEmpty().mapNotNull(::paraMarcacao).sortedBy { it.inicio })
        }
        awaitClose { registo.remove() }
    }

    /** Inícios dos blocos ocupados na agenda de um instrutor. */
    fun ocupadosDoInstrutor(instrutorId: String): Flow<Set<Long>> = callbackFlow {
        val registo = ocupacao.whereEqualTo("instrutorId", instrutorId).addSnapshotListener { snap, erro ->
            if (erro != null) {
                close(erro)
                return@addSnapshotListener
            }
            trySend(snap?.documents.orEmpty().mapNotNull { it.getLong("inicio") }.toSet())
        }
        awaitClose { registo.remove() }
    }

    /**
     * Cria as marcações (uma, ou várias aulas seguidas) e a ocupação dos blocos, tudo de uma vez.
     * Se algum bloco já estiver ocupado, não cria nenhuma e lança [HorarioOcupadoException].
     */
    suspend fun criar(lista: List<Marcacao>) {
        db.runTransaction { t ->
            // Na transação, as leituras vêm todas antes das escritas.
            if (lista.any { t.get(ocupacao.document(it.id)).exists() }) throw HorarioOcupadoException()
            lista.forEach { m ->
                t.set(
                    marcacoes.document(m.id),
                    mapOf(
                        "alunoId" to m.alunoId,
                        "instrutorId" to m.instrutorId,
                        "inicio" to m.inicio,
                        "duracaoMin" to m.duracaoMin,
                        "estado" to m.estado.name,
                        "criadaPor" to m.criadaPor,
                        "criadoEm" to m.criadoEm,
                    ),
                )
                t.set(ocupacao.document(m.id), mapOf("instrutorId" to m.instrutorId, "inicio" to m.inicio))
            }
            null
        }.await()
    }

    /** Aceita pedidos do aluno (PEDIDA passa a MARCADA). Aulas seguidas são aceites juntas. */
    suspend fun aceitar(ids: List<String>) {
        db.runBatch { b -> ids.forEach { b.update(marcacoes.document(it), "estado", EstadoMarcacao.MARCADA.name) } }.await()
    }

    /** Cancela marcações ou recusa pedidos: apaga-as e liberta os blocos. Aulas seguidas saem juntas. */
    suspend fun apagar(ids: List<String>) {
        db.runBatch { b ->
            ids.forEach {
                b.delete(marcacoes.document(it))
                b.delete(ocupacao.document(it))
            }
        }.await()
    }

    private fun paraMarcacao(doc: DocumentSnapshot): Marcacao? {
        val estado = runCatching { EstadoMarcacao.valueOf(doc.getString("estado") ?: "") }.getOrNull() ?: return null
        return Marcacao(
            alunoId = doc.getString("alunoId") ?: return null,
            instrutorId = doc.getString("instrutorId") ?: return null,
            inicio = doc.getLong("inicio") ?: return null,
            estado = estado,
            criadaPor = doc.getString("criadaPor") ?: "",
            criadoEm = doc.getLong("criadoEm") ?: 0L,
            duracaoMin = doc.getLong("duracaoMin")?.toInt() ?: 60,
            lessonId = doc.getString("lessonId"),
            exameId = doc.getString("exameId"),
        )
    }
}
