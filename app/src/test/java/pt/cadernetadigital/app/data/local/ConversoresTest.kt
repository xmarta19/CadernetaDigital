package pt.cadernetadigital.app.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.cadernetadigital.app.model.Aula

class ConversoresTest {

    @Test
    fun avaliacoes_idaEVolta() {
        val notas = mapOf(6 to 3, 1 to 4, 12 to 5)
        val texto = avaliacoesParaTexto(notas)

        assertEquals("1=4,6=3,12=5", texto)
        assertEquals(notas, textoParaAvaliacoes(texto))
    }

    @Test
    fun avaliacoes_vazio() {
        assertEquals("", avaliacoesParaTexto(emptyMap()))
        assertEquals(emptyMap<Int, Int>(), textoParaAvaliacoes(""))
    }

    @Test
    fun avaliacoes_partesMalFormadasSaoIgnoradas() {
        assertEquals(mapOf(1 to 4, 3 to 2), textoParaAvaliacoes("1=4,x=2,5,3=2,7="))
    }

    @Test
    fun entidade_guardaOEstadoPendente() {
        val aula = Aula("id1", "ana", "rui", 1000L, 60, mapOf(6 to 3), "obs", 2000L)

        val pendente = AulaEntity.deModelo(aula, AulaEntity.PENDENTE).paraModelo()
        assertTrue(pendente.pendente)
        assertEquals(aula, pendente.copy(pendente = false))

        assertFalse(AulaEntity.deModelo(aula, AulaEntity.SINCRONIZADA).paraModelo().pendente)
        assertFalse(AulaEntity.deModelo(aula, AulaEntity.RECUSADA).paraModelo().pendente)
    }
}
