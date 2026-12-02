package pt.cadernetadigital.app.ui.ficha

import pt.cadernetadigital.app.model.Aula
import pt.cadernetadigital.app.model.Competencias
import pt.cadernetadigital.app.model.EstadoMarcacao
import pt.cadernetadigital.app.model.Marcacao
import pt.cadernetadigital.app.model.Prontidao
import pt.cadernetadigital.app.model.Utilizador
import pt.cadernetadigital.app.model.formatarMedia
import pt.cadernetadigital.app.ui.dataCurta
import pt.cadernetadigital.app.ui.dataEHora

/**
 * Uma parte da ficha. O conteúdo é montado aqui (funções puras, com testes)
 * e desenhado no PDF em [FichaPdf].
 */
sealed interface Bloco {
    data class Titulo(val texto: String) : Bloco
    data class Seccao(val texto: String) : Bloco
    /** Uma linha "Etiqueta: valor", com a etiqueta a cinzento. */
    data class Campo(val etiqueta: String, val valor: String) : Bloco
    data class Texto(val texto: String, val secundario: Boolean = false) : Bloco
    data object Espaco : Bloco
}

/** Um aluno do instrutor, para a ficha do instrutor. */
data class AlunoNaFicha(val nome: String, val aulas: List<Aula>, val prontidao: Prontidao)

private fun cabecalho(titulo: String, pessoa: Utilizador, email: String?, perfil: String, emitidaEm: Long) = listOf(
    Bloco.Titulo(titulo),
    Bloco.Texto("Emitida em ${dataEHora(emitidaEm)}, na app Caderneta Digital, a pedido do próprio.", secundario = true),
    Bloco.Espaco,
    Bloco.Seccao("Dados pessoais"),
    Bloco.Campo("Nome", pessoa.nome),
    Bloco.Campo("Email", email ?: "-"),
    Bloco.Campo("Perfil", perfil),
)

private fun nomeCompetencia(id: Int) = Competencias.porId(id)?.nome ?: "Competência $id"

/** "Rotundas 3, Marcha-atrás 4" */
private fun notas(aula: Aula) =
    aula.avaliacoes.entries.sortedBy { it.key }.joinToString(", ") { (id, nota) -> "${nomeCompetencia(id)} $nota" }

private fun duracao(minutos: Int): String {
    val h = minutos / 60
    val m = minutos % 60
    return when {
        h == 0 -> "$m min"
        m == 0 -> "$h h"
        else -> "$h h $m min"
    }
}

/** Ficha do aluno: dados, progresso, competências, aulas e marcações. */
fun conteudoFichaAluno(
    aluno: Utilizador,
    email: String?,
    aulas: List<Aula>,
    prontidao: Prontidao,
    marcacoes: List<Marcacao>,
    agora: Long,
): List<Bloco> = buildList {
    addAll(cabecalho("Ficha do aluno", aluno, email, "Aluno", agora))

    add(Bloco.Espaco)
    add(Bloco.Seccao("Progresso"))
    add(Bloco.Campo("Aulas feitas", "${prontidao.aulasFeitas} de ${prontidao.minAulas}"))
    add(Bloco.Campo("Competências prontas", "${prontidao.competenciasProntas} de ${Competencias.TODAS.size}"))
    add(Bloco.Campo("Pronto para exame", if (prontidao.pronto) "Sim" else "Não"))

    add(Bloco.Espaco)
    add(Bloco.Seccao("Competências"))
    prontidao.competencias.forEach { c ->
        val media = c.media?.let { "média ${formatarMedia(it)}" } ?: "sem notas"
        val vezes = if (c.avaliacoes == 1) "1 avaliação" else "${c.avaliacoes} avaliações"
        add(Bloco.Campo(c.competencia.nome, "$vezes, $media"))
    }

    add(Bloco.Espaco)
    add(Bloco.Seccao("Aulas (${aulas.size})"))
    if (aulas.isEmpty()) add(Bloco.Texto("Ainda não há aulas registadas.", secundario = true))
    aulas.sortedBy { it.data }.forEach { a ->
        add(Bloco.Campo(dataEHora(a.data), duracao(a.duracaoMin)))
        add(Bloco.Texto(notas(a)))
        if (a.observacoes.isNotBlank()) add(Bloco.Texto("Observações: ${a.observacoes}", secundario = true))
    }

    val futuras = marcacoes.filter { it.inicio > agora && it.estado != EstadoMarcacao.REALIZADA }.sortedBy { it.inicio }
    add(Bloco.Espaco)
    add(Bloco.Seccao("Próximas marcações"))
    if (futuras.isEmpty()) add(Bloco.Texto("Sem marcações.", secundario = true))
    futuras.forEach { m ->
        add(Bloco.Campo(dataEHora(m.inicio), if (m.estado == EstadoMarcacao.PEDIDA) "Pedido à espera" else "Marcada"))
    }
}

/** Ficha do instrutor: dados, alunos e aulas registadas. */
fun conteudoFichaInstrutor(
    instrutor: Utilizador,
    email: String?,
    alunos: List<AlunoNaFicha>,
    marcacoes: List<Marcacao>,
    agora: Long,
): List<Bloco> = buildList {
    addAll(cabecalho("Ficha do instrutor", instrutor, email, "Instrutor", agora))

    val todasAsAulas = alunos.flatMap { a -> a.aulas.map { a.nome to it } }.sortedBy { it.second.data }
    val futuras = marcacoes.count { it.inicio > agora && it.estado == EstadoMarcacao.MARCADA }

    add(Bloco.Espaco)
    add(Bloco.Seccao("Resumo"))
    add(Bloco.Campo("Alunos", "${alunos.size}"))
    add(Bloco.Campo("Aulas registadas", "${todasAsAulas.size}"))
    add(Bloco.Campo("Próximas aulas marcadas", "$futuras"))

    add(Bloco.Espaco)
    add(Bloco.Seccao("Alunos"))
    if (alunos.isEmpty()) add(Bloco.Texto("Ainda não tens alunos.", secundario = true))
    alunos.sortedBy { it.nome.lowercase() }.forEach { a ->
        val p = a.prontidao
        val estado = if (p.pronto) "pronto para exame" else "${p.competenciasProntas} de ${Competencias.TODAS.size} competências"
        add(Bloco.Campo(a.nome, "${p.aulasFeitas} de ${p.minAulas} aulas, $estado"))
    }

    add(Bloco.Espaco)
    add(Bloco.Seccao("Aulas registadas"))
    if (todasAsAulas.isEmpty()) add(Bloco.Texto("Ainda não registaste aulas.", secundario = true))
    todasAsAulas.forEach { (nome, a) ->
        add(Bloco.Campo("${dataCurta(a.data)} - $nome", duracao(a.duracaoMin)))
        add(Bloco.Texto(notas(a), secundario = true))
    }
}
