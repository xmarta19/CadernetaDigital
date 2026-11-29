package pt.cadernetadigital.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamReadinessTest {

    private val todas = Competencias.TODAS.map { it.id }
    private val rotundas = 6

    /** Cria uma aula no dia [dia] com as notas dadas. */
    private fun aula(dia: Int, notas: Map<Int, Int> = emptyMap()) = Aula(
        id = "aula-$dia",
        alunoId = "aluno",
        instrutorId = "instrutor",
        data = dia * 86_400_000L,
        duracaoMin = 60,
        avaliacoes = notas,
    )

    /** [n] aulas seguidas em que todas as competências têm a nota [nota]. */
    private fun aulasCompletas(n: Int, nota: Int = 4, primeiroDia: Int = 1) =
        (0 until n).map { aula(primeiroDia + it, todas.associateWith { nota }) }

    @Test
    fun semAulas_naoEstaPronto_eFaltaTudo() {
        val r = avaliarProntidao(emptyList())

        assertFalse(r.pronto)
        assertEquals(30, r.aulasEmFalta)
        assertEquals("Faltam 30 aulas", r.faltas.first())
        assertEquals(1 + 12, r.faltas.size)
        assertTrue(r.faltas.contains("Rotundas: ainda não avaliada"))
        assertNull(r.competencias.first { it.competencia.id == rotundas }.media)
    }

    @Test
    fun tudoCumprido_estaPronto() {
        val r = avaliarProntidao(aulasCompletas(30))

        assertTrue(r.pronto)
        assertTrue(r.faltas.isEmpty())
        assertEquals(12, r.competenciasProntas)
    }

    @Test
    fun faltaUmaAula_usaSingular() {
        val r = avaliarProntidao(aulasCompletas(29))

        assertFalse(r.pronto)
        assertEquals(listOf("Falta 1 aula"), r.faltas)
    }

    @Test
    fun competenciaAvaliadaSoUmaVez_naoChega() {
        val aulas = aulasCompletas(30).map { a ->
            if (a.data == 1 * 86_400_000L) a else a.copy(avaliacoes = a.avaliacoes - rotundas)
        }
        val r = avaliarProntidao(aulas)

        assertFalse(r.pronto)
        assertEquals(listOf("Rotundas: avaliada 1 vez (mínimo 2)"), r.faltas)
    }

    @Test
    fun mediaAbaixoDe4_mostraMediaComVirgula() {
        // Rotundas: 3, 3, 4 nas 3 últimas aulas -> média 3,3
        val aulas = aulasCompletas(27) + listOf(
            aula(28, todas.associateWith { 4 } + (rotundas to 3)),
            aula(29, todas.associateWith { 4 } + (rotundas to 3)),
            aula(30, todas.associateWith { 4 }),
        )
        val r = avaliarProntidao(aulas)

        assertFalse(r.pronto)
        assertEquals(listOf("Rotundas: média 3,3"), r.faltas)
    }

    @Test
    fun mediaExatamente4_cumpre() {
        // 5, 4, 3 -> média 4,0 exata
        val aulas = aulasCompletas(27) + listOf(
            aula(28, todas.associateWith { 4 } + (rotundas to 5)),
            aula(29, todas.associateWith { 4 }),
            aula(30, todas.associateWith { 4 } + (rotundas to 3)),
        )
        val r = avaliarProntidao(aulas)

        assertTrue(r.pronto)
        assertEquals(4.0, r.competencias.first { it.competencia.id == rotundas }.media!!, 0.0001)
    }

    @Test
    fun soContamAs3UltimasAvaliacoes() {
        // Começou mal (notas 1) mas as 3 últimas são 4 -> cumpre
        val melhorou = aulasCompletas(27, nota = 1) + aulasCompletas(3, nota = 4, primeiroDia = 28)
        assertTrue(avaliarProntidao(melhorou).pronto)

        // Começou bem (notas 5) mas as 3 últimas são 3 -> não cumpre
        val piorou = aulasCompletas(27, nota = 5) + aulasCompletas(3, nota = 3, primeiroDia = 28)
        val r = avaliarProntidao(piorou)
        assertFalse(r.pronto)
        assertEquals(12, r.faltas.size)
        assertTrue(r.faltas.contains("Rotundas: média 3,0"))
    }

    @Test
    fun aulasForaDeOrdem_saoOrdenadasPelaData() {
        // As aulas com nota 3 são as mais antigas, mesmo vindo no fim da lista
        val recentes = aulasCompletas(27, nota = 4, primeiroDia = 4)
        val antigas = aulasCompletas(3, nota = 3, primeiroDia = 1)
        val r = avaliarProntidao(recentes + antigas)

        assertTrue(r.pronto)
    }

    @Test
    fun minimoDeAulasPersonalizado() {
        val r = avaliarProntidao(aulasCompletas(5), minAulas = 5)

        assertTrue(r.pronto)
        assertEquals(0, r.aulasEmFalta)
    }

    @Test
    fun aulasSemAvaliacoes_contamComoAulas() {
        val aulas = aulasCompletas(3) + (4..30).map { aula(it) }
        val r = avaliarProntidao(aulas)

        assertEquals(30, r.aulasFeitas)
        assertTrue(r.pronto)
    }

    @Test
    fun notasForaDe1a5_saoIgnoradas() {
        val aulas = aulasCompletas(30) + aula(31, mapOf(rotundas to 0)) + aula(32, mapOf(rotundas to 9))
        val estado = avaliarProntidao(aulas).competencias.first { it.competencia.id == rotundas }

        assertEquals(30, estado.avaliacoes)
        assertEquals(4.0, estado.media!!, 0.0001)
    }

    @Test
    fun formatarMedia_arredondaAUmaCasaComVirgula() {
        assertEquals("3,3", formatarMedia(10.0 / 3))
        assertEquals("3,7", formatarMedia(11.0 / 3))
        assertEquals("4,0", formatarMedia(4.0))
        assertEquals("4,5", formatarMedia(4.5))
    }
}
