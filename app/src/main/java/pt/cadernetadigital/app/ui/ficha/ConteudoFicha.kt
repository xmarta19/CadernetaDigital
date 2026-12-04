package pt.cadernetadigital.app.ui.ficha

import pt.cadernetadigital.app.model.Aula
import pt.cadernetadigital.app.model.Competencias
import pt.cadernetadigital.app.model.DefinicoesEscola
import pt.cadernetadigital.app.model.Exame
import pt.cadernetadigital.app.model.HorarioEscola
import pt.cadernetadigital.app.model.Prontidao
import pt.cadernetadigital.app.model.ResultadoExame
import pt.cadernetadigital.app.model.Utilizador
import pt.cadernetadigital.app.model.avaliarProntidao
import pt.cadernetadigital.app.model.formatarMedia
import pt.cadernetadigital.app.model.tentativa
import java.time.Instant
import java.time.YearMonth

/**
 * Uma parte da ficha. O conteúdo é montado aqui (funções puras, com testes)
 * e desenhado no PDF em [FichaPdf].
 */
sealed interface Bloco {
    /** Tipo de ficha e data à direita, nome em grande e uma linha de contexto. */
    data class Cabecalho(val tipo: String, val data: String, val nome: String, val contexto: String) : Bloco
    /** Caixa verde-clara com a frase principal da ficha. */
    data class Destaque(val titulo: String, val texto: String) : Bloco
    /** Números grandes lado a lado: valor e etiqueta. */
    data class Numeros(val itens: List<Pair<String, String>>) : Bloco
    data class Seccao(val texto: String) : Bloco
    /** Uma linha "etiqueta ... valor". O [fim] vai a laranja depois do valor. */
    data class Campo(val etiqueta: String, val valor: String, val fim: String = "") : Bloco
    data class Texto(val texto: String, val secundario: Boolean = false) : Bloco
    /** Um mês do registo de aulas: nome à esquerda, dias no meio e total à direita. */
    data class Mes(val mes: String, val dias: String, val total: String) : Bloco
    /** Gráfico de barras pequeno: etiqueta por baixo e valor por cima. */
    data class Barras(val itens: List<Pair<String, Int>>) : Bloco
}

/** Um aluno do instrutor, para a ficha do instrutor. */
data class AlunoNaFicha(val nome: String, val aulas: List<Aula>, val prontidao: Prontidao)

private val MESES = listOf("jan", "fev", "mar", "abr", "mai", "jun", "jul", "ago", "set", "out", "nov", "dez")

private fun data(epochMillis: Long) = Instant.ofEpochMilli(epochMillis).atZone(HorarioEscola.ZONA)

/** "4 dez 2026" */
private fun dataLonga(epochMillis: Long) = data(epochMillis).let { "${it.dayOfMonth} ${MESES[it.monthValue - 1]} ${it.year}" }

/** "4 dez" */
private fun diaMes(epochMillis: Long) = data(epochMillis).let { "${it.dayOfMonth} ${MESES[it.monthValue - 1]}" }

private fun plural(n: Int, um: String, varios: String) = if (n == 1) "1 $um" else "$n $varios"

/** Notas válidas de uma competência, da aula mais antiga para a mais recente. */
private fun notas(aulas: List<Aula>, competencia: Int): List<Int> =
    aulas.sortedWith(compareBy<Aula> { it.data }.thenBy { it.criadoEm })
        .mapNotNull { it.avaliacoes[competencia]?.takeIf { n -> n in 1..5 } }

/** Frase principal da ficha do aluno: o que falta para o exame. */
fun frasePronto(p: Prontidao): String {
    if (p.pronto) return "Pronto para exame"
    val competencias = p.competencias.count { !it.cumpre }
    val partes = listOfNotNull(
        p.aulasEmFalta.takeIf { it > 0 }?.let { plural(it, "aula", "aulas") },
        competencias.takeIf { it > 0 }?.let { plural(it, "competência", "competências") },
    )
    val verbo = if (partes.size == 1 && (p.aulasEmFalta == 1 || (p.aulasEmFalta == 0 && competencias == 1))) "Falta" else "Faltam"
    return "$verbo ${partes.joinToString(" e ")} para o exame"
}

/**
 * Ficha do aluno, numa página: se está pronto para exame (ou se já foi aprovado), os exames práticos,
 * as notas de todas as competências e o registo das aulas.
 */
fun conteudoFichaAluno(
    aluno: Utilizador,
    escola: String,
    aulas: List<Aula>,
    prontidao: Prontidao,
    agora: Long,
    exames: List<Exame> = emptyList(),
): List<Bloco> = buildList {
    add(Bloco.Cabecalho("Ficha do aluno", dataLonga(agora), aluno.nome, escola))

    val aprovado = exames.firstOrNull { it.resultado == ResultadoExame.APROVADO }
    if (aprovado != null) {
        add(Bloco.Destaque("Aprovado no exame prático", "${dataLonga(aprovado.inicio)}, à ${tentativa(aprovado, exames)}.ª tentativa"))
    } else {
        val ordenadas = aulas.sortedBy { it.data }
        val periodo = if (ordenadas.isEmpty()) "Ainda sem aulas"
        else "Aulas de ${diaMes(ordenadas.first().data)} a ${diaMes(ordenadas.last().data)}"
        add(Bloco.Destaque(frasePronto(prontidao), periodo))
    }
    add(
        Bloco.Numeros(
            listOf(
                "${prontidao.aulasFeitas} de ${prontidao.minAulas}" to "aulas práticas",
                "${prontidao.competenciasProntas} de ${prontidao.competencias.size}" to "competências prontas",
            ),
        ),
    )

    if (exames.isNotEmpty()) {
        add(Bloco.Seccao("Exame prático"))
        exames.sortedBy { it.inicio }.forEach { e ->
            val etiqueta = "${tentativa(e, exames)}.ª tentativa, ${dataLonga(e.inicio)}"
            add(
                when {
                    e.resultado == ResultadoExame.APROVADO -> Bloco.Campo(etiqueta, "aprovado")
                    e.resultado == ResultadoExame.REPROVADO -> Bloco.Campo(etiqueta, "", "reprovado")
                    e.fim > agora -> Bloco.Campo(etiqueta, "marcado")
                    else -> Bloco.Campo(etiqueta, "sem resultado")
                },
            )
        }
    }

    // Todas as competências, pela ordem da caderneta. As que faltam têm a média a laranja.
    add(Bloco.Seccao("Competências"))
    prontidao.competencias.forEach { c ->
        val media = c.media?.let { formatarMedia(it) }
        when {
            media == null -> add(Bloco.Campo(c.competencia.nome, "sem notas"))
            c.cumpre -> add(Bloco.Campo(c.competencia.nome, media))
            else -> add(Bloco.Campo(c.competencia.nome, "a treinar   ", media))
        }
    }

    // Registo de todas as aulas, uma linha por mês.
    val meses = registoPorMes(aulas)
    if (meses.isNotEmpty()) {
        add(Bloco.Seccao("Registo de aulas"))
        addAll(meses)
    }
}

/**
 * Uma linha por mês com os dias das aulas: "3, 5, 12 (2), 17". O número entre parênteses
 * são as aulas desse dia, quando há mais do que uma.
 */
fun registoPorMes(aulas: List<Aula>): List<Bloco.Mes> {
    val porDia = aulas.groupBy { data(it.data).toLocalDate() }.mapValues { (_, l) -> l.sumOf { it.numeroAulas } }.toSortedMap()
    val variosAnos = porDia.keys.map { it.year }.distinct().size > 1
    return porDia.entries.groupBy { YearMonth.from(it.key) }.map { (mes, dias) ->
        val nome = MESES[mes.monthValue - 1] + if (variosAnos) " ${mes.year}" else ""
        val texto = dias.joinToString(", ") { (d, n) -> if (n > 1) "${d.dayOfMonth} ($n)" else "${d.dayOfMonth}" }
        Bloco.Mes(nome, texto, plural(dias.sumOf { it.value }, "aula", "aulas"))
    }
}

/** Resultados dos alunos de um instrutor, para a ficha do instrutor. */
data class Resultados(
    /** Média das primeiras notas de cada competência, por aluno. */
    val notaInicio: Double?,
    /** Média atual (últimas notas) de cada competência, por aluno. */
    val notaAgora: Double?,
    /** Aulas que os alunos prontos precisaram, em média, até ficarem prontos. */
    val aulasAtePronto: Int?,
    /** Competências com maior subida média (da primeira à última nota), da maior para a menor. */
    val maisEvoluem: List<Pair<String, Double>>,
)

/** Aulas feitas até o aluno ficar pronto para exame, ou null se ainda não ficou. */
fun aulasAtePronto(aulas: List<Aula>, definicoes: DefinicoesEscola): Int? {
    val ordenadas = aulas.sortedWith(compareBy<Aula> { it.data }.thenBy { it.criadoEm })
    for (i in ordenadas.indices) {
        val ate = ordenadas.subList(0, i + 1)
        if (avaliarProntidao(ate, definicoes).pronto) return ate.sumOf { it.numeroAulas }
    }
    return null
}

fun resultados(alunos: List<AlunoNaFicha>, definicoes: DefinicoesEscola): Resultados {
    val inicio = mutableListOf<Double>()
    val agora = mutableListOf<Double>()
    val subidas = mutableMapOf<Int, MutableList<Int>>()
    alunos.forEach { a ->
        val porCompetencia = Competencias.TODAS.associate { it.id to notas(a.aulas, it.id) }.filterValues { it.size >= 2 }
        if (porCompetencia.isEmpty()) return@forEach
        inicio += porCompetencia.values.map { it.first() }.average()
        agora += a.prontidao.competencias.filter { it.competencia.id in porCompetencia }.mapNotNull { it.media }.average()
        porCompetencia.forEach { (id, n) -> subidas.getOrPut(id) { mutableListOf() } += n.last() - n.first() }
    }
    val atePronto = alunos.filter { it.prontidao.pronto }.mapNotNull { aulasAtePronto(it.aulas, definicoes) }
    return Resultados(
        notaInicio = inicio.takeIf { it.isNotEmpty() }?.average(),
        notaAgora = agora.takeIf { it.isNotEmpty() }?.average(),
        aulasAtePronto = atePronto.takeIf { it.isNotEmpty() }?.average()?.let { Math.round(it).toInt() },
        maisEvoluem = subidas.mapNotNull { (id, s) ->
            val media = s.average()
            if (media > 0) (Competencias.porId(id)?.nome ?: "Competência $id") to media else null
        }.sortedByDescending { it.second }.take(3),
    )
}

/** Aulas dadas em cada um dos últimos [meses] meses, o atual incluído. */
fun aulasPorMes(aulas: List<Aula>, agora: Long, meses: Int = 12): List<Pair<String, Int>> {
    if (aulas.isEmpty()) return emptyList()
    val atual = YearMonth.from(data(agora))
    val porMes = aulas.groupBy { YearMonth.from(data(it.data)) }.mapValues { (_, l) -> l.sumOf { it.numeroAulas } }
    return (meses - 1 downTo 0).map { atual.minusMonths(it.toLong()) }.map { MESES[it.monthValue - 1] to (porMes[it] ?: 0) }
}

/**
 * Ficha do instrutor: um resumo do trabalho dele para mostrar, por exemplo, a outra escola.
 * Só tem totais: nenhum nome nem nota de aluno sai na ficha.
 */
fun conteudoFichaInstrutor(
    instrutor: Utilizador,
    email: String?,
    escola: String,
    alunos: List<AlunoNaFicha>,
    definicoes: DefinicoesEscola,
    agora: Long,
    exames: List<Exame> = emptyList(),
): List<Bloco> = buildList {
    val minhas = alunos.flatMap { it.aulas }.filter { it.instrutorId == instrutor.uid }
    val desde = minhas.minOfOrNull { it.data }?.let { data(it) }?.let { "desde ${MESES[it.monthValue - 1]} ${it.year}" }
    val contexto = listOfNotNull(
        listOfNotNull(escola.takeIf { it.isNotBlank() }, desde).joinToString(", ").takeIf { it.isNotBlank() },
        email,
    ).joinToString(" - ")
    add(Bloco.Cabecalho("Ficha do instrutor", dataLonga(agora), instrutor.nome, contexto))

    add(
        Bloco.Numeros(
            listOf(
                "${alunos.size}" to if (alunos.size == 1) "aluno" else "alunos",
                "${minhas.sumOf { it.numeroAulas }}" to "aulas práticas dadas",
                "${alunos.count { it.prontidao.pronto }}" to "prontos para exame",
            ),
        ),
    )

    val r = resultados(alunos, definicoes)
    if (r.notaInicio != null && r.notaAgora != null) {
        add(Bloco.Seccao("Resultados dos alunos"))
        add(Bloco.Campo("Nota média no início", formatarMedia(r.notaInicio)))
        add(Bloco.Campo("Nota média agora", formatarMedia(r.notaAgora)))
        r.aulasAtePronto?.let { add(Bloco.Campo("Aulas até ficar pronto, em média", "$it")) }
    }

    // Só contam os exames em que o instrutor acompanhou o aluno e que já têm resultado.
    val comResultado = exames.filter { it.instrutorId == instrutor.uid && it.resultado != null }
    if (comResultado.isNotEmpty()) {
        val aprovados = comResultado.filter { it.resultado == ResultadoExame.APROVADO }
        add(Bloco.Seccao("Exames práticos"))
        add(Bloco.Campo("Alunos aprovados", "${aprovados.size}"))
        add(Bloco.Campo("Exames reprovados", "${comResultado.size - aprovados.size}"))
        if (aprovados.isNotEmpty()) {
            add(Bloco.Campo("Aprovados à primeira", "${aprovados.count { tentativa(it, exames) == 1 }} de ${aprovados.size}"))
        }
    }

    if (r.maisEvoluem.isNotEmpty()) {
        add(Bloco.Seccao("Onde os alunos mais evoluem"))
        r.maisEvoluem.forEach { (nome, subida) -> add(Bloco.Campo(nome, "+${formatarMedia(subida)}")) }
    }

    val porMes = aulasPorMes(minhas, agora)
    if (porMes.isNotEmpty()) {
        add(Bloco.Seccao("Aulas por mês"))
        add(Bloco.Barras(porMes))
    }
}
