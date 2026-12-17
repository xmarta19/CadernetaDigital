package pt.cadernetadigital.app.data.sync

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import pt.cadernetadigital.app.AppContainer
import pt.cadernetadigital.app.CadernetaApp
import java.util.concurrent.TimeUnit

/**
 * Envia para o Firestore as aulas e as presenças que ainda só estão no telemóvel.
 *
 * - Só corre com rede (restrição do WorkManager).
 * - O WorkManager guarda o pedido em disco: se a app for fechada a meio, volta a correr depois.
 * - Repetir um envio não muda nada: a aula que já existe não se grava outra vez e as presenças
 *   juntam-se à lista do servidor.
 */
class SyncWorker(contexto: Context, parametros: WorkerParameters) : CoroutineWorker(contexto, parametros) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as CadernetaApp).container
        if (!container.firebaseConfigurado || container.authRepository.uidAtual == null) {
            // Sem sessão não há como enviar. Fica tudo pendente até alguém entrar.
            return Result.success()
        }
        return umDeCadaVez.withLock { enviarTudo(container) }
    }

    private suspend fun enviarTudo(container: AppContainer): Result {
        val aulas = container.aulaDao
        val presencas = container.presencasDao

        for (pendente in aulas.pendentes()) {
            enviar("aula ${pendente.id}") {
                val aula = pendente.paraModelo()
                container.aulasFirestore.gravar(aula, aulas.doAluno(aula.alunoId).map { it.paraModelo() })
                aulas.marcarSincronizada(aula.id)
            } || return Result.retry()
        }
        for (pendente in presencas.porEnviar()) {
            enviar("presenças ${pendente.teoricaId}") {
                container.teoricasFirestore.guardar(pendente.teoricaId, pendente.paraModelo())
                presencas.apagarEnviada(pendente.teoricaId, pendente.guardadoEm)
            } || return Result.retry()
        }
        return Result.success()
    }

    /** Falso se falhou e vale a pena repetir mais tarde. */
    private suspend fun enviar(nome: String, envio: suspend () -> Unit): Boolean = try {
        // Um envio começado vai até ao fim, mesmo que o pedido seja substituído por outro.
        withContext(NonCancellable) { envio() }
        Log.i(TAG, "Enviada: $nome")
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Se as regras recusam, repetir não resolve: fica pendente e visível no ecrã.
        val recusada = e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
        Log.w(TAG, if (recusada) "Recusada pelas regras: $nome" else "Falhou, repete mais tarde: $nome", e)
        recusada
    }

    companion object {
        private const val TAG = "SyncWorker"
        private const val NOME = "sincronizar-aulas"

        /** Dois envios ao mesmo tempo gravavam a mesma aula, e as regras recusavam o segundo. */
        private val umDeCadaVez = Mutex()

        /**
         * Pede uma sincronização já. Substitui a que houver: depois de várias falhas, essa podia estar à espera
         * horas.
         */
        fun agendar(context: Context) {
            val pedido = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(NOME, ExistingWorkPolicy.REPLACE, pedido)
        }
    }
}
