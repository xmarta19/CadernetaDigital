package pt.cadernetadigital.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RegistoRecusadoTest {

    private val minuto = 60_000L
    private val agora = 1_000 * minuto
    private fun aula(data: Long) = RegistoRecusado("x", data, Aula("x", "a", "i", data, 60, mapOf(1 to 4)))

    @Test
    fun soPrecisaDeHoraSeAindaNaoComecou() {
        assertTrue(aula(agora + 60 * minuto).precisaDeHora(agora))
        assertFalse(aula(agora - 60 * minuto).precisaDeHora(agora))
    }

    /** As regras aceitam até 10 minutos à frente: aí a hora da aula não se muda. */
    @Test
    fun dentroDaFolgaDoRelogioNaoPrecisaDeHora() {
        assertFalse(aula(agora + 10 * minuto).precisaDeHora(agora))
        assertTrue(aula(agora + 10 * minuto + 1).precisaDeHora(agora))
    }

    @Test
    fun presencasFicamComAHoraDaTeorica() {
        val r = RegistoRecusado.dePresencas("inst_1_${agora + 60 * minuto}", guardadoEm = agora)
        assertEquals(agora + 60 * minuto, r.inicio)
        assertFalse(r.precisaDeHora(agora))
    }
}
