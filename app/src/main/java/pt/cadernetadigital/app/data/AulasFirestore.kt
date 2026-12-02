package pt.cadernetadigital.app.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import pt.cadernetadigital.app.model.Aula
import pt.cadernetadigital.app.model.DefinicoesEscola
import pt.cadernetadigital.app.model.EstatisticasInstrutor
import pt.cadernetadigital.app.model.HorarioEscola
import pt.cadernetadigital.app.model.Marcacao
import pt.cadernetadigital.app.model.ResumoAluno
import pt.cadernetadigital.app.model.novoResumo
import pt.cadernetadigital.app.model.somarEstatisticas

/**
 * Acesso às aulas no Firestore (`lessons`), aos resumos (`resumos`) e às estatísticas (`estatisticas`).
 * Usado pelas duas abordagens: a A chama-o logo, a B chama-o a partir do Worker.
 */
/** Um bloco da agenda (1 hora), em milissegundos. */
private const val BLOCO_MS = HorarioEscola.DURACAO_BLOCO_MIN * 60_000L

class AulasFirestore(
    private val db: FirebaseFirestore,
    /** Regras da escola atuais, para calcular "pronto para exame" no resumo. */
    private val definicoes: () -> DefinicoesEscola = { DefinicoesEscola() },
) {

    private val lessons get() = db.collection("lessons")
    private val resumos get() = db.collection("resumos")
    private val estatisticas get() = db.collection("estatisticas")

    /** Aulas de um instrutor, atualizadas em tempo real. */
    fun aulasDoInstrutor(instrutorId: String): Flow<List<Aula>> = ouvirAulas("instrutorId", instrutorId)

    /** Aulas de um aluno, atualizadas em tempo real. */
    fun aulasDoAluno(alunoId: String): Flow<List<Aula>> = ouvirAulas("alunoId", alunoId)

    private fun ouvirAulas(campo: String, valor: String): Flow<List<Aula>> = callbackFlow {
        // O filtro é obrigatório: as regras do Firestore recusam consultas sem ele.
        val registo = lessons.whereEqualTo(campo, valor).addSnapshotListener { snap, erro ->
            if (erro != null) {
                close(erro)
                return@addSnapshotListener
            }
            trySend(snap?.documents.orEmpty().mapNotNull(::paraAula).sortedBy { it.data })
        }
        awaitClose { registo.remove() }
    }

    /**
     * Grava a aula, o resumo do aluno e as estatísticas do instrutor numa só transação:
     * ou fica tudo gravado ou nada.
     *
     * Se a aula já existir (por exemplo, uma sincronização repetida), não grava nada e devolve false.
     * Assim as estatísticas nunca contam a mesma aula duas vezes.
     *
     * @param aulasDoAluno aulas do aluno que o instrutor já tem, para calcular "pronto para exame".
     */
    suspend fun gravar(aula: Aula, aulasDoAluno: List<Aula>): Boolean {
        val refAula = lessons.document(aula.id)
        val refResumo = resumos.document(aula.alunoId)
        val refEstatisticas = estatisticas.document(aula.instrutorId)

        return db.runTransaction { t ->
            // Na transação, as leituras vêm todas antes das escritas.
            if (t.get(refAula).exists()) return@runTransaction false
            val resumoAntes = paraResumo(t.get(refResumo))
            val estatisticasAntes = paraEstatisticas(t.get(refEstatisticas))
            // Se a aula veio da agenda, as marcações passam a REALIZADA: a primeira e, se forem aulas seguidas,
            // as dos blocos a seguir do mesmo aluno (se ainda existirem e estiverem marcadas).
            val marcacoesPorFechar = if (aula.marcacaoId == null) emptyList() else
                (0 until aula.numeroAulas)
                    .map { k -> db.collection("marcacoes").document(Marcacao.idMarcacao(aula.instrutorId, aula.data + k * BLOCO_MS)) }
                    .map { t.get(it) }
                    .filter { it.exists() && it.getString("estado") == "MARCADA" && it.getString("alunoId") == aula.alunoId }

            val todas = aulasDoAluno.filter { it.id != aula.id } + aula
            val resumo = novoResumo(resumoAntes, aula, todas, definicoes())
            val est = somarEstatisticas(estatisticasAntes, aula)

            t.set(refAula, paraMapa(aula))
            t.set(
                refResumo,
                mapOf(
                    "instrutorId" to resumo.instrutorId,
                    "aulas" to resumo.aulas,
                    "ultimaAula" to resumo.ultimaAula,
                    "ultimaAulaId" to resumo.ultimaAulaId,
                    "pronto" to resumo.pronto,
                    "competenciasProntas" to resumo.competenciasProntas,
                ),
            )
            t.set(
                refEstatisticas,
                mapOf(
                    "aulas" to est.aulas,
                    "soma" to est.soma,
                    "contagem" to est.contagem,
                    "ultimaAulaId" to est.ultimaAulaId,
                ),
            )
            marcacoesPorFechar.forEach { m ->
                t.update(m.reference, mapOf("estado" to "REALIZADA", "lessonId" to aula.id))
            }
            true
        }.await()
    }

    private fun paraMapa(aula: Aula): Map<String, Any?> = mapOf(
        "id" to aula.id,
        "alunoId" to aula.alunoId,
        "instrutorId" to aula.instrutorId,
        "data" to aula.data,
        "duracaoMin" to aula.duracaoMin,
        // No Firestore as chaves de um mapa são texto.
        "avaliacoes" to aula.avaliacoes.mapKeys { it.key.toString() },
        "observacoes" to aula.observacoes,
        "criadoEm" to aula.criadoEm,
        "marcacaoId" to aula.marcacaoId,
        "numeroAulas" to aula.numeroAulas,
    )

    private fun paraAula(doc: DocumentSnapshot): Aula? {
        val avaliacoes = (doc.get("avaliacoes") as? Map<*, *>).orEmpty()
            .mapNotNull { (k, v) ->
                val id = (k as? String)?.toIntOrNull() ?: return@mapNotNull null
                val nota = (v as? Number)?.toInt() ?: return@mapNotNull null
                id to nota
            }.toMap()
        return Aula(
            id = doc.id,
            alunoId = doc.getString("alunoId") ?: return null,
            instrutorId = doc.getString("instrutorId") ?: return null,
            data = doc.getLong("data") ?: return null,
            duracaoMin = doc.getLong("duracaoMin")?.toInt() ?: 0,
            avaliacoes = avaliacoes,
            observacoes = doc.getString("observacoes") ?: "",
            criadoEm = doc.getLong("criadoEm") ?: 0L,
            marcacaoId = doc.getString("marcacaoId"),
            numeroAulas = doc.getLong("numeroAulas")?.toInt()?.coerceIn(1, 3) ?: 1,
        )
    }

    private fun paraResumo(doc: DocumentSnapshot): ResumoAluno? {
        if (!doc.exists()) return null
        return ResumoAluno(
            alunoId = doc.id,
            instrutorId = doc.getString("instrutorId") ?: "",
            aulas = doc.getLong("aulas")?.toInt() ?: 0,
            ultimaAula = doc.getLong("ultimaAula") ?: 0L,
            ultimaAulaId = doc.getString("ultimaAulaId") ?: "",
            pronto = doc.getBoolean("pronto") ?: false,
            competenciasProntas = doc.getLong("competenciasProntas")?.toInt() ?: 0,
        )
    }

    private fun paraEstatisticas(doc: DocumentSnapshot): EstatisticasInstrutor? {
        if (!doc.exists()) return null
        fun mapa(campo: String) = (doc.get(campo) as? Map<*, *>).orEmpty()
            .mapNotNull { (k, v) -> (k as? String)?.let { it to ((v as? Number)?.toLong() ?: 0L) } }
            .toMap()
        return EstatisticasInstrutor(
            instrutorId = doc.id,
            aulas = doc.getLong("aulas")?.toInt() ?: 0,
            soma = mapa("soma"),
            contagem = mapa("contagem"),
            ultimaAulaId = doc.getString("ultimaAulaId") ?: "",
        )
    }
}
