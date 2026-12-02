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
            duracoes = listOf(90L, 50L, 60L, 60L),
        )
        assertEquals(20, d.minAulas)
        assertEquals(3, d.minAvaliacoes)
        assertEquals(3.5, d.mediaMinima, 0.0)
        assertEquals(HorarioDia(8, 20), d.horario[DayOfWeek.MONDAY])
        assertEquals(HorarioDia(10, 12), d.horario[DayOfWeek.SUNDAY])
        // 50 não é de 15 em 15, e o 60 repetido só conta uma vez
        assertEquals(listOf(60, 90), d.duracoes)
    }

    @Test
    fun valoresImpossiveisVoltamAoPadrao() {
        val d = DefinicoesEscola.deValores(
            minAulas = 0,
            minAvaliacoes = 99,
            mediaMinima = 7,
            horario = mapOf("1" to listOf(19, 9), "9" to listOf(9, 10)),
            duracoes = listOf(5),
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
}
