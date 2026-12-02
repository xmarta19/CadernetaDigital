package pt.cadernetadigital.app.model

/** Duração de uma aula por omissão, em minutos. Cada escola pode mudar (ver [DefinicoesEscola]). */
const val DURACAO_AULA = 60
const val DURACAO_AULA_MIN = 30
const val DURACAO_AULA_MAX = 120

/** Máximo de aulas seguidas por omissão. 2 ou 3 aulas seguidas ficam um só registo, que conta como 2 ou 3 aulas. */
const val MAX_SEGUIDAS = 3

/** A duração de uma aula vai de 30 minutos a 2 horas, de 5 em 5 minutos (as regras do Firestore pedem o mesmo). */
fun duracaoAulaValida(minutos: Int) = minutos in DURACAO_AULA_MIN..DURACAO_AULA_MAX && minutos % 5 == 0

/**
 * Valida uma aula antes de a gravar (função pura, com testes).
 * Devolve a mensagem de erro, ou null se estiver tudo bem.
 *
 * @param numeroAulas quantas aulas seguidas foram (1 a [maxSeguidas]).
 */
fun validarAula(numeroAulas: Int?, avaliacoes: Map<Int, Int>, maxSeguidas: Int = MAX_SEGUIDAS): String? = when {
    numeroAulas == null -> "Escolhe quantas aulas foram."
    numeroAulas !in 1..maxSeguidas ->
        if (maxSeguidas == 1) "A escola não tem aulas seguidas: escolhe 1 aula." else "Podem ser no máximo $maxSeguidas aulas seguidas."
    avaliacoes.isEmpty() -> "Avalia pelo menos uma competência: toca numa nota de 1 a 5."
    avaliacoes.keys.any { Competencias.porId(it) == null } -> "Há uma competência que não existe."
    avaliacoes.values.any { it !in 1..5 } -> "As notas vão de 1 a 5."
    else -> null
}
