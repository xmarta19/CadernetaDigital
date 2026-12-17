package pt.cadernetadigital.app.notificacoes

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.firebase.firestore.FirebaseFirestoreException
import pt.cadernetadigital.app.CadernetaApp
import java.util.concurrent.TimeUnit

/**
 * Vê a agenda no Firestore a cada 15 minutos (o mínimo do Android), avisa do que mudou
 * e volta a agendar os lembretes. Sem servidor próprio, para ficar no plano grátis.
 */
class VerificarWorker(contexto: Context, parametros: WorkerParameters) : CoroutineWorker(contexto, parametros) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as CadernetaApp).container
        val notificador = Notificador(applicationContext, container)
        try {
            try {
                notificador.verificar()
            } catch (e: FirebaseFirestoreException) {
                if (!semLigacao(e)) throw e
                // Em segundo plano o Android corta a rede à app e o Firestore fica como desligado,
                // mesmo quando esta verificação já tem rede.
                container.religarFirestore()
                notificador.verificar()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Não foi possível verificar a agenda", e)
            // Depois de a app estar parada, o Firestore demora a voltar a ligar: tenta outra vez daqui a pouco.
            if (semLigacao(e) && runAttemptCount < 3) return Result.retry()
        }
        return Result.success()
    }

    private fun semLigacao(e: Exception) =
        e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.UNAVAILABLE

    companion object {
        private const val TAG = "Notificacoes"
        private const val PERIODICA = "notificacoes"
        private const val UMA_VEZ = "notificacoes-agora"

        private val comRede = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun iniciar(ctx: Context) {
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
                PERIODICA,
                ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<VerificarWorker>(15, TimeUnit.MINUTES)
                    .setConstraints(comRede)
                    .setBackoffCriteria(BackoffPolicy.LINEAR, 15, TimeUnit.SECONDS)
                    .build(),
            )
        }

        /** Verifica já (por exemplo, depois de mudar as escolhas ou no fim de uma aula). */
        fun agora(ctx: Context) {
            WorkManager.getInstance(ctx).enqueueUniqueWork(
                UMA_VEZ,
                ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<VerificarWorker>()
                    .setConstraints(comRede)
                    .setBackoffCriteria(BackoffPolicy.LINEAR, 15, TimeUnit.SECONDS)
                    .build(),
            )
        }

        fun parar(ctx: Context) {
            WorkManager.getInstance(ctx).apply {
                cancelUniqueWork(PERIODICA)
                cancelUniqueWork(UMA_VEZ)
            }
        }
    }
}
