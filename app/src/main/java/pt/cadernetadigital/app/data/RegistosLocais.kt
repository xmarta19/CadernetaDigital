package pt.cadernetadigital.app.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import pt.cadernetadigital.app.data.local.AulaDao
import pt.cadernetadigital.app.data.local.AulaEntity
import pt.cadernetadigital.app.data.local.PresencasDao
import pt.cadernetadigital.app.data.sync.SyncWorker
import pt.cadernetadigital.app.model.Aula
import pt.cadernetadigital.app.model.MudancasTeorica

/** O que o instrutor regista fica logo no telemóvel (Room) e o [SyncWorker] envia quando houver rede. */
class RegistosLocais(
    private val context: Context,
    private val aulaDao: AulaDao,
    private val presencasDao: PresencasDao,
) {
    /** Aulas (práticas e teóricas) que ainda não chegaram ao servidor. */
    val porEnviar: Flow<Int> = combine(aulaDao.contarPendentes(), presencasDao.contar()) { a, p -> a + p }

    suspend fun guardarAula(aula: Aula) {
        aulaDao.guardar(AulaEntity.deModelo(aula, AulaEntity.PENDENTE))
        SyncWorker.agendar(context)
    }

    suspend fun guardarPresencas(teoricaId: String, mudancas: MudancasTeorica) {
        presencasDao.juntar(teoricaId, mudancas, System.currentTimeMillis())
        SyncWorker.agendar(context)
    }
}
