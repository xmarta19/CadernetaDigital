package pt.cadernetadigital.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class HorarioEscolaTest {

    private val segunda = LocalDate.of(2026, 11, 30)
    private val sabado = LocalDate.of(2026, 12, 5)
    private val domingo = LocalDate.of(2026, 12, 6)

    @Test
    fun diaDeSemana_tem10BlocosDas9As18() {
        assertEquals((9..18).toList(), HorarioEscola.horasDoDia(segunda))
    }

    @Test
    fun sabado_tem4BlocosDas9As12() {
        assertEquals(listOf(9, 10, 11, 12), HorarioEscola.horasDoDia(sabado))
    }

    @Test
    fun domingo_estaFechado() {
        assertTrue(HorarioEscola.horasDoDia(domingo).isEmpty())
        assertTrue(HorarioEscola.blocosLivres(domingo, emptySet()).isEmpty())
    }

    @Test
    fun diasDaAgenda_mostraDiasFechadosComAulasEDiasPassadosPorRegistar() {
        val horario = DefinicoesEscola.HORARIO_PADRAO
        fun dias(comAulas: Set<LocalDate> = emptySet(), porRegistar: Set<LocalDate> = emptySet()) =
            HorarioEscola.diasDaAgenda(sabado, 3, horario, comAulas, porRegistar)
        val sexta = sabado.minusDays(1)

        assertEquals(listOf(sabado, domingo.plusDays(1), domingo.plusDays(2)), dias())
        assertEquals(listOf(sabado, domingo, domingo.plusDays(1)), dias(comAulas = setOf(domingo)))
        assertEquals(listOf(sexta, sabado, domingo.plusDays(1)), dias(porRegistar = setOf(sexta, sabado)))
        // Só a última semana, e no máximo 2 dias.
        assertEquals(sabado, dias(porRegistar = setOf(sabado.minusDays(8))).first())
        assertEquals(
            listOf(sabado.minusDays(2), sexta, sabado),
            dias(porRegistar = setOf(sabado.minusDays(3), sabado.minusDays(2), sexta)),
        )
    }

    @Test
    fun inicioDoBloco_usaAHoraDePortugal() {
        // Inverno: Portugal está em UTC+0
        assertEquals(
            Instant.parse("2026-11-30T09:00:00Z").toEpochMilli(),
            HorarioEscola.inicioDoBloco(segunda, 9),
        )
        // Verão: Portugal está em UTC+1
        assertEquals(
            Instant.parse("2026-07-01T08:00:00Z").toEpochMilli(),
            HorarioEscola.inicioDoBloco(LocalDate.of(2026, 7, 1), 9),
        )
    }

    @Test
    fun blocosOcupados_ficamDeFora() {
        val ocupados = setOf(
            HorarioEscola.inicioDoBloco(segunda, 9),
            HorarioEscola.inicioDoBloco(segunda, 14),
        )
        val livres = HorarioEscola.blocosLivres(segunda, ocupados)

        assertEquals(8, livres.size)
        assertFalse(livres.contains(HorarioEscola.inicioDoBloco(segunda, 9)))
        assertTrue(livres.contains(HorarioEscola.inicioDoBloco(segunda, 10)))
    }

    @Test
    fun blocosQueJaComecaram_ficamDeFora() {
        val agora = HorarioEscola.inicioDoBloco(segunda, 12) + 60_000 // 12:01
        val livres = HorarioEscola.blocosLivres(segunda, emptySet(), agora = agora)

        assertEquals((13..18).map { HorarioEscola.inicioDoBloco(segunda, it) }, livres)
    }

    @Test
    fun proximosDiasAbertos_saltaODomingo() {
        val dias = HorarioEscola.proximosDiasAbertos(sabado, 3)

        assertEquals(listOf(sabado, LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 8)), dias)
    }

    @Test
    fun proximosBlocosLivres_saltaOcupadosEPassaParaODiaSeguinte() {
        // Sábado às 11:30: só resta o bloco das 12h, que está ocupado. Domingo está fechado.
        val agora = HorarioEscola.inicioDoBloco(sabado, 11) + 30 * 60_000
        val ocupados = setOf(HorarioEscola.inicioDoBloco(sabado, 12), HorarioEscola.inicioDoBloco(LocalDate.of(2026, 12, 7), 9))
        val livres = HorarioEscola.proximosBlocosLivres(agora, ocupados, quantos = 2)

        val segunda = LocalDate.of(2026, 12, 7)
        assertEquals(listOf(HorarioEscola.inicioDoBloco(segunda, 10), HorarioEscola.inicioDoBloco(segunda, 11)), livres)
    }

    @Test
    fun idMarcacao_mesmoBlocoMesmoId_outroInstrutorOutroId() {
        val inicio = HorarioEscola.inicioDoBloco(segunda, 10)

        assertEquals(Marcacao.idMarcacao("rui", inicio), Marcacao.idMarcacao("rui", inicio))
        assertNotEquals(Marcacao.idMarcacao("rui", inicio), Marcacao.idMarcacao("sofia", inicio))
        assertNotEquals(
            Marcacao.idMarcacao("rui", inicio),
            Marcacao.idMarcacao("rui", HorarioEscola.inicioDoBloco(segunda, 11)),
        )
    }
}
