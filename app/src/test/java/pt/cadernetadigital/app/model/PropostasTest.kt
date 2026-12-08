package pt.cadernetadigital.app.model

import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PropostasTest {

    private val hora = 3_600_000L
    private fun proposta(inicio: Long, expiraEm: Long) =
        Marcacao("a", "i", inicio, EstadoMarcacao.PROPOSTA, "i", 0, expiraEm = expiraEm)

    @Test
    fun prazoNuncaPassaDoInicioDaAula() {
        assertEquals(24 * hora, Marcacao.expiraEm(agora = 0, inicio = 100 * hora, prazoHoras = 24))
        assertEquals(5 * hora, Marcacao.expiraEm(agora = 0, inicio = 5 * hora, prazoHoras = 24))
    }

    @Test
    fun propostaCaducaNoPrazo() {
        val p = proposta(inicio = 48 * hora, expiraEm = 24 * hora)
        assertFalse(p.caducou(agora = 24 * hora - 1))
        assertTrue(p.caducou(agora = 24 * hora))
    }

    @Test
    fun soAsPropostasCaducam() {
        val marcada = Marcacao("a", "i", hora, EstadoMarcacao.MARCADA, "i", 0)
        val pedida = Marcacao("a", "i", hora, EstadoMarcacao.PEDIDA, "a", 0)
        assertFalse(marcada.caducou(agora = 100 * hora))
        assertFalse(pedida.caducou(agora = 100 * hora))
    }

    @Test
    fun propostasSeguidasFicamJuntas() {
        val todas = listOf(proposta(9 * hora, 5 * hora), proposta(10 * hora, 5 * hora), Marcacao("a", "i", 11 * hora, EstadoMarcacao.MARCADA, "i", 0))
        assertEquals(2, grupoSeguido(todas[0], todas).size)
    }

    @Test
    fun propostasFeitasEmAlturasDiferentesNaoSeJuntam() {
        val todas = listOf(proposta(9 * hora, 5 * hora), proposta(10 * hora, 6 * hora))
        assertEquals(1, grupoSeguido(todas[0], todas).size)
    }

    @Test
    fun aListaVoltaASairQuandoAPropostaCaduca() = runBlocking {
        val agora = System.currentTimeMillis()
        val p = proposta(inicio = agora + 10 * hora, expiraEm = agora + 500)
        val marcada = Marcacao("a", "i", agora + 11 * hora, EstadoMarcacao.MARCADA, "i", 0)
        val saidas = flowOf(listOf(p, marcada)).semPropostasCaducadas().take(2).toList()
        assertEquals(listOf(listOf(p, marcada), listOf(marcada)), saidas)
    }

    @Test
    fun prazoDaEscolaFicaEntre1HoraE7Dias() {
        assertEquals(48, DefinicoesEscola.deValores(null, null, null, null, null, null, prazoProposta = 48).prazoProposta)
        assertEquals(PRAZO_PROPOSTA, DefinicoesEscola.deValores(null, null, null, null, null, null, prazoProposta = 0).prazoProposta)
        assertEquals(PRAZO_PROPOSTA, DefinicoesEscola.deValores(null, null, null, null, null, null, prazoProposta = 500).prazoProposta)
    }
}
