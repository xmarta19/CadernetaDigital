package pt.cadernetadigital.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import pt.cadernetadigital.app.model.HorarioEscola
import java.time.LocalDateTime

class TextoAtualizadoTest {

    private fun ms(texto: String) = LocalDateTime.parse(texto).atZone(HorarioEscola.ZONA).toInstant().toEpochMilli()

    @Test
    fun hojeMostraSoAHora() =
        assertEquals("Atualizado às 09:05", textoAtualizado(ms("2026-12-16T09:05"), ms("2026-12-16T18:00")))

    @Test
    fun noutroDiaMostraTambemAData() =
        assertEquals("Atualizado a 15 dez, 23:59", textoAtualizado(ms("2026-12-15T23:59"), ms("2026-12-16T00:01")))
}
