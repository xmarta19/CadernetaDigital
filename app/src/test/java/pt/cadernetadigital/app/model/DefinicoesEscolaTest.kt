package pt.cadernetadigital.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class DefinicoesEscolaTest {

    @Test
    fun valoresDoFirestoreSaoLidos() {
        val d = DefinicoesEscola.deValores(
            minAulas = 20L,
            minAvaliacoes = 3L,
            mediaMinima = 3.5,
            horario = mapOf("1" to listOf(8L, 20L), "7" to listOf(10L, 12L)),
            duracaoAula = 50L,
            maxSeguidas = 2L,
        )
        assertEquals(20, d.minAulas)
        assertEquals(3, d.minAvaliacoes)
        assertEquals(3.5, d.mediaMinima, 0.0)
        assertEquals(HorarioDia(8, 20), d.horario[DayOfWeek.MONDAY])
        assertEquals(HorarioDia(10, 12), d.horario[DayOfWeek.SUNDAY])
        assertEquals(50, d.duracaoAula)
        assertEquals(2, d.maxSeguidas)
    }

    @Test
    fun valoresImpossiveisVoltamAoPadrao() {
        val d = DefinicoesEscola.deValores(
            minAulas = 0,
            minAvaliacoes = 99,
            mediaMinima = 7,
            horario = mapOf("1" to listOf(19, 9), "9" to listOf(9, 10)),
            duracaoAula = 7,
            maxSeguidas = 5,
        )
        assertEquals(DefinicoesEscola(), d)
    }

    @Test
    fun horarioDaEscolaMudaOsBlocos() {
        val horario = mapOf(DayOfWeek.SUNDAY to HorarioDia(10, 12))
        val domingo = LocalDate.of(2026, 12, 6)
        assertEquals(listOf(10, 11), HorarioEscola.horasDoDia(domingo, horario))
        assertTrue(HorarioEscola.horasDoDia(LocalDate.of(2026, 12, 7), horario).isEmpty())
        assertEquals(listOf(domingo, domingo.plusWeeks(1)), HorarioEscola.proximosDiasAbertos(LocalDate.of(2026, 12, 1), 2, horario))
        assertEquals(2, HorarioEscola.blocosPorSemana(horario))
        assertEquals(54, HorarioEscola.blocosPorSemana())
    }

    @Test
    fun regrasDaEscolaMudamOProntoParaExame() {
        val aula = Aula("1", "a", "i", 1, 60, Competencias.TODAS.associate { it.id to 3 })
        assertFalse(avaliarProntidao(listOf(aula)).pronto)
        val facil = DefinicoesEscola(minAulas = 1, minAvaliacoes = 1, mediaMinima = 3.0)
        assertTrue(avaliarProntidao(listOf(aula), facil).pronto)
    }

    @Test
    fun teoricasPorHoraContamCadaHora() {
        assertEquals(true, DefinicoesEscola.deValores(null, null, null, null, null, null, teoricasPorHora = true).teoricasPorHora)
        assertEquals(false, DefinicoesEscola.deValores(null, null, null, null, null, null, teoricasPorHora = "sim").teoricasPorHora)
        val teoricas = listOf(Teorica("t1", "i1", 0, 2, "A"), Teorica("t2", "i1", 0, 1, "B"))
        assertEquals(2, contarTeoricas(teoricas, porHora = false))
        assertEquals(3, contarTeoricas(teoricas, porHora = true))
    }
}
