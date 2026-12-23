package pt.cadernetadigital.app.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import pt.cadernetadigital.app.model.Aviso
import pt.cadernetadigital.app.model.EstadoMarcacao
import pt.cadernetadigital.app.model.Marcacao
import pt.cadernetadigital.app.model.TipoAviso
import pt.cadernetadigital.app.model.semCaducados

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
 * - `avisos/{id}`: uma aula que saiu da agenda por decisão de outra pessoa, escrito na mesma transação.
 */
class MarcacoesFirestore(private val db: FirebaseFirestore) {

    private val marcacoes get() = db.collection("marcacoes")
    private val ocupacao get() = db.collection("ocupacao")
    private val avisos get() = db.collection("avisos")

    fun doInstrutor(instrutorId: String): Flow<Leitura<List<Marcacao>>> = ouvir("instrutorId", instrutorId)

    fun doAluno(alunoId: String): Flow<List<Marcacao>> = ouvir("alunoId", alunoId).dados()

    private fun ouvir(campo: String, valor: String): Flow<Leitura<List<Marcacao>>> =
        marcacoes.whereEqualTo(campo, valor).ouvir { docs -> docs.mapNotNull(::paraMarcacao).sortedBy { it.inicio } }

    /**
     * Leituras de uma vez, do servidor, para as notificações em segundo plano.
     * Só as marcações a partir de [desde], para não ler o histórico inteiro a cada 15 minutos
     * (precisa dos índices alunoId + inicio e instrutorId + inicio).
     */
    suspend fun lerDoInstrutor(instrutorId: String, desde: Long): List<Marcacao> =
        ler(marcacoes.whereEqualTo("instrutorId", instrutorId).whereGreaterThanOrEqualTo("inicio", desde)).mapNotNull(::paraMarcacao)

    suspend fun lerDoAluno(alunoId: String, desde: Long): List<Marcacao> =
        ler(marcacoes.whereEqualTo("alunoId", alunoId).whereGreaterThanOrEqualTo("inicio", desde)).mapNotNull(::paraMarcacao)

    suspend fun lerAvisosDoInstrutor(instrutorId: String): List<Aviso> = ler(avisos.whereEqualTo("instrutorId", instrutorId)).mapNotNull(::paraAviso)

    suspend fun lerAvisosDoAluno(alunoId: String): List<Aviso> = ler(avisos.whereEqualTo("alunoId", alunoId)).mapNotNull(::paraAviso)

    private suspend fun ler(q: Query): List<DocumentSnapshot> = q.get(Source.SERVER).await().documents

    /** Inícios dos blocos ocupados na agenda de um instrutor. Um bloco de uma proposta fica livre quando ela caduca. */
    fun ocupadosDoInstrutor(instrutorId: String): Flow<Set<Long>> = ocupacao.whereEqualTo("instrutorId", instrutorId)
        .ouvir { docs -> docs.mapNotNull { d -> d.numero("inicio")?.let { it to d.numero("expiraEm") } } }
        .dados()
        .semCaducados { (_, expiraEm) -> expiraEm }
        .map { blocos -> blocos.map { (inicio, _) -> inicio }.toSet() }

    /**
     * Cria as marcações (uma, ou várias aulas seguidas) e a ocupação dos blocos, tudo de uma vez.
     * Se algum bloco já estiver ocupado, não cria nenhuma e lança [HorarioOcupadoException].
     * Um bloco de uma proposta caducada conta como livre e fica com a marcação nova.
     */
    suspend fun criar(lista: List<Marcacao>) {
        val agora = System.currentTimeMillis()
        db.runTransaction { t ->
            // Na transação, as leituras vêm todas antes das escritas.
            if (lista.any { ocupado(t.get(ocupacao.document(it.id)), agora) }) throw HorarioOcupadoException()
            lista.forEach { m ->
                val prazo = m.expiraEm?.let { mapOf("expiraEm" to it) }.orEmpty()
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
                    ) + prazo,
                )
                t.set(ocupacao.document(m.id), mapOf("instrutorId" to m.instrutorId, "inicio" to m.inicio) + prazo)
            }
            null
        }.await()
    }

    // Aceitar e cancelar são transações, e não lotes: sem rede falham logo. Um lote ficava na fila do
    // telemóvel e era enviado mais tarde, quando a agenda já podia ser outra.

    /** Aceita pedidos do aluno (PEDIDA passa a MARCADA). Aulas seguidas são aceites juntas. */
    suspend fun aceitar(ids: List<String>) {
        db.runTransaction { t ->
            ids.forEach { t.update(marcacoes.document(it), "estado", EstadoMarcacao.MARCADA.name) }
            null
        }.await()
    }

    /** O aluno aceita uma proposta (PROPOSTA passa a MARCADA) e o bloco deixa de caducar. */
    suspend fun aceitarProposta(ids: List<String>) {
        db.runTransaction { t ->
            ids.forEach {
                t.update(marcacoes.document(it), mapOf("estado" to EstadoMarcacao.MARCADA.name, "expiraEm" to FieldValue.delete()))
                t.update(ocupacao.document(it), "expiraEm", FieldValue.delete())
            }
            null
        }.await()
    }

    /** Um bloco está ocupado se tem ocupação que não seja de uma proposta caducada. */
    private fun ocupado(doc: DocumentSnapshot, agora: Long): Boolean =
        doc.exists() && (doc.numero("expiraEm")?.let { it > agora } ?: true)

    /**
     * Cancela marcações ou recusa pedidos: apaga-as e liberta os blocos. Aulas seguidas saem juntas.
     * Com [aviso], a outra pessoa fica a saber.
     */
    suspend fun apagar(ids: List<String>, aviso: Aviso? = null) {
        db.runTransaction { t ->
            if (aviso != null) {
                // O ID leva o criadoEm da marcação: as regras só aceitam um aviso por marcação.
                val criadoEm = t.get(marcacoes.document(ids.first())).numero("criadoEm")
                t.set(
                    avisos.document("${ids.first()}_$criadoEm"),
                    mapOf(
                        "tipo" to aviso.tipo.name,
                        "alunoId" to aviso.alunoId,
                        "instrutorId" to aviso.instrutorId,
                        "inicio" to aviso.inicio,
                        "quantas" to aviso.quantas,
                        "criadoPor" to aviso.criadoPor,
                        "criadoEm" to aviso.criadoEm,
                    ),
                )
            }
            ids.forEach {
                t.delete(marcacoes.document(it))
                t.delete(ocupacao.document(it))
            }
            null
        }.await()
    }

    fun avisosDoInstrutor(instrutorId: String): Flow<List<Aviso>> = ouvirAvisos("instrutorId", instrutorId)

    fun avisosDoAluno(alunoId: String): Flow<List<Aviso>> = ouvirAvisos("alunoId", alunoId)

    private fun ouvirAvisos(campo: String, valor: String): Flow<List<Aviso>> =
        avisos.whereEqualTo(campo, valor).ouvir { docs -> docs.mapNotNull(::paraAviso).sortedBy { it.inicio } }.dados()

    /** Fecha um aviso (Ok). */
    suspend fun apagarAviso(id: String) {
        avisos.document(id).delete().await()
    }

    private fun paraAviso(doc: DocumentSnapshot): Aviso? = Aviso(
        id = doc.id,
        tipo = runCatching { TipoAviso.valueOf(doc.texto("tipo") ?: "") }.getOrNull() ?: return null,
        alunoId = doc.texto("alunoId") ?: return null,
        instrutorId = doc.texto("instrutorId") ?: return null,
        inicio = doc.numero("inicio") ?: return null,
        quantas = doc.inteiro("quantas") ?: 1,
        criadoPor = doc.texto("criadoPor") ?: "",
        criadoEm = doc.numero("criadoEm") ?: 0L,
    )

    private fun paraMarcacao(doc: DocumentSnapshot): Marcacao? {
        val estado = runCatching { EstadoMarcacao.valueOf(doc.texto("estado") ?: "") }.getOrNull() ?: return null
        return Marcacao(
            alunoId = doc.texto("alunoId") ?: return null,
            instrutorId = doc.texto("instrutorId") ?: return null,
            inicio = doc.numero("inicio") ?: return null,
            estado = estado,
            criadaPor = doc.texto("criadaPor") ?: "",
            criadoEm = doc.numero("criadoEm") ?: 0L,
            duracaoMin = doc.inteiro("duracaoMin") ?: 60,
            lessonId = doc.texto("lessonId"),
            exameId = doc.texto("exameId"),
            expiraEm = doc.numero("expiraEm"),
        )
    }
}
