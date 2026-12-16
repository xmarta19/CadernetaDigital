package pt.cadernetadigital.app.ui.ficha

import pt.cadernetadigital.app.model.Aula
import pt.cadernetadigital.app.model.Exame
import pt.cadernetadigital.app.model.HorarioEscola
import pt.cadernetadigital.app.model.Prontidao
import pt.cadernetadigital.app.model.MIN_TEORICAS
import pt.cadernetadigital.app.model.ResultadoExame
import pt.cadernetadigital.app.model.Teorica
import pt.cadernetadigital.app.model.TipoExame
import pt.cadernetadigital.app.model.Utilizador
import pt.cadernetadigital.app.model.formatarMedia
import pt.cadernetadigital.app.model.contarTeoricas
import pt.cadernetadigital.app.model.tentativa
import java.time.Instant
import java.time.YearMonth
import java.time.temporal.ChronoUnit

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
    /** Um mês do registo de aulas: nome à esquerda, dias no meio e total à direita. */
    data class Mes(val mes: String, val dias: String, val total: String) : Bloco
    /** Gráfico de barras pequeno: etiqueta por baixo e valor por cima. */
    data class Barras(val itens: List<Pair<String, Int>>) : Bloco
}

/** Um aluno do instrutor, para a ficha do instrutor. */
data class AlunoNaFicha(val uid: String, val aulas: List<Aula>)

private val MESES = listOf("jan", "fev", "mar", "abr", "mai", "jun", "jul", "ago", "set", "out", "nov", "dez")

private fun data(epochMillis: Long) = Instant.ofEpochMilli(epochMillis).atZone(HorarioEscola.ZONA)

/** "4 dez 2026" */
private fun dataLonga(epochMillis: Long) = data(epochMillis).let { "${it.dayOfMonth} ${MESES[it.monthValue - 1]} ${it.year}" }

/** "4 dez" */
private fun diaMes(epochMillis: Long) = data(epochMillis).let { "${it.dayOfMonth} ${MESES[it.monthValue - 1]}" }

/** A data da ficha. Sem rede é a dos dados, se não forem de hoje: "Dados de 14 dez 2026". */
private fun dataDaFicha(agora: Long, dadosDe: Long?): String =
    if (dadosDe == null || data(dadosDe).toLocalDate() == data(agora).toLocalDate()) dataLonga(agora) else "Dados de ${dataLonga(dadosDe)}"

private fun plural(n: Int, um: String, varios: String) = if (n == 1) "1 $um" else "$n $varios"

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
 * Ficha do aluno, numa página: se está pronto para exame (ou se já foi aprovado), as teóricas,
 * os exames, as notas de todas as competências e o registo das aulas práticas.
 */
fun conteudoFichaAluno(
    aluno: Utilizador,
    escola: String,
    aulas: List<Aula>,
    prontidao: Prontidao,
    agora: Long,
    exames: List<Exame> = emptyList(),
    teoricas: Int = 0,
    minTeoricas: Int = MIN_TEORICAS,
    dadosDe: Long? = null,
): List<Bloco> = buildList {
    add(Bloco.Cabecalho("Ficha do aluno", dataDaFicha(agora, dadosDe), aluno.nome, escola))

    val aprovado = exames.firstOrNull { it.tipo == TipoExame.PRATICO && it.resultado == ResultadoExame.APROVADO }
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
                "$teoricas de $minTeoricas" to "aulas teóricas",
                "${prontidao.competenciasProntas} de ${prontidao.competencias.size}" to "competências prontas",
            ),
        ),
    )

    // Código primeiro (vem antes do prático), cada um por ordem de data.
    if (exames.isNotEmpty()) {
        add(Bloco.Seccao("Exames"))
        exames.sortedWith(compareBy<Exame> { it.tipo }.thenBy { it.inicio }).forEach { e ->
            val nome = if (e.tipo == TipoExame.CODIGO) "Código" else "Prático"
            val etiqueta = "$nome, ${tentativa(e, exames)}.ª tentativa, ${dataLonga(e.inicio)}"
            val erradas = e.erradas?.let { if (it == 1) ", 1 errada" else ", $it erradas" }.orEmpty()
            add(
                when {
                    e.resultado == ResultadoExame.APROVADO -> Bloco.Campo(etiqueta, "aprovado$erradas")
                    e.resultado == ResultadoExame.REPROVADO -> Bloco.Campo(etiqueta, "", "reprovado$erradas")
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

/** Quantas há em cada um dos últimos [meses] meses, o atual incluído: (data, quantidade). */
private fun porMes(itens: List<Pair<Long, Int>>, agora: Long, meses: Int = 12): List<Pair<String, Int>> {
    if (itens.isEmpty()) return emptyList()
    val atual = YearMonth.from(data(agora))
    val contagem = itens.groupBy { YearMonth.from(data(it.first)) }.mapValues { (_, l) -> l.sumOf { it.second } }
    return (meses - 1 downTo 0).map { atual.minusMonths(it.toLong()) }.map { MESES[it.monthValue - 1] to (contagem[it] ?: 0) }
}

/** Aulas práticas dadas em cada um dos últimos [meses] meses. */
fun aulasPorMes(aulas: List<Aula>, agora: Long, meses: Int = 12) = porMes(aulas.map { it.data to it.numeroAulas }, agora, meses)

/** Exames por mês, em média, do mês do primeiro até ao atual. */
private fun examesPorMes(exames: List<Exame>, agora: Long): String {
    val primeiro = YearMonth.from(data(exames.minOf { it.inicio }))
    val meses = primeiro.until(YearMonth.from(data(agora)), ChronoUnit.MONTHS) + 1
    return formatarMedia(exames.size.toDouble() / meses)
}

/**
 * Ficha do instrutor: um resumo do trabalho dele para mostrar, por exemplo, a outra escola.
 * Só tem totais: nenhum nome nem nota de aluno sai na ficha.
 * O código conta os alunos que foram às teóricas dele; o prático, os exames em que os acompanhou.
 */
fun conteudoFichaInstrutor(
    instrutor: Utilizador,
    alunos: List<AlunoNaFicha>,
    agora: Long,
    exames: List<Exame> = emptyList(),
    teoricas: List<Teorica> = emptyList(),
    teoricasPorHora: Boolean = false,
    dadosDe: Long? = null,
): List<Bloco> = buildList {
    val minhas = alunos.flatMap { it.aulas }.filter { it.instrutorId == instrutor.uid }
    val dadas = teoricas.filter { it.instrutorId == instrutor.uid && it.fim <= agora && it.presencas.isNotEmpty() }
    val desde = (minhas.map { it.data } + dadas.map { it.inicio }).minOrNull()
        ?.let { data(it) }?.let { "desde ${MESES[it.monthValue - 1]} ${it.year}" }.orEmpty()
    add(Bloco.Cabecalho("Ficha do instrutor", dataDaFicha(agora, dadosDe), instrutor.nome, desde))

    add(
        Bloco.Numeros(
            listOf(
                "${alunos.size}" to if (alunos.size == 1) "aluno" else "alunos",
                "${minhas.sumOf { it.numeroAulas }}" to "aulas práticas dadas",
                "${contarTeoricas(dadas, teoricasPorHora)}" to "aulas teóricas dadas",
            ),
        ),
    )

    val foram = dadas.flatMap { it.presencas }.toSet()
    val codigos = exames.filter { it.tipo == TipoExame.CODIGO && it.alunoId in foram && it.resultado != null }
    if (codigos.isNotEmpty()) {
        val aprovados = codigos.filter { it.resultado == ResultadoExame.APROVADO }
        add(Bloco.Seccao("Exame de código"))
        add(Bloco.Campo("Alunos aprovados", "${aprovados.size}"))
        add(Bloco.Campo("Exames reprovados", "${codigos.size - aprovados.size}"))
        if (aprovados.isNotEmpty()) {
            add(Bloco.Campo("Aprovados à primeira", "${aprovados.count { tentativa(it, exames) == 1 }} de ${aprovados.size}"))
        }
        codigos.mapNotNull { it.erradas }.takeIf { it.isNotEmpty() }
            ?.let { add(Bloco.Campo("Respostas erradas, em média", formatarMedia(it.average()))) }
        add(Bloco.Campo("Exames por mês, em média", examesPorMes(codigos, agora)))
    }

    // Só contam os exames em que o instrutor acompanhou o aluno e que já têm resultado.
    val praticos = exames.filter { it.tipo == TipoExame.PRATICO && it.instrutorId == instrutor.uid && it.resultado != null }
    if (praticos.isNotEmpty()) {
        val aprovados = praticos.filter { it.resultado == ResultadoExame.APROVADO }
        add(Bloco.Seccao("Exame prático"))
        add(Bloco.Campo("Alunos aprovados", "${aprovados.size}"))
        add(Bloco.Campo("Exames reprovados", "${praticos.size - aprovados.size}"))
        if (aprovados.isNotEmpty()) {
            add(Bloco.Campo("Aprovados à primeira", "${aprovados.count { tentativa(it, exames) == 1 }} de ${aprovados.size}"))
        }
        // Aulas práticas que cada aluno teve antes do primeiro exame, com qualquer instrutor.
        val primeiros = praticos.groupBy { it.alunoId }.mapValues { (_, l) -> l.minOf { it.inicio } }
        val aulasAntes = alunos.mapNotNull { a ->
            primeiros[a.uid]?.let { inicio -> a.aulas.filter { it.data < inicio }.sumOf { it.numeroAulas } }
        }
        if (aulasAntes.isNotEmpty()) add(Bloco.Campo("Aulas até ao primeiro exame, em média", "${Math.round(aulasAntes.average())}"))
        add(Bloco.Campo("Exames por mês, em média", examesPorMes(praticos, agora)))
    }

    val praticasPorMes = aulasPorMes(minhas, agora)
    if (praticasPorMes.isNotEmpty()) {
        add(Bloco.Seccao("Aulas práticas por mês"))
        add(Bloco.Barras(praticasPorMes))
    }
    val teoricasPorMes = porMes(dadas.map { it.inicio to if (teoricasPorHora) it.blocos else 1 }, agora)
    if (teoricasPorMes.isNotEmpty()) {
        add(Bloco.Seccao("Aulas teóricas por mês"))
        add(Bloco.Barras(teoricasPorMes))
    }
}
