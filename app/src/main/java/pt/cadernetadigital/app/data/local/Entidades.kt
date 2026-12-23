package pt.cadernetadigital.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import pt.cadernetadigital.app.model.Aula
import pt.cadernetadigital.app.model.EstadoMarcacao
import pt.cadernetadigital.app.model.Marcacao
import pt.cadernetadigital.app.model.MudancasTeorica
import pt.cadernetadigital.app.model.Perfil
import pt.cadernetadigital.app.model.Utilizador

/** Cópia local dos alunos do instrutor, para a lista abrir sem rede. */
@Entity(tableName = "alunos", indices = [Index("instrutorId")])
data class AlunoEntity(
    @PrimaryKey val uid: String,
    val nome: String,
    val instrutorId: String,
) {
    fun paraModelo() = Utilizador(uid = uid, nome = nome, perfil = Perfil.ALUNO, instrutorId = instrutorId)
}

/**
 * Aula guardada no telemóvel.
 * - PENDENTE: ainda não chegou ao Firestore.
 * - SINCRONIZADA: já está no Firestore (veio de lá ou o Worker enviou-a).
 * - RECUSADA: as regras do Firestore não a aceitaram. O instrutor envia-a outra vez ou apaga-a.
 */
@Entity(tableName = "aulas", indices = [Index("instrutorId"), Index("alunoId"), Index("estado")])
data class AulaEntity(
    @PrimaryKey val id: String,
    val alunoId: String,
    val instrutorId: String,
    val data: Long,
    val duracaoMin: Int,
    /** Texto simples "1=4,6=3" (ver [avaliacoesParaTexto]). */
    val avaliacoes: String,
    val observacoes: String,
    val criadoEm: Long,
    val marcacaoId: String?,
    val estado: String,
    /** Quantas aulas seguidas este registo conta (versão 3 da base de dados). */
    @ColumnInfo(defaultValue = "1") val numeroAulas: Int = 1,
) {
    fun paraModelo() = Aula(
        id = id,
        alunoId = alunoId,
        instrutorId = instrutorId,
        data = data,
        duracaoMin = duracaoMin,
        avaliacoes = textoParaAvaliacoes(avaliacoes),
        observacoes = observacoes,
        criadoEm = criadoEm,
        marcacaoId = marcacaoId,
        pendente = estado == PENDENTE,
        numeroAulas = numeroAulas,
    )

    companion object {
        const val PENDENTE = "PENDENTE"
        const val SINCRONIZADA = "SINCRONIZADA"
        const val RECUSADA = "RECUSADA"

        fun deModelo(aula: Aula, estado: String) = AulaEntity(
            id = aula.id,
            alunoId = aula.alunoId,
            instrutorId = aula.instrutorId,
            data = aula.data,
            duracaoMin = aula.duracaoMin,
            avaliacoes = avaliacoesParaTexto(aula.avaliacoes),
            observacoes = aula.observacoes,
            criadoEm = aula.criadoEm,
            marcacaoId = aula.marcacaoId,
            estado = estado,
            numeroAulas = aula.numeroAulas,
        )
    }
}

/** Cópia local das marcações do instrutor, para a agenda abrir sem rede no carro. */
@Entity(tableName = "marcacoes", indices = [Index("instrutorId")])
data class MarcacaoEntity(
    @PrimaryKey val id: String,
    val alunoId: String,
    val instrutorId: String,
    val inicio: Long,
    val estado: String,
    val lessonId: String?,
    val exameId: String? = null,
    val expiraEm: Long? = null,
) {
    fun paraModelo() = Marcacao(
        alunoId = alunoId,
        instrutorId = instrutorId,
        inicio = inicio,
        estado = runCatching { EstadoMarcacao.valueOf(estado) }.getOrDefault(EstadoMarcacao.MARCADA),
        criadaPor = "",
        criadoEm = 0L,
        lessonId = lessonId,
        exameId = exameId,
        expiraEm = expiraEm,
    )

    companion object {
        fun deModelo(m: Marcacao) = MarcacaoEntity(m.id, m.alunoId, m.instrutorId, m.inicio, m.estado.name, m.lessonId, m.exameId, m.expiraEm)
    }
}

/** Presenças e sumário de uma teórica por enviar (ou recusados, como nas aulas). A linha sai quando chegam ao Firestore. */
@Entity(tableName = "presencas")
data class PresencasEntity(
    @PrimaryKey val teoricaId: String,
    /** IDs dos alunos separados por vírgulas. */
    val adicionar: String,
    val remover: String,
    val sumario: String?,
    val guardadoEm: Long,
    /** Quem marcou as presenças (versão 7 da base de dados). */
    @ColumnInfo(defaultValue = "") val instrutorId: String,
    @ColumnInfo(defaultValue = AulaEntity.PENDENTE) val estado: String = AulaEntity.PENDENTE,
) {
    fun paraModelo() = MudancasTeorica(ids(adicionar), ids(remover), sumario)

    companion object {
        private fun ids(texto: String) = texto.split(",").filter { it.isNotEmpty() }.toSet()

        fun deModelo(teoricaId: String, instrutorId: String, m: MudancasTeorica, guardadoEm: Long) =
            PresencasEntity(teoricaId, m.adicionar.joinToString(","), m.remover.joinToString(","), m.sumario, guardadoEm, instrutorId)
    }
}

/** Mapa de notas para texto: {1=4, 6=3} -> "1=4,6=3". Sem biblioteca de JSON. */
fun avaliacoesParaTexto(av: Map<Int, Int>): String =
    av.toSortedMap().entries.joinToString(",") { "${it.key}=${it.value}" }

/** Texto para mapa de notas. Partes mal formadas são ignoradas. */
fun textoParaAvaliacoes(texto: String): Map<Int, Int> =
    texto.split(",").mapNotNull { parte ->
        val (k, v) = parte.split("=").takeIf { it.size == 2 } ?: return@mapNotNull null
        val id = k.trim().toIntOrNull() ?: return@mapNotNull null
        val nota = v.trim().toIntOrNull() ?: return@mapNotNull null
        id to nota
    }.toMap()
