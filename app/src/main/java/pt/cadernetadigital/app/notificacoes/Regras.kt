package pt.cadernetadigital.app.notificacoes

import pt.cadernetadigital.app.model.Aviso
import pt.cadernetadigital.app.model.EstadoMarcacao
import pt.cadernetadigital.app.model.Exame
import pt.cadernetadigital.app.model.HorarioEscola
import pt.cadernetadigital.app.model.Marcacao
import pt.cadernetadigital.app.model.Teorica
import pt.cadernetadigital.app.model.TipoAviso
import pt.cadernetadigital.app.model.TipoExame
import pt.cadernetadigital.app.model.grupoSeguido
import pt.cadernetadigital.app.ui.dataCurta
import pt.cadernetadigital.app.ui.dataEHora
import java.time.Instant
import java.time.LocalDate

/** Avisos da agenda que cada pessoa pode ligar ou desligar no Perfil. */
enum class TipoEvento { PROPOSTA_NOVA, AULA_MARCADA, RECUSA, PEDIDO_NOVO, RESPOSTA, POR_REGISTAR }

/** O que cada pessoa escolheu receber. */
data class Escolhas(
    /** Minutos antes de cada aula. Null desliga os lembretes. */
    val antecedenciaMin: Int?,
    /** Instrutor: um lembrete só, antes da primeira aula do dia. */
    val soPrimeiraDoDia: Boolean = false,
    val desligados: Set<TipoEvento> = emptySet(),
) {
    fun liga(tipo: TipoEvento) = tipo !in desligados

    companion object {
        fun porOmissao(instrutor: Boolean) = Escolhas(if (instrutor) 15 else 24 * 60)
    }
}

/** Algo de que se avisa antes: uma aula (ou aulas seguidas), um exame ou uma teórica. */
data class Compromisso(val id: String, val inicio: Long, val nome: String, val detalhe: String = "")

/** Um alarme: mostra um lembrete ou, sem [titulo], manda verificar a agenda. */
data class Alarme(val id: String, val quando: Long, val titulo: String? = null, val texto: String = "")

data class Evento(val tipo: TipoEvento, val titulo: String, val texto: String)

/** Eventos novos e o estado a guardar para a próxima verificação. */
data class Resultado(val eventos: List<Evento>, val estado: Set<String>)

private const val MINUTO = 60_000L
private const val HORA = 60 * MINUTO

/** Só se agenda o que está nas próximas 2 semanas. */
private const val HORIZONTE = 14 * 24 * HORA

/** Uma aula que acabou há mais do que isto já não dá aviso de "por registar". */
private const val JANELA_REGISTO = 12 * HORA

private fun dia(t: Long): LocalDate = Instant.ofEpochMilli(t).atZone(HorarioEscola.ZONA).toLocalDate()

private fun hora(t: Long): String = Instant.ofEpochMilli(t).atZone(HorarioEscola.ZONA).let { "%02d:%02d".format(it.hour, it.minute) }

private fun diaRelativo(t: Long, desde: Long): String = when (dia(t)) {
    dia(desde) -> "hoje"
    dia(desde).plusDays(1) -> "amanhã"
    else -> dataCurta(t)
}

/** "hoje às 09:00", "amanhã às 09:00" ou "Sex, 11 dez às 09:00", visto a partir de [desde]. */
fun quandoRelativo(t: Long, desde: Long): String = "${diaRelativo(t, desde)} às ${hora(t)}"

/** Lembretes das próximas 2 semanas que ainda não passaram. */
fun lembretes(compromissos: List<Compromisso>, escolhas: Escolhas, agora: Long): List<Alarme> {
    val antes = (escolhas.antecedenciaMin ?: return emptyList()) * MINUTO
    val futuros = compromissos.filter { it.inicio > agora && it.inicio <= agora + HORIZONTE }.sortedBy { it.inicio }
    val alarmes = if (escolhas.soPrimeiraDoDia) {
        futuros.groupBy { dia(it.inicio) }.map { (d, doDia) ->
            val p = doDia.first()
            val quando = p.inicio - antes
            if (doDia.size == 1) {
                lembrete(p, quando)
            } else {
                val detalhe = if (p.detalhe.isEmpty()) "" else ", ${p.detalhe}"
                Alarme("dia_$d", quando, "${doDia.size} aulas ${diaRelativo(p.inicio, quando)}", "A primeira às ${hora(p.inicio)}$detalhe")
            }
        }
    } else {
        futuros.map { lembrete(it, it.inicio - antes) }
    }
    return alarmes.filter { it.quando > agora }
}

private fun lembrete(c: Compromisso, quando: Long) =
    Alarme("l_${c.id}", quando, "${c.nome} ${quandoRelativo(c.inicio, quando)}", c.detalhe)

/** As marcações juntas em aulas seguidas, por ordem. */
fun grupos(marcacoes: List<Marcacao>): List<List<Marcacao>> {
    val vistos = mutableSetOf<String>()
    return marcacoes.sortedBy { it.inicio }.mapNotNull { m ->
        if (m.id in vistos) return@mapNotNull null
        grupoSeguido(m, marcacoes).also { g -> g.forEach { vistos += it.id } }
    }
}

private fun fim(g: List<Marcacao>) = g.last().inicio + g.last().duracaoMin * MINUTO

private fun rotulo(m: Marcacao, agora: Long) = if (m.caducou(agora)) "CADUCADA" else m.estado.name

private fun quantas(n: Int, uma: String, varias: String) = if (n > 1) varias.replace("#", "$n") else uma

/** Estado de cada marcação na verificação anterior, por id. */
private fun estadosAnteriores(anterior: Set<String>?): Map<String, String> =
    anterior.orEmpty().filter { it.startsWith("m:") }.associate { it.substring(2).substringBeforeLast(":") to it.substringAfterLast(":") }

/** Aulas, exames e o horário de cada um, para os lembretes do aluno. */
fun compromissosAluno(marcacoes: List<Marcacao>, exames: List<Compromisso>): List<Compromisso> =
    grupos(marcacoes.filter { it.estado == EstadoMarcacao.MARCADA && it.exameId == null }).map { g ->
        Compromisso(g.first().id, g.first().inicio, quantas(g.size, "Aula", "# aulas"), "${hora(g.first().inicio)} - ${hora(fim(g))}")
    } + exames

/** Um exame ainda sem resultado, com o horário. */
fun compromissoExame(e: Exame): Compromisso? = if (e.resultado != null) null else
    Compromisso(e.id, e.inicio, if (e.tipo == TipoExame.CODIGO) "Exame de código" else "Exame prático", "${hora(e.inicio)} - ${hora(e.fim)}")

fun compromissoTeorica(t: Teorica) = Compromisso(t.id, t.inicio, "Teórica", t.tema)

/** Aulas e exames do instrutor (aulas seguidas contam como uma), com o nome do aluno. */
fun compromissosInstrutor(marcacoes: List<Marcacao>, nome: (String) -> String): List<Compromisso> =
    grupos(marcacoes.filter { it.estado == EstadoMarcacao.MARCADA }).map { g ->
        val p = g.first()
        val o = if (p.exameId != null) "Exame prático" else quantas(g.size, "Aula", "# aulas")
        Compromisso(p.id, p.inicio, o, nome(p.alunoId))
    }

/**
 * O que mudou para o aluno desde a última verificação ([anterior]; null na primeira, que não avisa de nada):
 * propostas novas, pedidos aceites, aulas marcadas pela escola, recusas e cancelamentos.
 */
fun eventosAluno(uid: String, marcacoes: List<Marcacao>, avisos: List<Aviso>, anterior: Set<String>?, agora: Long): Resultado {
    val antes = estadosAnteriores(anterior)
    val estado = mutableSetOf<String>()
    val eventos = mutableListOf<Evento>()
    for (g in grupos(marcacoes)) {
        val r = rotulo(g.first(), agora)
        g.forEach { estado += "m:${it.id}:$r" }
        // Um grupo que já começou não avisa: as aulas a seguir não são novas.
        if (anterior == null || g.first().inicio <= agora) continue
        // Só conta o que mudou, por exemplo uma aula nova encostada a outra já conhecida.
        val novas = g.filter { antes[it.id] != r }
        val p = novas.firstOrNull() ?: continue
        val ant = antes[p.id]
        when {
            r == "PROPOSTA" -> eventos += Evento(
                TipoEvento.PROPOSTA_NOVA,
                quantas(novas.size, "Nova proposta de aula", "Proposta de # aulas"),
                "${dataEHora(p.inicio)}. Responde até ${dataEHora(p.expiraEm ?: p.inicio)}.",
            )
            r == "MARCADA" && p.exameId == null && ant == "PEDIDA" ->
                eventos += Evento(TipoEvento.AULA_MARCADA, "Pedido aceite", dataEHora(p.inicio))
            r == "MARCADA" && p.exameId == null && ant == null && p.criadaPor != uid ->
                eventos += Evento(TipoEvento.AULA_MARCADA, quantas(novas.size, "Aula marcada", "# aulas marcadas"), dataEHora(p.inicio))
        }
    }
    for (a in avisos.filter { it.tipo != TipoAviso.PROPOSTA_RECUSADA }) {
        val chave = "a:${a.id}"
        estado += chave
        if (anterior == null || chave in anterior || a.criadoPor == uid || a.inicio <= agora) continue
        val titulo = when (a.tipo) {
            TipoAviso.PEDIDO_RECUSADO -> "Pedido recusado"
            TipoAviso.PROPOSTA_CANCELADA -> "Proposta cancelada"
            else -> quantas(a.quantas, "Aula cancelada", "# aulas canceladas")
        }
        eventos += Evento(TipoEvento.RECUSA, titulo, dataEHora(a.inicio))
    }
    return Resultado(eventos, estado)
}

/**
 * O que mudou para o instrutor: pedidos novos, respostas às propostas (aceite, recusada, sem resposta)
 * e aulas que acabaram sem registo. [registadas] são as marcações com aula ainda por enviar ou recusada.
 */
fun eventosInstrutor(
    uid: String,
    marcacoes: List<Marcacao>,
    recusas: List<Aviso>,
    registadas: Set<String>,
    nome: (String) -> String,
    anterior: Set<String>?,
    agora: Long,
): Resultado {
    val antes = estadosAnteriores(anterior)
    val estado = mutableSetOf<String>()
    val eventos = mutableListOf<Evento>()
    for (g in grupos(marcacoes.filter { it.inicio + it.duracaoMin * MINUTO > agora - JANELA_REGISTO })) {
        val p = g.first()
        val r = rotulo(p, agora)
        val quem = nome(p.alunoId)
        val porRegistar = r == "MARCADA" && p.exameId == null && fim(g) <= agora && p.id !in registadas
        if (porRegistar) {
            val chave = "r:${p.id}"
            estado += chave
            if (anterior != null && chave !in anterior) {
                eventos += Evento(TipoEvento.POR_REGISTAR, quantas(g.size, "Aula por registar", "# aulas por registar"), "$quem, ${dataEHora(p.inicio)}")
            }
        }
        g.forEach { estado += "m:${it.id}:$r" }
        if (anterior == null || p.inicio <= agora) continue
        val novas = g.filter { antes[it.id] != r }
        val nova = novas.firstOrNull() ?: continue
        val quando = "$quem, ${dataEHora(nova.inicio)}"
        when {
            r == "PEDIDA" && nova.criadaPor != uid ->
                eventos += Evento(TipoEvento.PEDIDO_NOVO, quantas(novas.size, "Novo pedido de aula", "Pedido de # aulas"), quando)
            r == "MARCADA" && antes[nova.id] == "PROPOSTA" ->
                eventos += Evento(TipoEvento.RESPOSTA, "Proposta aceite", quando)
            r == "CADUCADA" ->
                eventos += Evento(TipoEvento.RESPOSTA, "Proposta sem resposta", quando)
        }
    }
    for (a in recusas) {
        val chave = "a:${a.id}"
        estado += chave
        if (anterior == null || chave in anterior || a.criadoPor == uid || a.inicio <= agora) continue
        eventos += Evento(TipoEvento.RESPOSTA, "Proposta recusada", "${nome(a.alunoId)}, ${dataEHora(a.inicio)}")
    }
    return Resultado(eventos, estado)
}

/** Alarmes no fim de cada aula ainda por registar, para verificar logo a seguir. */
fun fimDasAulas(marcacoes: List<Marcacao>, agora: Long): List<Alarme> =
    grupos(marcacoes.filter { it.estado == EstadoMarcacao.MARCADA && it.exameId == null })
        .map { g -> Alarme("v_${g.first().id}", fim(g) + MINUTO) }
        .filter { it.quando > agora && it.quando <= agora + HORIZONTE }
