package pt.cadernetadigital.app.ui.ficha

import org.junit.Assert.assertTrue
import org.junit.Test
import pt.cadernetadigital.app.model.Aula
import pt.cadernetadigital.app.model.EstadoMarcacao
import pt.cadernetadigital.app.model.Marcacao
import pt.cadernetadigital.app.model.Perfil
import pt.cadernetadigital.app.model.Utilizador
import pt.cadernetadigital.app.model.avaliarProntidao

class ConteudoFichaTest {

    private val agora = 1_800_000_000_000L
    private val aluno = Utilizador("a1", "Ana Ribeiro", Perfil.ALUNO, "i1")
    private val aula = Aula("x", "a1", "i1", agora - 86_400_000, 75, mapOf(6 to 3, 11 to 4), "Rotundas melhor")

    @Test
    fun fichaDoAlunoTemDadosAulasENotas() {
        val blocos = conteudoFichaAluno(aluno, "ana@escola.pt", listOf(aula), avaliarProntidao(listOf(aula)), emptyList(), agora)
        assertTrue(Bloco.Campo("Nome", "Ana Ribeiro") in blocos)
        assertTrue(Bloco.Campo("Email", "ana@escola.pt") in blocos)
        assertTrue(Bloco.Campo("Pronto para exame", "Não") in blocos)
        assertTrue(Bloco.Seccao("Aulas (1)") in blocos)
        assertTrue(Bloco.Texto("Rotundas 3, Marcha-atrás 4") in blocos)
        assertTrue(blocos.any { it is Bloco.Campo && it.valor == "1 h 15 min" })
        assertTrue(Bloco.Texto("Observações: Rotundas melhor", secundario = true) in blocos)
    }

    @Test
    fun soMostraMarcacoesFuturas() {
        val passada = Marcacao("a1", "i1", agora - 3_600_000, EstadoMarcacao.MARCADA, "i1", 0)
        val futura = Marcacao("a1", "i1", agora + 3_600_000, EstadoMarcacao.PEDIDA, "a1", 0)
        val blocos = conteudoFichaAluno(aluno, null, emptyList(), avaliarProntidao(emptyList()), listOf(passada, futura), agora)
        assertTrue(blocos.count { it is Bloco.Campo && (it.valor == "Marcada" || it.valor == "Pedido à espera") } == 1)
        assertTrue(Bloco.Campo("Email", "-") in blocos)
    }

    @Test
    fun fichaDoInstrutorContaAlunosEAulas() {
        val instrutor = Utilizador("i1", "Marta", Perfil.INSTRUTOR)
        val blocos = conteudoFichaInstrutor(
            instrutor, null,
            listOf(AlunoNaFicha("Ana Ribeiro", listOf(aula), avaliarProntidao(listOf(aula)))),
            emptyList(), agora,
        )
        assertTrue(Bloco.Campo("Alunos", "1") in blocos)
        assertTrue(Bloco.Campo("Aulas registadas", "1") in blocos)
        assertTrue(blocos.any { it is Bloco.Campo && it.etiqueta == "Ana Ribeiro" })
    }
}
