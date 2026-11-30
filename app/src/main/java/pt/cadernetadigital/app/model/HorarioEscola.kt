package pt.cadernetadigital.app.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

/**
 * Horário fixo da escola, em blocos de 1 hora (função pura, com testes).
 * Segunda a sexta das 9h às 19h, sábado das 9h às 13h, domingo fechado.
 */
object HorarioEscola {
    const val DURACAO_BLOCO_MIN = 60
    val ZONA: ZoneId = ZoneId.of("Europe/Lisbon")

    private val HORAS_SEMANA = 9..18 // último bloco começa às 18h e acaba às 19h
    private val HORAS_SABADO = 9..12 // último bloco começa às 12h e acaba às 13h

    /** Horas de início dos blocos de um dia. */
    fun horasDoDia(dia: LocalDate): List<Int> = when (dia.dayOfWeek) {
        DayOfWeek.SUNDAY -> emptyList()
        DayOfWeek.SATURDAY -> HORAS_SABADO.toList()
        else -> HORAS_SEMANA.toList()
    }

    /** Início de um bloco em epoch millis, na hora de Portugal. */
    fun inicioDoBloco(dia: LocalDate, hora: Int, zona: ZoneId = ZONA): Long =
        dia.atTime(hora, 0).atZone(zona).toInstant().toEpochMilli()

    /** Inícios (epoch millis) de todos os blocos de um dia. */
    fun blocosDoDia(dia: LocalDate, zona: ZoneId = ZONA): List<Long> =
        horasDoDia(dia).map { inicioDoBloco(dia, it, zona) }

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
        zona: ZoneId = ZONA,
    ): List<Long> = blocosDoDia(dia, zona).filter { inicio ->
        inicio !in ocupados && (agora == null || inicio > agora)
    }

    /** Dias que aparecem nas agendas: a partir de [hoje], os próximos [quantos] dias em que a escola abre. */
    fun proximosDiasAbertos(hoje: LocalDate, quantos: Int = 7): List<LocalDate> =
        generateSequence(hoje) { it.plusDays(1) }
            .filter { horasDoDia(it).isNotEmpty() }
            .take(quantos)
            .toList()

    /** Os primeiros [quantos] blocos livres a partir de [agora], para sugerir a próxima aula. */
    fun proximosBlocosLivres(
        agora: Long,
        ocupados: Set<Long>,
        quantos: Int = 3,
        zona: ZoneId = ZONA,
    ): List<Long> {
        val hoje = java.time.Instant.ofEpochMilli(agora).atZone(zona).toLocalDate()
        return proximosDiasAbertos(hoje, 14)
            .asSequence()
            .flatMap { blocosLivres(it, ocupados, agora, zona) }
            .take(quantos)
            .toList()
    }
}
