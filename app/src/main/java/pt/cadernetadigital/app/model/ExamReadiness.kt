package pt.cadernetadigital.app.model

import kotlin.math.roundToInt

/** Número mínimo de aulas definido pela escola (valor de exemplo). */
const val MIN_AULAS = 30

/** Cada competência tem de ser avaliada pelo menos este número de vezes. */
const val MIN_AVALIACOES = 2

/** Só contam as últimas avaliações de cada competência. */
const val ULTIMAS_AVALIACOES = 3

/** Média mínima das últimas avaliações de cada competência. */
const val MEDIA_MINIMA = 4.0

/** Estado de uma competência para a regra "pronto para exame". */
data class EstadoCompetencia(
    val competencia: Competencia,
    /** Número de vezes que foi avaliada. */
    val avaliacoes: Int,
    /** Média das últimas [ULTIMAS_AVALIACOES] notas, ou null se nunca foi avaliada. */
    val media: Double?,
) {
    val cumpre: Boolean
        get() = avaliacoes >= MIN_AVALIACOES && media != null && media >= MEDIA_MINIMA
}

/** Resultado da regra "pronto para exame". */
data class Prontidao(
    val pronto: Boolean,
    val aulasFeitas: Int,
    val minAulas: Int,
    /** Uma entrada por competência, pela ordem da lista fixa. */
    val competencias: List<EstadoCompetencia>,
    /** O que ainda falta, em frases curtas para mostrar ao utilizador. */
    val faltas: List<String>,
) {
    val aulasEmFalta: Int get() = (minAulas - aulasFeitas).coerceAtLeast(0)
    val competenciasProntas: Int get() = competencias.count { it.cumpre }
}

/**
 * Regra "pronto para exame" (função pura, sem Android nem Firebase).
 *
 * O aluno está pronto quando:
 * - tem pelo menos [minAulas] aulas, e
 * - todas as competências foram avaliadas pelo menos [MIN_AVALIACOES] vezes, e
 * - a média das [ULTIMAS_AVALIACOES] últimas avaliações de cada competência é pelo menos [MEDIA_MINIMA].
 *
 * As aulas podem vir por qualquer ordem. São ordenadas pela data da aula.
 * Notas fora do intervalo 1 a 5 são ignoradas.
 */
fun avaliarProntidao(aulas: List<Aula>, minAulas: Int = MIN_AULAS): Prontidao {
    val ordenadas = aulas.sortedWith(compareBy<Aula> { it.data }.thenBy { it.criadoEm })

    val estados = Competencias.TODAS.map { competencia ->
        val notas = ordenadas.mapNotNull { aula ->
            aula.avaliacoes[competencia.id]?.takeIf { it in 1..5 }
        }
        val ultimas = notas.takeLast(ULTIMAS_AVALIACOES)
        EstadoCompetencia(
            competencia = competencia,
            avaliacoes = notas.size,
            media = if (ultimas.isEmpty()) null else ultimas.sum().toDouble() / ultimas.size,
        )
    }

    val faltas = buildList {
        val emFalta = (minAulas - aulas.size).coerceAtLeast(0)
        if (emFalta == 1) add("Falta 1 aula")
        if (emFalta > 1) add("Faltam $emFalta aulas")

        for (estado in estados) {
            val nome = estado.competencia.nome
            when {
                estado.avaliacoes == 0 -> add("$nome: ainda não avaliada")
                estado.avaliacoes < MIN_AVALIACOES ->
                    add("$nome: avaliada ${estado.avaliacoes} ${vezes(estado.avaliacoes)} (mínimo $MIN_AVALIACOES)")
                !estado.cumpre -> add("$nome: média ${formatarMedia(estado.media!!)}")
            }
        }
    }

    return Prontidao(
        pronto = faltas.isEmpty(),
        aulasFeitas = aulas.size,
        minAulas = minAulas,
        competencias = estados,
        faltas = faltas,
    )
}

private fun vezes(n: Int) = if (n == 1) "vez" else "vezes"

/** Formata uma média com uma casa decimal e vírgula, por exemplo 3.666 -> "3,7". */
fun formatarMedia(media: Double): String {
    val decimas = (media * 10).roundToInt()
    return "${decimas / 10},${decimas % 10}"
}
