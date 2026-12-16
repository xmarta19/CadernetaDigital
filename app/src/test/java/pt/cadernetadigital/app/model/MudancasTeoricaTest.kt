package pt.cadernetadigital.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MudancasTeoricaTest {

    private fun mudancas(adicionar: Set<String> = emptySet(), remover: Set<String> = emptySet(), sumario: String? = null) =
        MudancasTeorica(adicionar, remover, sumario)

    @Test
    fun juntaSemApagarOQueOutraPessoaMarcou() {
        val m = mudancas(adicionar = setOf("ana", "rui"), remover = setOf("eva"))
        assertEquals(listOf("tomas", "rui", "ana"), m.aplicarA(listOf("eva", "tomas", "rui")))
    }

    @Test
    fun enviarDuasVezesDaOMesmo() {
        val m = mudancas(adicionar = setOf("ana"), remover = setOf("eva"))
        val uma = m.aplicarA(listOf("eva"))
        assertEquals(uma, m.aplicarA(uma))
    }

    @Test
    fun valeAUltimaEscolhaAoGuardarOutraVez() {
        val primeira = mudancas(adicionar = setOf("ana", "rui"), remover = setOf("eva"), sumario = "Rotundas")
        val junta = mudancas(adicionar = setOf("eva"), remover = setOf("ana")).depoisDe(primeira)
        assertEquals(mudancas(setOf("rui", "eva"), setOf("ana"), "Rotundas"), junta)
    }

    @Test
    fun semMudancasNaoHaNadaAEnviar() {
        assertTrue(mudancas().vazias)
        // Apagar o sumário é uma mudança.
        assertFalse(mudancas(sumario = "").vazias)
    }
}
