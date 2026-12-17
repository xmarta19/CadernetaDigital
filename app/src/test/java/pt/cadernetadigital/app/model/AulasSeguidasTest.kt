package pt.cadernetadigital.app.model

import org.junit.Assert.assertEquals
import org.junit.Test

class AulasSeguidasTest {

    private val hora = 3_600_000L
    private fun m(inicio: Long, aluno: String = "a", estado: EstadoMarcacao = EstadoMarcacao.MARCADA) =
        Marcacao(aluno, "i", inicio, estado, "i", 0)

    @Test
    fun grupoJuntaBlocosSeguidosDoMesmoAluno() {
        val todas = listOf(m(9 * hora), m(10 * hora), m(11 * hora), m(12 * hora, aluno = "b"), m(14 * hora))
        assertEquals(listOf(9L, 10L, 11L).map { it * hora }, grupoSeguido(todas[1], todas).map { it.inicio })
        assertEquals(listOf(14 * hora), grupoSeguido(todas[4], todas).map { it.inicio })
    }

    /** As regras do Firestore só aceitam registos e avisos de até 3 aulas. */
    @Test
    fun maisDeTresSeguidasDividemSe() {
        val todas = (9..13).map { m(it * hora) }
        assertEquals(listOf(9L, 10L, 11L).map { it * hora }, grupoSeguido(todas[2], todas).map { it.inicio })
        assertEquals(listOf(12L, 13L).map { it * hora }, grupoSeguido(todas[3], todas).map { it.inicio })
    }

    @Test
    fun pedidoEMarcacaoNaoSeJuntam() {
        val todas = listOf(m(9 * hora), m(10 * hora, estado = EstadoMarcacao.PEDIDA))
        assertEquals(1, grupoSeguido(todas[0], todas).size)
    }

    @Test
    fun exameNaoSeJuntaComAulas() {
        val todas = listOf(m(9 * hora), m(10 * hora).copy(exameId = "e"), m(11 * hora).copy(exameId = "e"))
        assertEquals(1, grupoSeguido(todas[0], todas).size)
        assertEquals(2, grupoSeguido(todas[2], todas).size)
    }

    @Test
    fun aulasSeguidasContamTodasParaOExame() {
        val dupla = Aula("x", "a", "i", 1, 120, mapOf(1 to 4), numeroAulas = 2)
        val simples = Aula("y", "a", "i", 2, 60, mapOf(1 to 4))
        assertEquals(3, avaliarProntidao(listOf(dupla, simples)).aulasFeitas)
        assertEquals(2, novoResumo(null, dupla, listOf(dupla)).aulas)
        assertEquals(2, somarEstatisticas(null, dupla).aulas)
    }
}
