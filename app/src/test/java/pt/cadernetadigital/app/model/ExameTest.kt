package pt.cadernetadigital.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ExameTest {

    private fun bloco(hora: Int) = HorarioEscola.inicioDoBloco(LocalDate.of(2027, 1, 7), hora)
    private val meiaHora = 30 * 60_000L
    private val codigo = Exame("c", "diogo", null, bloco(10) + meiaHora, 1, tipo = TipoExame.CODIGO)
    private fun naHora(e: Exame, hora: Int, quantas: Int) = codigoNaHora(listOf(e), "diogo", bloco(hora), quantas)

    @Test
    fun codigoAsHorasDaAula() {
        assertEquals(codigo, naHora(codigo, 10, 1))
        assertEquals(codigo, naHora(codigo, 11, 1))
        assertEquals(codigo, naHora(codigo, 9, 2))
        assertNull(naHora(codigo, 9, 1))
        assertNull(naHora(codigo, 12, 1))
    }

    @Test
    fun soContaOCodigoPorFazerDoProprioAluno() {
        assertNull(naHora(codigo.copy(alunoId = "ines"), 10, 1))
        assertNull(naHora(codigo.copy(resultado = ResultadoExame.APROVADO), 10, 1))
        assertNull(naHora(codigo.copy(tipo = TipoExame.PRATICO), 10, 1))
    }
}
