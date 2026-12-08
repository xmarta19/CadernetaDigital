package pt.cadernetadigital.app.model

/** Porque é que uma aula saiu da agenda. PROPOSTA_RECUSADA é para o instrutor e a secretaria; os outros para o aluno. */
enum class TipoAviso { PROPOSTA_RECUSADA, PEDIDO_RECUSADO, PROPOSTA_CANCELADA, AULA_CANCELADA }

/** Uma aula que saiu da agenda por decisão de outra pessoa (documento `avisos/{id}`). Fica até ser fechado. */
data class Aviso(
    val id: String,
    val tipo: TipoAviso,
    val alunoId: String,
    val instrutorId: String,
    val inicio: Long,
    val quantas: Int,
    val criadoPor: String,
    val criadoEm: Long,
) {
    companion object {
        /**
         * O aviso a deixar quando [grupo] (aulas seguidas) sai da agenda, ou null se não há a quem avisar:
         * o aluno avisa quando recusa uma proposta; o instrutor avisa o aluno quando recusa ou cancela.
         */
        fun deSaida(grupo: List<Marcacao>, quem: String, agora: Long, peloAluno: Boolean): Aviso? {
            val m = grupo.firstOrNull() ?: return null
            if (m.exameId != null) return null
            val tipo = when {
                peloAluno -> TipoAviso.PROPOSTA_RECUSADA.takeIf { m.estado == EstadoMarcacao.PROPOSTA }
                m.estado == EstadoMarcacao.PEDIDA -> TipoAviso.PEDIDO_RECUSADO
                m.estado == EstadoMarcacao.PROPOSTA -> TipoAviso.PROPOSTA_CANCELADA
                m.estado == EstadoMarcacao.MARCADA -> TipoAviso.AULA_CANCELADA
                else -> null
            } ?: return null
            return Aviso("", tipo, m.alunoId, m.instrutorId, m.inicio, grupo.size, quem, agora)
        }
    }
}

/**
 * Resposta a uma proposta, para o instrutor e a secretaria: recusada ([avisoId]) ou sem resposta
 * (as propostas caducadas [ids], que ficam até alguém dar Ok).
 */
data class RespostaProposta(
    val alunoId: String,
    val instrutorId: String,
    val inicio: Long,
    val quantas: Int,
    val avisoId: String?,
    val ids: List<String>,
) {
    val recusou: Boolean get() = avisoId != null
}

/** As respostas de aulas que ainda não passaram, por ordem: recusas e propostas caducadas (agrupadas). */
fun respostasAsPropostas(avisos: List<Aviso>, caducadas: List<Marcacao>, agora: Long): List<RespostaProposta> {
    val recusas = avisos
        .filter { it.tipo == TipoAviso.PROPOSTA_RECUSADA && it.inicio > agora }
        .map { RespostaProposta(it.alunoId, it.instrutorId, it.inicio, it.quantas, it.id, emptyList()) }
    val vistas = mutableSetOf<String>()
    val semResposta = caducadas
        .filter { it.estado == EstadoMarcacao.PROPOSTA && it.inicio > agora }
        .sortedBy { it.inicio }
        .mapNotNull { m ->
            if (m.id in vistas) return@mapNotNull null
            val grupo = grupoSeguido(m, caducadas).also { g -> vistas += g.map { it.id } }
            RespostaProposta(m.alunoId, m.instrutorId, m.inicio, grupo.size, null, grupo.map { it.id })
        }
    return (recusas + semResposta).sortedBy { it.inicio }
}
