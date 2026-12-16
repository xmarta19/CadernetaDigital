package pt.cadernetadigital.app.ui.ficha

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.cadernetadigital.app.model.Aula
import pt.cadernetadigital.app.model.DefinicoesEscola
import pt.cadernetadigital.app.model.Exame
import pt.cadernetadigital.app.model.Perfil
import pt.cadernetadigital.app.model.ResultadoExame
import pt.cadernetadigital.app.model.Teorica
import pt.cadernetadigital.app.model.TipoExame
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
    fun semRedeAFichaDizDeQuandoSaoOsDados() {
        fun data(dadosDe: Long?) =
            (conteudoFichaInstrutor(instrutor, emptyList(), agora, dadosDe = dadosDe).first() as Bloco.Cabecalho).data
        assertEquals("15 jan 2027", data(null))
        assertEquals("15 jan 2027", data(agora))
        assertEquals("Dados de 13 jan 2027", data(agora - 2 * dia))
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
    fun fichaDoInstrutorSoTemTotais() {
        val tudo5 = (1..12).associateWith { 5 }
        val ana = listOf(aula(40, mapOf(6 to 2, 11 to 3)), aula(10, tudo5), aula(5, tudo5, instrutorId = "outro"))
        val blocos = conteudoFichaInstrutor(instrutor, listOf(AlunoNaFicha("a1", ana)), agora)

        val numeros = blocos.filterIsInstance<Bloco.Numeros>().single().itens
        assertEquals(listOf("1" to "aluno", "2" to "aulas práticas dadas", "0" to "aulas teóricas dadas"), numeros)
        assertTrue((blocos.first() as Bloco.Cabecalho).contexto.startsWith("desde "))
        assertFalse(blocos.any { it.toString().contains("@") })
        assertFalse(blocos.any { it.toString().contains("a1") })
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
        assertTrue(campos.any { it.etiqueta.startsWith("Prático, 1.ª tentativa") && it.fim == "reprovado" })
        assertTrue(campos.any { it.etiqueta.startsWith("Prático, 2.ª tentativa") && it.valor == "aprovado" })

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
        val aulas = listOf(aula(40, mapOf(6 to 3)), aula(35, mapOf(6 to 3)), aula(20, mapOf(6 to 3)))
        val blocos = conteudoFichaInstrutor(instrutor, listOf(AlunoNaFicha("a1", aulas)), agora, exames)
        assertTrue(Bloco.Seccao("Exame prático") in blocos)
        assertTrue(Bloco.Campo("Alunos aprovados", "2") in blocos)
        assertTrue(Bloco.Campo("Exames reprovados", "1") in blocos)
        assertTrue(Bloco.Campo("Aprovados à primeira", "1 de 2") in blocos)
        // A Ana teve 2 aulas antes do primeiro exame (há 30 dias).
        assertTrue(Bloco.Campo("Aulas até ao primeiro exame, em média", "2") in blocos)
        assertFalse(Bloco.Seccao("Exame de código") in blocos)
    }

    @Test
    fun fichaDoAlunoComCodigoETeoricas() {
        val codigo = Exame("c1", "a1", null, agora - 30 * dia, 1, ResultadoExame.APROVADO, TipoExame.CODIGO, erradas = 2)
        val blocos = conteudoFichaAluno(aluno, "", emptyList(), avaliarProntidao(emptyList()), agora, listOf(codigo), teoricas = 12, minTeoricas = 28)
        assertTrue((blocos[2] as Bloco.Numeros).itens.contains("12 de 28" to "aulas teóricas"))
        assertTrue(blocos.filterIsInstance<Bloco.Campo>().any { it.etiqueta.startsWith("Código, 1.ª tentativa") && it.valor == "aprovado, 2 erradas" })
        // O código aprovado não conta como aprovação no prático.
        assertFalse((blocos[1] as Bloco.Destaque).titulo.startsWith("Aprovado"))
    }

    @Test
    fun fichaDoInstrutorContaTeoricasDadas() {
        val teoricas = listOf(
            Teorica("t1", "i1", agora - 2 * dia, 1, "Tema 1", presencas = listOf("a1")),
            Teorica("t2", "i1", agora + 2 * dia, 1, "Tema 2"),
            Teorica("t3", "outro", agora - dia, 1, "Tema 3", presencas = listOf("a1")),
            // Sem alunos e a decorrer: não contam.
            Teorica("t4", "i1", agora - 3 * dia, 1, "Tema 4"),
            Teorica("t5", "i1", agora - 60_000, 1, "Tema 5", presencas = listOf("a1")),
        )
        val blocos = conteudoFichaInstrutor(instrutor, emptyList(), agora, teoricas = teoricas)
        assertTrue((blocos[1] as Bloco.Numeros).itens.contains("1" to "aulas teóricas dadas"))
        assertEquals(1, (blocos.last() as Bloco.Barras).itens.sumOf { it.second })
        val porHora = conteudoFichaInstrutor(instrutor, emptyList(), agora, teoricas = teoricas.map { it.copy(blocos = 2) }, teoricasPorHora = true)
        assertTrue((porHora[1] as Bloco.Numeros).itens.contains("2" to "aulas teóricas dadas"))
    }

    @Test
    fun fichaDoInstrutorContaCodigoDeQuemFoiAsTeoricas() {
        val teoricas = listOf(
            Teorica("t1", "i1", agora - 60 * dia, 1, "Tema 1", presencas = listOf("a1", "a2")),
            Teorica("t2", "outro", agora - 50 * dia, 1, "Tema 2", presencas = listOf("a3")),
        )
        fun codigo(id: String, aluno: String, dias: Int, erradas: Int) = Exame(
            id, aluno, null, agora - dias * dia, 1,
            if (erradas <= 3) ResultadoExame.APROVADO else ResultadoExame.REPROVADO, TipoExame.CODIGO, erradas,
        )
        val exames = listOf(
            codigo("c1", "a1", 30, 6), codigo("c2", "a1", 20, 2), codigo("c3", "a2", 25, 1),
            // Não foi às teóricas da Marta: não conta.
            codigo("c4", "a3", 10, 0),
        )
        val blocos = conteudoFichaInstrutor(instrutor, emptyList(), agora, exames, teoricas)
        assertTrue(Bloco.Seccao("Exame de código") in blocos)
        assertTrue(Bloco.Campo("Alunos aprovados", "2") in blocos)
        assertTrue(Bloco.Campo("Exames reprovados", "1") in blocos)
        assertTrue(Bloco.Campo("Aprovados à primeira", "1 de 2") in blocos)
        assertTrue(Bloco.Campo("Respostas erradas, em média", "3,0") in blocos)
        assertTrue(blocos.any { it is Bloco.Campo && it.etiqueta == "Exames por mês, em média" })
    }
}
