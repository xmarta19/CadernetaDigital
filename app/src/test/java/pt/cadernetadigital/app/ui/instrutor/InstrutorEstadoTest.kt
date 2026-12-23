package pt.cadernetadigital.app.ui.instrutor

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.cadernetadigital.app.model.Aula
import pt.cadernetadigital.app.model.EstadoMarcacao
import pt.cadernetadigital.app.model.Marcacao
import pt.cadernetadigital.app.model.RegistoRecusado

class InstrutorEstadoTest {

    private val hora = 3_600_000L
    private val marcacoes = (9..11).map { Marcacao("a", "i", it * hora, EstadoMarcacao.MARCADA, "i", 0) }

    /** Senão registava-se outra vez e, ao enviar a recusada, a aula contava duas vezes. */
    @Test
    fun aulaRecusadaNaoSeRegistaOutraVez() {
        val aula = Aula("x", "a", "i", 9 * hora, 120, mapOf(1 to 4), marcacaoId = marcacoes[0].id, numeroAulas = 2)
        val estado = InstrutorEstado(marcacoes = marcacoes, recusados = listOf(RegistoRecusado("x", aula.data, aula)))
        assertTrue(estado.registada(marcacoes[0]))
        assertTrue(estado.recusada(marcacoes[1]))
        assertFalse(estado.registada(marcacoes[2]))
        assertFalse(estado.copy(recusados = emptyList()).registada(marcacoes[0]))
    }
}
