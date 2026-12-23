package pt.cadernetadigital.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import pt.cadernetadigital.app.model.HorarioEscola
import java.time.LocalDate

class HorarioDasAulasTest {

    private fun bloco(hora: Int) = HorarioEscola.inicioDoBloco(LocalDate.of(2026, 12, 24), hora)

    @Test
    fun umaAulaMostraSoAHora() = assertEquals("Qui, 24 dez, 10:00", horarioDasAulas(bloco(10), 1))

    @Test
    fun aulasSeguidasMostramInicioFimEQuantas() {
        assertEquals("Qui, 24 dez, 10:00 - 13:00, 3 aulas seguidas", horarioDasAulas(bloco(10), 3))
        assertEquals("Qui, 24 dez, 22:00 - 00:00, 2 aulas seguidas", horarioDasAulas(bloco(22), 2))
    }
}
