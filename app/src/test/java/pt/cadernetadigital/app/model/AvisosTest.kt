package pt.cadernetadigital.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AvisosTest {

    private val hora = 3_600_000L
    private fun m(estado: EstadoMarcacao, inicio: Long = 10 * hora, expiraEm: Long? = null, exameId: String? = null) =
        Marcacao("a", "i", inicio, estado, "i", 0, exameId = exameId, expiraEm = expiraEm)

    @Test
    fun oInstrutorAvisaOAlunoDoQueTirouDaAgenda() {
        assertEquals(TipoAviso.PEDIDO_RECUSADO, Aviso.deSaida(listOf(m(EstadoMarcacao.PEDIDA)), "i", 0, peloAluno = false)?.tipo)
        assertEquals(TipoAviso.PROPOSTA_CANCELADA, Aviso.deSaida(listOf(m(EstadoMarcacao.PROPOSTA)), "i", 0, peloAluno = false)?.tipo)
        val aviso = Aviso.deSaida(listOf(m(EstadoMarcacao.MARCADA), m(EstadoMarcacao.MARCADA, 11 * hora)), "i", 5, peloAluno = false)
        assertEquals(TipoAviso.AULA_CANCELADA, aviso?.tipo)
        assertEquals(2, aviso?.quantas)
        assertEquals(10 * hora, aviso?.inicio)
    }

    @Test
    fun oAlunoSoAvisaQuandoRecusaUmaProposta() {
        assertEquals(TipoAviso.PROPOSTA_RECUSADA, Aviso.deSaida(listOf(m(EstadoMarcacao.PROPOSTA)), "a", 0, peloAluno = true)?.tipo)
        assertNull(Aviso.deSaida(listOf(m(EstadoMarcacao.PEDIDA)), "a", 0, peloAluno = true))
    }

    @Test
    fun examesERealizadasNaoTemAviso() {
        assertNull(Aviso.deSaida(listOf(m(EstadoMarcacao.MARCADA, exameId = "e")), "i", 0, peloAluno = false))
        assertNull(Aviso.deSaida(listOf(m(EstadoMarcacao.REALIZADA)), "i", 0, peloAluno = false))
        assertNull(Aviso.deSaida(emptyList(), "i", 0, peloAluno = false))
    }

    @Test
    fun respostasJuntamRecusasECaducadasPorOrdem() {
        val recusa = Aviso("x", TipoAviso.PROPOSTA_RECUSADA, "a", "i", 20 * hora, 1, "a", 0)
        val outro = Aviso("y", TipoAviso.AULA_CANCELADA, "a", "i", 30 * hora, 1, "i", 0)
        val passada = Aviso("z", TipoAviso.PROPOSTA_RECUSADA, "a", "i", hora, 1, "a", 0)
        val caducadas = listOf(m(EstadoMarcacao.PROPOSTA, 10 * hora, 5 * hora), m(EstadoMarcacao.PROPOSTA, 11 * hora, 5 * hora))
        val r = respostasAsPropostas(listOf(recusa, outro, passada), caducadas, agora = 6 * hora)
        assertEquals(listOf(10 * hora, 20 * hora), r.map { it.inicio })
        assertEquals(listOf(false, true), r.map { it.recusou })
        assertEquals(2, r.first().quantas)
        assertEquals(2, r.first().ids.size)
    }
}
