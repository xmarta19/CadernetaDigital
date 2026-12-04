package pt.cadernetadigital.app.ui.ficha

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.cadernetadigital.app.model.Aula
import pt.cadernetadigital.app.model.DefinicoesEscola
import pt.cadernetadigital.app.model.Exame
import pt.cadernetadigital.app.model.Perfil
import pt.cadernetadigital.app.model.ResultadoExame
import pt.cadernetadigital.app.model.Utilizador
import pt.cadernetadigital.app.model.avaliarProntidao

class ConteudoFichaTest {

    private val agora = 1_800_000_000_000L
    private val dia = 86_400_000L
    private val aluno = Utilizador("a1", "Ana Ribeiro", Perfil.ALUNO, "i1")
    private val instrutor = Utilizador("i1", "Marta", Perfil.INSTRUTOR)

    private fun aula(diasAtras: Int, notas: Map<Int, Int>, obs: String = "", instrutorId: String = "i1") =
        Aula("x$diasAtras", "a1", instrutorId, agora - diasAtras * dia, 60, notas, obs)

    /** Regras pequenas para os testes: 2 aulas, 1 avaliação, média 4. */
    private val regras = DefinicoesEscola(minAulas = 2, minAvaliacoes = 1)

    @Test
    fun frasePeloQueFalta() {
        val p = avaliarProntidao(listOf(aula(1, mapOf(6 to 3))))
        assertEquals("Faltam 29 aulas e 12 competências para o exame", frasePronto(p))
        val umaAula = avaliarProntidao(listOf(aula(1, (1..12).associateWith { 5 })), regras)
        assertEquals("Falta 1 aula para o exame", frasePronto(umaAula))
        val pronto = avaliarProntidao(listOf(aula(2, (1..12).associateWith { 5 }), aula(1, (1..12).associateWith { 5 })), regras)
        assertEquals("Pronto para exame", frasePronto(pronto))
    }

    @Test
    fun fichaDoAlunoMostraOQueTreinarSemDadosPessoais() {
        val aulas = listOf(aula(3, mapOf(6 to 2, 11 to 3)), aula(1, mapOf(6 to 3, 11 to 5), "Rotundas melhor"))
        val blocos = conteudoFichaAluno(aluno, "Escola Avenida", aulas, avaliarProntidao(aulas, regras), agora)
        assertTrue(blocos.first() is Bloco.Cabecalho)
        assertEquals("Escola Avenida", (blocos.first() as Bloco.Cabecalho).contexto)
        assertTrue(Bloco.Campo("Rotundas", "a treinar   ", "2,5") in blocos)
        assertTrue(Bloco.Campo("Marcha-atrás", "4,0") in blocos)
        assertTrue(Bloco.Campo("Estacionamento", "sem notas") in blocos)
        assertEquals(12, blocos.count { it is Bloco.Campo })
        assertFalse(blocos.any { it.toString().contains("@") })
    }

    @Test
    fun registoDeAulasUmaLinhaPorMes() {
        val aulas = listOf(aula(1, mapOf(6 to 3)), aula(1, mapOf(6 to 3)).copy(id = "y", numeroAulas = 2), aula(40, mapOf(6 to 3)))
        val meses = registoPorMes(aulas)
        assertEquals(2, meses.size)
        assertEquals("1 aula", meses[0].total)
        assertTrue(meses[1].dias.endsWith("(3)"))
        assertEquals("3 aulas", meses[1].total)
        val blocos = conteudoFichaAluno(aluno, "", aulas, avaliarProntidao(aulas), agora)
        assertTrue(Bloco.Seccao("Registo de aulas") in blocos)
        assertTrue(blocos.last() is Bloco.Mes)
    }

    @Test
    fun aulasAteFicarPronto() {
        val tudo5 = (1..12).associateWith { 5 }
        val aulas = listOf(aula(5, mapOf(6 to 2)), aula(4, tudo5), aula(3, tudo5), aula(2, tudo5))
        assertEquals(3, aulasAtePronto(aulas, regras))
        assertNull(aulasAtePronto(aulas.take(1), regras))
    }

    @Test
    fun fichaDoInstrutorSoTemTotais() {
        val tudo5 = (1..12).associateWith { 5 }
        val ana = listOf(aula(40, mapOf(6 to 2, 11 to 3)), aula(10, tudo5), aula(5, tudo5, instrutorId = "outro"))
        val alunos = listOf(AlunoNaFicha("Ana Ribeiro", ana, avaliarProntidao(ana, regras)))
        val blocos = conteudoFichaInstrutor(instrutor, "marta@escola.pt", "Escola Avenida", alunos, regras, agora)

        val numeros = blocos.filterIsInstance<Bloco.Numeros>().single().itens
        assertEquals("1" to "aluno", numeros[0])
        assertEquals("2" to "aulas práticas dadas", numeros[1])
        assertEquals("1" to "prontos para exame", numeros[2])
        assertTrue(Bloco.Campo("Nota média no início", "4,6") in blocos)
        assertTrue(Bloco.Campo("Rotundas", "+3,0") in blocos)
        assertTrue((blocos.first() as Bloco.Cabecalho).contexto.endsWith("marta@escola.pt"))
        assertFalse(blocos.any { it.toString().contains("Ana Ribeiro") })
    }

    @Test
    fun aulasPorMesMostraOAnoInteiro() {
        val meses = aulasPorMes(listOf(aula(0, mapOf(6 to 3)), aula(35, mapOf(6 to 3))), agora)
        assertEquals(12, meses.size)
        assertEquals(2, meses.sumOf { it.second })
        assertEquals(1, meses.last().second)
    }

    private fun exame(id: String, diasAtras: Int, resultado: ResultadoExame?, alunoId: String = "a1") =
        Exame(id, alunoId, "i1", agora - diasAtras * dia, 2, resultado)

    @Test
    fun fichaDoAlunoComExames() {
        val exames = listOf(exame("e1", 20, ResultadoExame.REPROVADO), exame("e2", 5, ResultadoExame.APROVADO))
        val blocos = conteudoFichaAluno(aluno, "", emptyList(), avaliarProntidao(emptyList()), agora, exames)
        assertEquals("Aprovado no exame prático", (blocos[1] as Bloco.Destaque).titulo)
        val campos = blocos.filterIsInstance<Bloco.Campo>()
        assertTrue(campos.any { it.etiqueta.startsWith("1.ª tentativa") && it.fim == "reprovado" })
        assertTrue(campos.any { it.etiqueta.startsWith("2.ª tentativa") && it.valor == "aprovado" })

        val marcado = conteudoFichaAluno(aluno, "", emptyList(), avaliarProntidao(emptyList()), agora, listOf(exame("e3", -2, null)))
        assertTrue(marcado.filterIsInstance<Bloco.Campo>().any { it.valor == "marcado" })
    }

    @Test
    fun fichaDoInstrutorContaExames() {
        val exames = listOf(
            exame("e1", 30, ResultadoExame.REPROVADO),
            exame("e2", 10, ResultadoExame.APROVADO),
            exame("e3", 8, ResultadoExame.APROVADO, alunoId = "a2"),
            exame("e4", -3, null, alunoId = "a3"),
        )
        val blocos = conteudoFichaInstrutor(instrutor, null, "", emptyList(), regras, agora, exames)
        assertTrue(Bloco.Campo("Alunos aprovados", "2") in blocos)
        assertTrue(Bloco.Campo("Exames reprovados", "1") in blocos)
        assertTrue(Bloco.Campo("Aprovados à primeira", "1 de 2") in blocos)
    }
}
