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
 * Ordem: primeiro as que nunca foram avaliadas ou foram avaliadas menos de [MIN_AVALIACOES] vezes,
 * depois as que têm média abaixo de [MEDIA_MINIMA] (a mais baixa primeiro), e por fim,
 * se ainda houver lugar, as que estão mais perto do limite.
 */
fun competenciasATreinar(prontidao: Prontidao, maximo: Int = 3): List<ItemTreino> {
    val poucasVezes = prontidao.competencias
        .filter { it.avaliacoes < MIN_AVALIACOES }
        .sortedBy { it.avaliacoes }
        .map {
            ItemTreino(
                competencia = it.competencia,
                motivo = if (it.avaliacoes == 0) "Ainda não avaliada"
                else "Só avaliada ${it.avaliacoes} vez (mínimo $MIN_AVALIACOES)",
                valor = if (it.avaliacoes == 0) "nova" else "${it.avaliacoes} vez",
                emFalta = true,
            )
        }

    val abaixo = prontidao.competencias
        .filter { it.avaliacoes >= MIN_AVALIACOES && it.media != null && it.media < MEDIA_MINIMA }
        .sortedBy { it.media }
        .map {
            ItemTreino(it.competencia, "Média das 3 últimas abaixo de 4", formatarMedia(it.media!!), emFalta = true)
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
