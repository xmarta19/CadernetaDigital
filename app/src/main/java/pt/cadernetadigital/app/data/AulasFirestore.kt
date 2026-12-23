package pt.cadernetadigital.app.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import pt.cadernetadigital.app.model.Aula
import pt.cadernetadigital.app.model.DefinicoesEscola
import pt.cadernetadigital.app.model.EstatisticasInstrutor
import pt.cadernetadigital.app.model.HorarioEscola
import pt.cadernetadigital.app.model.Marcacao
import pt.cadernetadigital.app.model.ResumoAluno
import pt.cadernetadigital.app.model.novoResumo
import pt.cadernetadigital.app.model.somarEstatisticas

/** Um bloco da agenda (1 hora), em milissegundos. */
private const val BLOCO_MS = HorarioEscola.DURACAO_BLOCO_MIN * 60_000L

/** Aulas no Firestore (`lessons`), com os resumos (`resumos`) e as estatísticas (`estatisticas`). */
class AulasFirestore(private val db: FirebaseFirestore) {

    private val lessons get() = db.collection("lessons")
    private val resumos get() = db.collection("resumos")
    private val estatisticas get() = db.collection("estatisticas")

    /** Aulas de um instrutor, atualizadas em tempo real. */
    fun aulasDoInstrutor(instrutorId: String): Flow<Leitura<List<Aula>>> = ouvirAulas("instrutorId", instrutorId)

    /** Aulas de um aluno, atualizadas em tempo real. */
    fun aulasDoAluno(alunoId: String): Flow<List<Aula>> = ouvirAulas("alunoId", alunoId).dados()

    // O filtro é obrigatório: as regras do Firestore recusam consultas sem ele.
    private fun ouvirAulas(campo: String, valor: String): Flow<Leitura<List<Aula>>> =
        lessons.whereEqualTo(campo, valor).ouvir { docs -> docs.mapNotNull(::paraAula).sortedBy { it.data } }

    /** Aulas do aluno, lidas de uma vez do servidor: ao enviar, a cópia do telemóvel pode estar incompleta. */
    suspend fun lerDoAluno(instrutorId: String, alunoId: String): List<Aula> =
        lessons.whereEqualTo("instrutorId", instrutorId).whereEqualTo("alunoId", alunoId)
            .get(Source.SERVER).await().documents.mapNotNull(::paraAula)

    /**
     * Grava a aula, o resumo do aluno e as estatísticas do instrutor numa só transação:
     * ou fica tudo gravado ou nada.
     *
     * Se a aula já existir (por exemplo, uma sincronização repetida), não grava nada e devolve false.
     * Assim as estatísticas nunca contam a mesma aula duas vezes.
     *
     * @param aulasDoAluno aulas do aluno que já estão no servidor, para calcular "pronto para exame".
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
            // Lidas aqui porque o envio pode correr com a app fechada, com regras antigas no telemóvel.
            val definicoes = t.get(db.collection("escola").document("definicoes"))
                .let { if (it.exists()) it.paraDefinicoes() else DefinicoesEscola() }
            // Se a aula veio da agenda, as marcações passam a REALIZADA: a primeira e, se forem aulas seguidas,
            // as dos blocos a seguir do mesmo aluno (se ainda existirem e estiverem marcadas).
            val marcacoesPorFechar = if (aula.marcacaoId == null) emptyList() else
                (0 until aula.numeroAulas)
                    .map { k -> Marcacao.idMarcacao(aula.instrutorId, aula.data + k * BLOCO_MS) }
                    // As regras recusam ler uma marcação que não existe (cancelada, ou uma aula que durou mais do
                    // que o marcado). A ocupação do bloco pode ler-se sempre e diz se há marcação.
                    .filter { id -> t.get(db.collection("ocupacao").document(id)).let { it.exists() && !it.contains("teoricaId") } }
                    .map { t.get(db.collection("marcacoes").document(it)) }
                    .filter {
                        it.exists() && it.texto("estado") == "MARCADA" && it.texto("alunoId") == aula.alunoId &&
                            !it.contains("exameId")
                    }

            val todas = aulasDoAluno.filter { it.id != aula.id } + aula
            val resumo = novoResumo(resumoAntes, aula, todas, definicoes)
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
            alunoId = doc.texto("alunoId") ?: return null,
            instrutorId = doc.texto("instrutorId") ?: return null,
            data = doc.numero("data") ?: return null,
            duracaoMin = doc.inteiro("duracaoMin") ?: 0,
            avaliacoes = avaliacoes,
            observacoes = doc.texto("observacoes") ?: "",
            criadoEm = doc.numero("criadoEm") ?: 0L,
            marcacaoId = doc.texto("marcacaoId"),
            numeroAulas = doc.inteiro("numeroAulas")?.coerceIn(1, 3) ?: 1,
        )
    }

    private fun paraResumo(doc: DocumentSnapshot): ResumoAluno? {
        if (!doc.exists()) return null
        return ResumoAluno(
            alunoId = doc.id,
            instrutorId = doc.texto("instrutorId") ?: "",
            aulas = doc.inteiro("aulas") ?: 0,
            ultimaAula = doc.numero("ultimaAula") ?: 0L,
            ultimaAulaId = doc.texto("ultimaAulaId") ?: "",
            pronto = doc.simNao("pronto") ?: false,
            competenciasProntas = doc.inteiro("competenciasProntas") ?: 0,
        )
    }

    private fun paraEstatisticas(doc: DocumentSnapshot): EstatisticasInstrutor? {
        if (!doc.exists()) return null
        fun mapa(campo: String) = (doc.get(campo) as? Map<*, *>).orEmpty()
            .mapNotNull { (k, v) -> (k as? String)?.let { it to ((v as? Number)?.toLong() ?: 0L) } }
            .toMap()
        return EstatisticasInstrutor(
            instrutorId = doc.id,
            aulas = doc.inteiro("aulas") ?: 0,
            soma = mapa("soma"),
            contagem = mapa("contagem"),
            ultimaAulaId = doc.texto("ultimaAulaId") ?: "",
        )
    }
}
