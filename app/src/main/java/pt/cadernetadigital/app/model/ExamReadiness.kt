package pt.cadernetadigital.app.model

import kotlin.math.roundToInt

/** Mínimo de aulas por omissão. Cada escola pode mudar no painel (ver [DefinicoesEscola]). */
const val MIN_AULAS = 30

/** Vezes que cada competência tem de ser avaliada, por omissão. Cada escola pode mudar. */
const val MIN_AVALIACOES = 2

/** Só contam as últimas avaliações de cada competência. */
const val ULTIMAS_AVALIACOES = 3

/** Média mínima das últimas avaliações de cada competência, por omissão. Cada escola pode mudar. */
const val MEDIA_MINIMA = 4.0

/** Estado de uma competência para a regra "pronto para exame". */
data class EstadoCompetencia(
    val competencia: Competencia,
    /** Número de vezes que foi avaliada. */
    val avaliacoes: Int,
    /** Média das últimas [ULTIMAS_AVALIACOES] notas, ou null se nunca foi avaliada. */
    val media: Double?,
    /** Já cumpre as regras da escola (avaliada vezes suficientes e com média suficiente). */
    val cumpre: Boolean,
)

/** Resultado da regra "pronto para exame". */
data class Prontidao(
    val pronto: Boolean,
    val aulasFeitas: Int,
    val minAulas: Int,
    /** Regras da escola usadas nesta avaliação (para os textos e as sugestões de treino). */
    val minAvaliacoes: Int = MIN_AVALIACOES,
    val mediaMinima: Double = MEDIA_MINIMA,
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
 * O aluno está pronto quando (com as regras da escola em [definicoes]):
 * - tem pelo menos o mínimo de aulas, e
 * - todas as competências foram avaliadas pelo menos o mínimo de vezes, e
 * - a média das [ULTIMAS_AVALIACOES] últimas avaliações de cada competência é pelo menos a média mínima.
 *
 * As aulas podem vir por qualquer ordem. São ordenadas pela data da aula.
 * Notas fora do intervalo 1 a 5 são ignoradas.
 */
fun avaliarProntidao(aulas: List<Aula>, definicoes: DefinicoesEscola = DefinicoesEscola()): Prontidao {
    val minAulas = definicoes.minAulas
    val minAvaliacoes = definicoes.minAvaliacoes
    val mediaMinima = definicoes.mediaMinima
    val ordenadas = aulas.sortedWith(compareBy<Aula> { it.data }.thenBy { it.criadoEm })

    val estados = Competencias.TODAS.map { competencia ->
        val notas = ordenadas.mapNotNull { aula ->
            aula.avaliacoes[competencia.id]?.takeIf { it in 1..5 }
        }
        val ultimas = notas.takeLast(ULTIMAS_AVALIACOES)
        val media = if (ultimas.isEmpty()) null else ultimas.sum().toDouble() / ultimas.size
        EstadoCompetencia(
            competencia = competencia,
            avaliacoes = notas.size,
            media = media,
            cumpre = notas.size >= minAvaliacoes && media != null && media >= mediaMinima,
        )
    }

    val faltas = buildList {
        // Aulas seguidas contam todas: um registo de 2 aulas conta 2.
        val emFalta = (minAulas - aulas.sumOf { it.numeroAulas }).coerceAtLeast(0)
        if (emFalta == 1) add("Falta 1 aula")
        if (emFalta > 1) add("Faltam $emFalta aulas")

        for (estado in estados) {
            val nome = estado.competencia.nome
            when {
                estado.avaliacoes == 0 -> add("$nome: ainda não avaliada")
                estado.avaliacoes < minAvaliacoes ->
                    add("$nome: avaliada ${estado.avaliacoes} ${vezes(estado.avaliacoes)} (mínimo $minAvaliacoes)")
                !estado.cumpre -> add("$nome: média ${formatarMedia(estado.media!!)}")
            }
        }
    }

    return Prontidao(
        pronto = faltas.isEmpty(),
        aulasFeitas = aulas.sumOf { it.numeroAulas },
        minAulas = minAulas,
        minAvaliacoes = minAvaliacoes,
        mediaMinima = mediaMinima,
        competencias = estados,
        faltas = faltas,
    )
}

/** Igual a [avaliarProntidao], mudando só o mínimo de aulas (as outras regras ficam as de omissão). */
fun avaliarProntidao(aulas: List<Aula>, minAulas: Int): Prontidao =
    avaliarProntidao(aulas, DefinicoesEscola(minAulas = minAulas))

private fun vezes(n: Int) = if (n == 1) "vez" else "vezes"

/** Formata uma média com uma casa decimal e vírgula, por exemplo 3.666 -> "3,7". */
fun formatarMedia(media: Double): String {
    val decimas = (media * 10).roundToInt()
    return "${decimas / 10},${decimas % 10}"
}
