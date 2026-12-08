package pt.cadernetadigital.app.notificacoes

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.first
import pt.cadernetadigital.app.AppContainer
import pt.cadernetadigital.app.CadernetaApp
import pt.cadernetadigital.app.model.Aviso
import pt.cadernetadigital.app.model.Perfil
import pt.cadernetadigital.app.model.TipoAviso

/** Lê a agenda de quem tem sessão, mostra o que mudou e agenda os lembretes. */
class Notificador(private val ctx: Context, private val c: AppContainer) {

    suspend fun verificar() {
        val u = c.utilizadorAtual() ?: return
        val instrutor = when (u.perfil) {
            Perfil.INSTRUTOR -> true
            Perfil.ALUNO -> false
            else -> return
        }
        val prefs = c.preferencias
        val escolhas = prefs.escolhas(instrutor)
        val agora = System.currentTimeMillis()
        val desde = agora - DIA
        val anterior = prefs.estadoNotificacoes

        val resultado: Resultado
        val alarmes: List<Alarme>
        if (instrutor) {
            val marcacoes = c.marcacoesFirestore.lerDoInstrutor(u.uid, desde)
            val recusas = c.marcacoesFirestore.lerAvisosDoInstrutor(u.uid).filter { it.tipo == TipoAviso.PROPOSTA_RECUSADA }
            apagarPassados(recusas, agora)
            val teoricas = c.teoricasFirestore.lerDoInstrutor(u.uid, desde)
            val nomes = c.alunoDao.observarDoInstrutor(u.uid).first().associate { it.uid to it.nome }
            val nome = { id: String -> nomes[id] ?: "Aluno" }
            val registadas = c.aulaDao.pendentes().mapNotNull { it.marcacaoId }.toSet()
            resultado = eventosInstrutor(u.uid, marcacoes, recusas, registadas, nome, anterior, agora)
            val compromissos = compromissosInstrutor(marcacoes, nome) + teoricas.map(::compromissoTeorica)
            alarmes = lembretes(compromissos, escolhas, agora) +
                if (escolhas.liga(TipoEvento.POR_REGISTAR)) fimDasAulas(marcacoes, agora) else emptyList()
        } else {
            val marcacoes = c.marcacoesFirestore.lerDoAluno(u.uid, desde)
            val avisos = c.marcacoesFirestore.lerAvisosDoAluno(u.uid)
            apagarPassados(avisos.filter { it.tipo != TipoAviso.PROPOSTA_RECUSADA }, agora)
            val exames = c.examesFirestore.lerDoAluno(u.uid).mapNotNull(::compromissoExame)
            resultado = eventosAluno(u.uid, marcacoes, avisos, anterior, agora)
            alarmes = lembretes(compromissosAluno(marcacoes, exames), escolhas, agora)
        }

        synchronized(TRAVA) {
            // A sessão pode ter terminado enquanto se lia.
            if (c.authRepository.uidAtual != u.uid) return
            // Com a app aberta, o que mudou já está no ecrã.
            if (!CadernetaApp.emPrimeiroPlano) {
                resultado.eventos.filter { escolhas.liga(it.tipo) }.forEach {
                    Avisador.mostrar(ctx, Avisador.AGENDA, it.titulo + it.texto, it.titulo, it.texto)
                }
            }
            prefs.estadoNotificacoes = resultado.estado
            Alarmes.agendar(ctx, alarmes, prefs)
        }
    }

    /** Avisos de aulas que já passaram: já não aparecem nem se lhes pode dar Ok, por isso saem. */
    private suspend fun apagarPassados(avisos: List<Aviso>, agora: Long) {
        avisos.filter { it.inicio <= agora }.forEach { a ->
            runCatching { c.marcacoesFirestore.apagarAviso(a.id) }
                .onFailure { Log.w("Notificacoes", "Aviso antigo ${a.id}", it) }
        }
    }

    companion object {
        private const val DIA = 24 * 60 * 60_000L

        /** A verificação e o fim da sessão não se cruzam. */
        val TRAVA = Any()
    }
}

/** Ao terminar a sessão: nada fica agendado nem à vista. */
fun desligarNotificacoes(ctx: Context, c: AppContainer) {
    VerificarWorker.parar(ctx)
    synchronized(Notificador.TRAVA) {
        Alarmes.cancelarTodos(ctx, c.preferencias)
        c.preferencias.limparNotificacoes()
        Avisador.limpar(ctx)
    }
}
