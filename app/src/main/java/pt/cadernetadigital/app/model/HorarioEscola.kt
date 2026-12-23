package pt.cadernetadigital.app.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

/** Horário da escola: dia da semana -> a que horas abre e fecha. Os dias que faltam estão fechados. */
typealias Horario = Map<DayOfWeek, HorarioDia>

/**
 * Horário da escola em blocos de 1 hora (funções puras, com testes).
 * O horário vem das definições da escola. Por omissão: segunda a sexta das 9h às 19h,
 * sábado das 9h às 13h, domingo fechado.
 */
object HorarioEscola {
    const val DURACAO_BLOCO_MIN = 60
    val ZONA: ZoneId = ZoneId.of("Europe/Lisbon")

    /** Horas de início dos blocos de um dia. */
    fun horasDoDia(dia: LocalDate, horario: Horario = DefinicoesEscola.HORARIO_PADRAO): List<Int> =
        horario[dia.dayOfWeek]?.horas.orEmpty()

    /** Início de um bloco em epoch millis, na hora de Portugal. */
    fun inicioDoBloco(dia: LocalDate, hora: Int, zona: ZoneId = ZONA): Long =
        dia.atTime(hora, 0).atZone(zona).toInstant().toEpochMilli()

    /** Inícios (epoch millis) de todos os blocos de um dia. */
    fun blocosDoDia(dia: LocalDate, horario: Horario = DefinicoesEscola.HORARIO_PADRAO, zona: ZoneId = ZONA): List<Long> =
        horasDoDia(dia, horario).map { inicioDoBloco(dia, it, zona) }

    /**
     * Blocos livres de um instrutor num dia.
     *
     * @param ocupados inícios dos blocos que já têm marcação (pedida, marcada ou realizada).
     * @param agora se for dado, os blocos que já começaram também ficam de fora.
     */
    fun blocosLivres(
        dia: LocalDate,
        ocupados: Set<Long>,
        agora: Long? = null,
        horario: Horario = DefinicoesEscola.HORARIO_PADRAO,
        zona: ZoneId = ZONA,
    ): List<Long> = blocosDoDia(dia, horario, zona).filter { inicio ->
        inicio !in ocupados && (agora == null || inicio > agora)
    }

    /**
     * Dias que aparecem nas agendas: a partir de [hoje], os próximos [quantos] dias em que a escola abre.
     * Procura no máximo 8 semanas, para um horário sem dias abertos não ficar a procurar para sempre.
     */
    fun proximosDiasAbertos(
        hoje: LocalDate,
        quantos: Int = 7,
        horario: Horario = DefinicoesEscola.HORARIO_PADRAO,
    ): List<LocalDate> =
        generateSequence(hoje) { it.plusDays(1) }
            .take(56)
            .filter { horasDoDia(it, horario).isNotEmpty() }
            .take(quantos)
            .toList()
            .ifEmpty { listOf(hoje) }

    /**
     * Os [quantos] dias da agenda do instrutor: os próximos com horário ou [comAulas] (a escola pode ter
     * fechado um dia depois de haver aulas) e, antes deles, até 2 dias da última semana com aulas [porRegistar].
     */
    fun diasDaAgenda(
        hoje: LocalDate,
        quantos: Int,
        horario: Horario,
        comAulas: Set<LocalDate>,
        porRegistar: Set<LocalDate>,
    ): List<LocalDate> {
        val passados = porRegistar.filter { it < hoje && it >= hoje.minusDays(7) }.sorted().takeLast(2)
        val proximos = generateSequence(hoje) { it.plusDays(1) }
            .take(56)
            .filter { horasDoDia(it, horario).isNotEmpty() || it in comAulas }
            .take(quantos - passados.size)
            .toList()
            .ifEmpty { listOf(hoje) }
        return passados + proximos
    }

    /** Os primeiros [quantos] blocos livres a partir de [agora], para sugerir a próxima aula. */
    fun proximosBlocosLivres(
        agora: Long,
        ocupados: Set<Long>,
        quantos: Int = 3,
        horario: Horario = DefinicoesEscola.HORARIO_PADRAO,
        zona: ZoneId = ZONA,
    ): List<Long> {
        val hoje = java.time.Instant.ofEpochMilli(agora).atZone(zona).toLocalDate()
        return proximosDiasAbertos(hoje, 14, horario)
            .asSequence()
            .flatMap { blocosLivres(it, ocupados, agora, horario, zona) }
            .take(quantos)
            .toList()
    }
}
