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
import pt.cadernetadigital.app.CadernetaApp
import java.util.concurrent.TimeUnit

/**
 * Envia para o Firestore as aulas que estão PENDENTES no telemóvel (abordagem B).
 *
 * - Só corre com rede (restrição do WorkManager).
 * - O WorkManager guarda o pedido em disco: se a app for fechada a meio, volta a correr depois.
 * - Cada aula vai numa transação que não grava uma aula que já existe. Por isso, se o envio
 *   chegou ao servidor mas a resposta se perdeu, a repetição não cria duplicados.
 */
class SyncWorker(contexto: Context, parametros: WorkerParameters) : CoroutineWorker(contexto, parametros) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as CadernetaApp).container
        if (!container.firebaseConfigurado || container.authRepository.uidAtual == null) {
            // Sem sessão não há como enviar. As aulas ficam pendentes até alguém entrar.
            return Result.success()
        }
        val dao = container.aulaDao
        val pendentes = dao.pendentes()
        Log.i(TAG, "A sincronizar ${pendentes.size} aula(s), tentativa ${runAttemptCount + 1}")

        for (pendente in pendentes) {
            try {
                val aula = pendente.paraModelo()
                val doAluno = dao.doAluno(aula.alunoId).map { it.paraModelo() }
                val gravou = container.aulasFirestore.gravar(aula, doAluno)
                dao.marcarSincronizada(aula.id)
                Log.i(TAG, if (gravou) "Enviada ${aula.id}" else "Já estava no servidor ${aula.id} (sem duplicar)")
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    // As regras recusam esta aula: repetir não resolve. Fica pendente e visível no ecrã.
                    Log.e(TAG, "Recusada pelas regras ${pendente.id}", e)
                    continue
                }
                Log.w(TAG, "Falhou, vai repetir mais tarde", e)
                return Result.retry()
            } catch (e: Exception) {
                Log.w(TAG, "Falhou, vai repetir mais tarde", e)
                return Result.retry()
            }
        }
        return Result.success()
    }

    companion object {
        private const val TAG = "SyncWorker"
        private const val NOME = "sincronizar-aulas"

        /** Pede uma sincronização. Se já houver uma a correr, esta fica na fila a seguir. */
        fun agendar(context: Context) {
            val pedido = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(NOME, ExistingWorkPolicy.APPEND_OR_REPLACE, pedido)
        }
    }
}
