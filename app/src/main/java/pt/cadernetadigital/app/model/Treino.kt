package pt.cadernetadigital.app.model

/** Uma competência sugerida para a próxima aula, com o motivo. */
data class ItemTreino(
    val competencia: Competencia,
    val motivo: String,
    /** Texto curto para o chip: a média ("3,7") ou as vezes avaliada ("1 vez"). */
    val valor: String,
    /** Verdadeiro quando ainda impede o aluno de estar pronto. */
    val emFalta: Boolean,
)

/**
 * Competências a treinar na próxima aula (função pura, com testes).
 *
 * Ordem: primeiro as que nunca foram avaliadas ou foram avaliadas menos vezes do que a escola pede,
 * depois as que têm média abaixo da mínima da escola (a mais baixa primeiro), e por fim,
 * se ainda houver lugar, as que estão mais perto do limite.
 */
fun competenciasATreinar(prontidao: Prontidao, maximo: Int = 3): List<ItemTreino> {
    val minimo = prontidao.minAvaliacoes
    val mediaMinima = prontidao.mediaMinima
    val poucasVezes = prontidao.competencias
        .filter { it.avaliacoes < minimo }
        .sortedBy { it.avaliacoes }
        .map {
            ItemTreino(
                competencia = it.competencia,
                motivo = if (it.avaliacoes == 0) "Ainda não avaliada"
                else "Só avaliada ${it.avaliacoes} ${if (it.avaliacoes == 1) "vez" else "vezes"} (mínimo $minimo)",
                valor = if (it.avaliacoes == 0) "nova" else "${it.avaliacoes} ${if (it.avaliacoes == 1) "vez" else "vezes"}",
                emFalta = true,
            )
        }

    val abaixo = prontidao.competencias
        .filter { it.avaliacoes >= minimo && it.media != null && it.media < mediaMinima }
        .sortedBy { it.media }
        .map {
            ItemTreino(
                it.competencia,
                "Média das $ULTIMAS_AVALIACOES últimas abaixo de ${formatarMedia(mediaMinima)}",
                formatarMedia(it.media!!),
                emFalta = true,
            )
        }

    val noLimite = prontidao.competencias
        .filter { it.cumpre }
        .sortedBy { it.media }
        .map {
            ItemTreino(it.competencia, "Perto do limite", formatarMedia(it.media!!), emFalta = false)
        }

    return (poucasVezes + abaixo + noLimite).take(maximo)
}

/** Média de todas as competências já avaliadas, ou null se ainda não há notas. */
fun mediaGeral(prontidao: Prontidao): Double? {
    val medias = prontidao.competencias.mapNotNull { it.media }
    return if (medias.isEmpty()) null else medias.average()
}
