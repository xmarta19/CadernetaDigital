package pt.cadernetadigital.app.notificacoes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.cadernetadigital.app.model.Aviso
import pt.cadernetadigital.app.model.EstadoMarcacao
import pt.cadernetadigital.app.model.HorarioEscola
import pt.cadernetadigital.app.model.Marcacao
import pt.cadernetadigital.app.model.TipoAviso
import java.time.LocalDate

class RegrasTest {

    private val min = 60_000L
    private val hora = 60 * min
    private val dia = LocalDate.of(2026, 12, 11)
    private fun h(horas: Int, d: LocalDate = dia) = HorarioEscola.inicioDoBloco(d, horas)
    private val agora = h(8, dia.minusDays(2))

    private fun m(inicio: Long, estado: EstadoMarcacao, por: String = "i", expiraEm: Long? = null, aluno: String = "a") =
        Marcacao(aluno, "i", inicio, estado, por, 0, expiraEm = expiraEm)

    private val nomes = mapOf("a" to "Ana Silva", "b" to "Rui Costa")
    private fun nome(id: String) = nomes[id] ?: "?"

    @Test
    fun alunoTemLembreteUmDiaAntes() {
        val c = compromissosAluno(listOf(m(h(9), EstadoMarcacao.MARCADA)), emptyList())
        val l = lembretes(c, Escolhas.porOmissao(instrutor = false), agora).single()
        assertEquals(h(9) - 24 * hora, l.quando)
        assertEquals("Aula amanhã às 09:00", l.titulo)
        assertEquals("09:00 - 10:00", l.texto)
    }

    @Test
    fun aulasSeguidasDaoUmLembreteSo() {
        val c = compromissosAluno(listOf(m(h(9), EstadoMarcacao.MARCADA), m(h(10), EstadoMarcacao.MARCADA)), emptyList())
        val l = lembretes(c, Escolhas(60), agora).single()
        assertEquals("2 aulas hoje às 09:00", l.titulo)
        assertEquals("09:00 - 11:00", l.texto)
    }

    @Test
    fun lembreteQueJaPassouNaoSeAgenda() {
        val c = compromissosAluno(listOf(m(h(9), EstadoMarcacao.MARCADA)), emptyList())
        assertTrue(lembretes(c, Escolhas(24 * 60), agora = h(9) - 2 * hora).isEmpty())
    }

    @Test
    fun desligadoNaoTemLembretes() {
        val c = compromissosAluno(listOf(m(h(9), EstadoMarcacao.MARCADA)), emptyList())
        assertTrue(lembretes(c, Escolhas(null), agora).isEmpty())
    }

    @Test
    fun pedidosEPropostasNaoTemLembrete() {
        val c = compromissosAluno(listOf(m(h(9), EstadoMarcacao.PEDIDA, "a"), m(h(11), EstadoMarcacao.PROPOSTA, expiraEm = h(8))), emptyList())
        assertTrue(c.isEmpty())
    }

    @Test
    fun instrutorSoPrimeiraDoDiaContaAsAulas() {
        val lista = listOf(
            m(h(9), EstadoMarcacao.MARCADA), m(h(10), EstadoMarcacao.MARCADA),
            m(h(14), EstadoMarcacao.MARCADA, aluno = "b"),
            m(h(9, dia.plusDays(1)), EstadoMarcacao.MARCADA, aluno = "b"),
        )
        val l = lembretes(compromissosInstrutor(lista, ::nome), Escolhas(15, soPrimeiraDoDia = true), agora)
        assertEquals(2, l.size)
        assertEquals(h(9) - 15 * min, l[0].quando)
        assertEquals("2 aulas hoje", l[0].titulo)
        assertEquals("A primeira às 09:00, Ana Silva", l[0].texto)
        assertEquals("Aula hoje às 09:00", l[1].titulo)
        assertEquals("Rui Costa", l[1].texto)
    }

    @Test
    fun primeiraVerificacaoNaoAvisa() {
        val r = eventosAluno("a", listOf(m(h(9), EstadoMarcacao.PROPOSTA, expiraEm = h(8))), emptyList(), null, agora)
        assertTrue(r.eventos.isEmpty())
        assertEquals(setOf("m:i_${h(9)}:PROPOSTA"), r.estado)
    }

    @Test
    fun alunoSabeDaPropostaNovaEDoPedidoAceite() {
        val antes = eventosAluno("a", listOf(m(h(11), EstadoMarcacao.PEDIDA, "a")), emptyList(), null, agora).estado
        val agoraLista = listOf(m(h(9), EstadoMarcacao.PROPOSTA, expiraEm = h(8)), m(h(11), EstadoMarcacao.MARCADA, "a"))
        val r = eventosAluno("a", agoraLista, emptyList(), antes, agora)
        assertEquals(listOf(TipoEvento.PROPOSTA_NOVA, TipoEvento.AULA_MARCADA), r.eventos.map { it.tipo })
        assertEquals("Sex, 11 dez, 09:00. Responde até Sex, 11 dez, 08:00.", r.eventos[0].texto)
        assertEquals("Pedido aceite", r.eventos[1].titulo)
        assertEquals(r.estado, eventosAluno("a", agoraLista, emptyList(), r.estado, agora).estado)
        assertTrue(eventosAluno("a", agoraLista, emptyList(), r.estado, agora).eventos.isEmpty())
    }

    @Test
    fun aSegundaDeDuasSeguidasNaoAvisaQuandoAPrimeiraComeca() {
        val lista = listOf(m(h(9), EstadoMarcacao.MARCADA), m(h(10), EstadoMarcacao.MARCADA))
        val antes = eventosAluno("a", lista, emptyList(), null, agora).estado
        val r = eventosAluno("a", lista, emptyList(), antes, h(9) + 15 * min)
        assertTrue(r.eventos.isEmpty())
        // Nem se entretanto a primeira sair da lista.
        assertTrue(eventosAluno("a", lista.drop(1), emptyList(), r.estado, h(9) + 30 * min).eventos.isEmpty())
    }

    @Test
    fun aulaNovaEncostadaAOutraAvisaSoDaNova() {
        val antes = eventosAluno("a", listOf(m(h(9), EstadoMarcacao.MARCADA)), emptyList(), null, agora).estado
        val r = eventosAluno("a", listOf(m(h(9), EstadoMarcacao.MARCADA), m(h(10), EstadoMarcacao.MARCADA)), emptyList(), antes, agora)
        assertEquals(listOf("Aula marcada" to "Sex, 11 dez, 10:00"), r.eventos.map { it.titulo to it.texto })
    }

    @Test
    fun aceitarAPropriaPropostaNaoAvisa() {
        val antes = eventosAluno("a", listOf(m(h(9), EstadoMarcacao.PROPOSTA, expiraEm = h(8))), emptyList(), null, agora).estado
        val r = eventosAluno("a", listOf(m(h(9), EstadoMarcacao.MARCADA)), emptyList(), antes, agora)
        assertTrue(r.eventos.isEmpty())
    }

    @Test
    fun alunoSabeDoCancelamentoMasNaoDoQueEleProprioFez() {
        val antes = eventosAluno("a", emptyList(), emptyList(), null, agora).estado
        val avisos = listOf(
            Aviso("x", TipoAviso.AULA_CANCELADA, "a", "i", h(9), 2, "i", agora),
            Aviso("y", TipoAviso.PROPOSTA_RECUSADA, "a", "i", h(14), 1, "a", agora),
        )
        val r = eventosAluno("a", emptyList(), avisos, antes, agora)
        assertEquals(listOf("2 aulas canceladas"), r.eventos.map { it.titulo })
    }

    @Test
    fun instrutorSabeDosPedidosEDasRespostas() {
        val antes = eventosInstrutor(
            "i", listOf(m(h(9), EstadoMarcacao.PROPOSTA, expiraEm = h(8)), m(h(14), EstadoMarcacao.PROPOSTA, expiraEm = agora + hora)),
            emptyList(), emptySet(), ::nome, null, agora,
        ).estado
        val depois = agora + 2 * hora
        val r = eventosInstrutor(
            "i",
            listOf(
                m(h(9), EstadoMarcacao.MARCADA),
                m(h(14), EstadoMarcacao.PROPOSTA, expiraEm = agora + hora),
                m(h(16), EstadoMarcacao.PEDIDA, "b", aluno = "b"),
            ),
            listOf(Aviso("z", TipoAviso.PROPOSTA_RECUSADA, "b", "i", h(18), 1, "b", depois)),
            emptySet(), ::nome, antes, depois,
        )
        assertEquals(
            listOf("Proposta aceite", "Proposta sem resposta", "Novo pedido de aula", "Proposta recusada"),
            r.eventos.map { it.titulo },
        )
        assertEquals("Rui Costa, Sex, 11 dez, 16:00", r.eventos[2].texto)
    }

    @Test
    fun aulaPorRegistarAvisaUmaVez() {
        val lista = listOf(m(h(9), EstadoMarcacao.MARCADA), m(h(10), EstadoMarcacao.MARCADA))
        val antes = eventosInstrutor("i", lista, emptyList(), emptySet(), ::nome, null, h(10)).estado
        val r = eventosInstrutor("i", lista, emptyList(), emptySet(), ::nome, antes, h(11) + min)
        assertEquals(listOf("2 aulas por registar"), r.eventos.map { it.titulo })
        assertTrue(eventosInstrutor("i", lista, emptyList(), emptySet(), ::nome, r.estado, h(12)).eventos.isEmpty())
        val registada = eventosInstrutor("i", lista, emptyList(), setOf("i_${h(9)}"), ::nome, antes, h(11) + min)
        assertTrue(registada.eventos.isEmpty())
    }

    @Test
    fun alarmeDeVerificarNoFimDasAulasSeguidas() {
        val lista = listOf(m(h(9), EstadoMarcacao.MARCADA), m(h(10), EstadoMarcacao.MARCADA))
        assertEquals(listOf(h(11) + min), fimDasAulas(lista, agora).map { it.quando })
    }
}
