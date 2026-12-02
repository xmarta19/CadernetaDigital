package pt.cadernetadigital.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ResumosTreinoTest {

    private val todas = Competencias.TODAS.map { it.id }
    private val rotundas = 6
    private val viaRapida = 12

    private fun aula(dia: Int, notas: Map<Int, Int>, id: String = "aula-$dia") = Aula(
        id = id,
        alunoId = "ana",
        instrutorId = "rui",
        data = dia * 86_400_000L,
        duracaoMin = 60,
        avaliacoes = notas,
    )

    // Estatísticas do instrutor

    @Test
    fun estatisticas_primeiraAula_comecaDoZero() {
        val e = somarEstatisticas(null, aula(1, mapOf(rotundas to 3, 2 to 5)))

        assertEquals("rui", e.instrutorId)
        assertEquals(1, e.aulas)
        assertEquals(3L, e.soma["6"])
        assertEquals(1L, e.contagem["6"])
        assertEquals(5L, e.soma["2"])
        assertEquals("aula-1", e.ultimaAulaId)
    }

    @Test
    fun estatisticas_somamAsNotasDasAulas() {
        val e1 = somarEstatisticas(null, aula(1, mapOf(rotundas to 3)))
        val e2 = somarEstatisticas(e1, aula(2, mapOf(rotundas to 4, viaRapida to 2)))

        assertEquals(2, e2.aulas)
        assertEquals(7L, e2.soma["6"])
        assertEquals(2L, e2.contagem["6"])
        assertEquals(3.5, e2.media(rotundas)!!, 0.0001)
        assertEquals(2.0, e2.media(viaRapida)!!, 0.0001)
        assertNull(e2.media(1))
    }

    @Test
    fun estatisticas_notasInvalidasNaoContam() {
        val e = somarEstatisticas(null, aula(1, mapOf(rotundas to 9, 2 to 0, 3 to 4)))

        assertNull(e.soma["6"])
        assertNull(e.soma["2"])
        assertEquals(4L, e.soma["3"])
        assertEquals(1, e.aulas)
    }

    // Resumo do aluno

    @Test
    fun resumo_contaAulasEGuardaAUltima() {
        val a1 = aula(1, mapOf(rotundas to 3))
        val r1 = novoResumo(null, a1, listOf(a1))
        val a2 = aula(5, mapOf(rotundas to 4))
        val r2 = novoResumo(r1, a2, listOf(a1, a2))

        assertEquals(2, r2.aulas)
        assertEquals(5 * 86_400_000L, r2.ultimaAula)
        assertEquals("aula-5", r2.ultimaAulaId)
        assertFalse(r2.pronto)
    }

    @Test
    fun resumo_aulaAntigaRegistadaTarde_naoRecuaAUltimaAula() {
        val recente = aula(10, mapOf(rotundas to 3))
        val r1 = novoResumo(null, recente, listOf(recente))
        val antiga = aula(2, mapOf(rotundas to 4))
        val r2 = novoResumo(r1, antiga, listOf(recente, antiga))

        assertEquals(10 * 86_400_000L, r2.ultimaAula)
    }

    @Test
    fun resumo_alunoPronto() {
        val aulas = (1..30).map { aula(it, todas.associateWith { 4 }) }
        val r = novoResumo(null, aulas.last(), aulas)

        assertTrue(r.pronto)
        assertEquals(12, r.competenciasProntas)
    }

    // Competências a treinar

    @Test
    fun treino_semAulas_sugereAsPrimeirasNaoAvaliadas() {
        val itens = competenciasATreinar(avaliarProntidao(emptyList()))

        assertEquals(3, itens.size)
        assertTrue(itens.all { it.emFalta && it.motivo == "Ainda não avaliada" })
    }

    @Test
    fun treino_ordem_poucasVezes_depoisMediaMaisBaixa() {
        // Todas avaliadas com 4, exceto: Rotundas com média 3, Estacionamento com 2, Via rápida só 1 vez
        val base = (1..3).map { d ->
            aula(d, todas.associateWith { 4 } + (rotundas to 3) + (10 to 2) - viaRapida)
        } + aula(4, mapOf(viaRapida to 5))
        val itens = competenciasATreinar(avaliarProntidao(base))

        assertEquals(listOf("Condução em via rápida", "Estacionamento", "Rotundas"), itens.map { it.competencia.nome })
        assertEquals("1 vez", itens[0].valor)
        assertEquals("2,0", itens[1].valor)
        assertEquals("3,0", itens[2].valor)
    }

    @Test
    fun treino_tudoCumprido_mostraAsMaisPertoDoLimite() {
        val aulas = (1..3).map { aula(it, todas.associateWith { 5 } + (rotundas to 4)) }
        val itens = competenciasATreinar(avaliarProntidao(aulas, minAulas = 3))

        assertEquals("Rotundas", itens.first().competencia.nome)
        assertFalse(itens.first().emFalta)
        assertEquals("Perto do limite", itens.first().motivo)
    }

    @Test
    fun mediaGeral_ignoraAsNaoAvaliadas() {
        val p = avaliarProntidao(listOf(aula(1, mapOf(1 to 4, 2 to 5))))

        assertEquals(4.5, mediaGeral(p)!!, 0.0001)
        assertNull(mediaGeral(avaliarProntidao(emptyList())))
    }

    // Validação do registo

    @Test
    fun validarAula_casos() {
        assertEquals("Escolhe a duração da aula.", validarAula(null, mapOf(1 to 4)))
        assertEquals("A duração tem de ser entre 15 min e 4 h, de 15 em 15 minutos.", validarAula(20, mapOf(1 to 4)))
        assertEquals("A duração tem de ser entre 15 min e 4 h, de 15 em 15 minutos.", validarAula(255, mapOf(1 to 4)))
        assertNull(validarAula(75, mapOf(1 to 4)))
        assertEquals("Avalia pelo menos uma competência: toca numa nota de 1 a 5.", validarAula(60, emptyMap()))
        assertEquals("Há uma competência que não existe.", validarAula(60, mapOf(13 to 4)))
        assertEquals("As notas vão de 1 a 5.", validarAula(60, mapOf(1 to 6)))
        assertNull(validarAula(90, mapOf(rotundas to 3, viaRapida to 5)))
    }
}
