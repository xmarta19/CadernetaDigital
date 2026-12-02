package pt.cadernetadigital.app.model

/**
 * Uma aula prática registada pelo instrutor (documento `lessons/{id}`).
 *
 * @param id UUID gerado no telemóvel antes de gravar. Repetir a gravação com o mesmo ID não cria duplicados.
 * @param data início da aula em epoch millis.
 * @param avaliacoes mapa competenciaId -> nota de 1 a 5. Só tem as competências avaliadas nesta aula.
 * @param marcacaoId marcação de onde a aula veio, se foi registada a partir da agenda.
 * @param pendente verdadeiro enquanto a aula só existe no telemóvel (modo B, à espera de rede).
 * @param numeroAulas quantas aulas seguidas este registo conta (1 a 3). Para o mínimo do exame contam todas.
 */
data class Aula(
    val id: String,
    val alunoId: String,
    val instrutorId: String,
    val data: Long,
    val duracaoMin: Int,
    val avaliacoes: Map<Int, Int>,
    val observacoes: String = "",
    val criadoEm: Long = data,
    val marcacaoId: String? = null,
    val pendente: Boolean = false,
    val numeroAulas: Int = 1,
)
