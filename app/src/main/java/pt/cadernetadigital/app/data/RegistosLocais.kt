package pt.cadernetadigital.app.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import pt.cadernetadigital.app.data.local.AulaDao
import pt.cadernetadigital.app.data.local.AulaEntity
import pt.cadernetadigital.app.data.local.PresencasDao
import pt.cadernetadigital.app.data.sync.SyncWorker
import pt.cadernetadigital.app.model.Aula
import pt.cadernetadigital.app.model.MudancasTeorica
import pt.cadernetadigital.app.model.RegistoRecusado

/** O que o instrutor regista fica logo no telemóvel (Room) e o [SyncWorker] envia quando houver rede. */
class RegistosLocais(
    private val context: Context,
    private val aulaDao: AulaDao,
    private val presencasDao: PresencasDao,
) {
    /** Aulas (práticas e teóricas) do instrutor que ainda não chegaram ao servidor. */
    fun porEnviar(instrutorId: String): Flow<Int> =
        combine(aulaDao.contarPendentes(instrutorId), presencasDao.contarPendentes(instrutorId)) { a, p -> a + p }

    /** Presenças do instrutor que as regras não aceitaram. */
    fun presencasRecusadas(instrutorId: String): Flow<List<RegistoRecusado>> =
        presencasDao.observarDoInstrutor(instrutorId).map { lista ->
            lista.filter { it.estado == AulaEntity.RECUSADA }.map { RegistoRecusado.dePresencas(it.teoricaId, it.guardadoEm) }
        }

    suspend fun guardarAula(aula: Aula) {
        aulaDao.guardar(AulaEntity.deModelo(aula, AulaEntity.PENDENTE))
        SyncWorker.agendar(context)
    }

    suspend fun guardarPresencas(teoricaId: String, instrutorId: String, mudancas: MudancasTeorica) {
        presencasDao.juntar(teoricaId, instrutorId, mudancas, System.currentTimeMillis())
        SyncWorker.agendar(context)
    }

    /** Volta a enviar um registo recusado. Com [comHoraDeAgora], a aula passa a ter a data e a hora de agora. */
    suspend fun repetir(r: RegistoRecusado, comHoraDeAgora: Boolean) {
        when {
            r.aula == null -> presencasDao.repetir(r.id)
            comHoraDeAgora -> aulaDao.repetirComData(r.id, System.currentTimeMillis())
            else -> aulaDao.repetir(r.id)
        }
        SyncWorker.agendar(context)
    }

    suspend fun apagarRecusado(r: RegistoRecusado) =
        if (r.aula == null) presencasDao.apagarRecusada(r.id) else aulaDao.apagarRecusada(r.id)
}
