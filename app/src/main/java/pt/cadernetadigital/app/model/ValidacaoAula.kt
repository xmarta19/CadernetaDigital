package pt.cadernetadigital.app.model

/** Durações rápidas de uma aula, em minutos. Também se pode escolher outra (ver [duracaoValida]). */
val DURACOES_AULA = listOf(45, 60, 90)

const val DURACAO_MIN = 15
const val DURACAO_MAX = 240
const val PASSO_DURACAO = 15

/** Uma duração é válida entre 15 minutos e 4 horas, de 15 em 15 minutos (as regras do Firestore pedem o mesmo). */
fun duracaoValida(minutos: Int) = minutos in DURACAO_MIN..DURACAO_MAX && minutos % PASSO_DURACAO == 0

/**
 * Valida uma aula antes de a gravar (função pura, com testes).
 * Devolve a mensagem de erro, ou null se estiver tudo bem.
 */
fun validarAula(duracaoMin: Int?, avaliacoes: Map<Int, Int>): String? = when {
    duracaoMin == null -> "Escolhe a duração da aula."
    !duracaoValida(duracaoMin) -> "A duração tem de ser entre 15 min e 4 h, de 15 em 15 minutos."
    avaliacoes.isEmpty() -> "Avalia pelo menos uma competência: toca numa nota de 1 a 5."
    avaliacoes.keys.any { Competencias.porId(it) == null } -> "Há uma competência que não existe."
    avaliacoes.values.any { it !in 1..5 } -> "As notas vão de 1 a 5."
    else -> null
}
