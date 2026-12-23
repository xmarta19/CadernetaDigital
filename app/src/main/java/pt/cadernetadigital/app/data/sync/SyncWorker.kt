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
import kotlinx.coroutines.withTimeoutOrNull
import pt.cadernetadigital.app.AppContainer
import pt.cadernetadigital.app.CadernetaApp
import pt.cadernetadigital.app.model.Aula
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.seconds

/**
 * Envia para o Firestore as aulas e as presenças que ainda só estão no telemóvel.
 *
 * - Só corre com rede (restrição do WorkManager).
 * - Só envia o que é do instrutor com sessão. O dos outros espera que eles voltem a entrar.
 * - O WorkManager guarda o pedido em disco: se a app for fechada a meio, volta a correr depois.
 * - Repetir um envio não muda nada: a aula que já existe não se grava outra vez e as presenças
 *   juntam-se à lista do servidor.
 */
class SyncWorker(contexto: Context, parametros: WorkerParameters) : CoroutineWorker(contexto, parametros) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as CadernetaApp).container
        if (!container.firebaseConfigurado) return Result.success()
        return umDeCadaVez.withLock {
            // Sem sessão não há como enviar. Fica tudo pendente até o instrutor entrar.
            val uid = container.authRepository.uidAtual ?: return@withLock Result.success()
            enviarTudo(container, uid)
        }
    }

    private suspend fun enviarTudo(container: AppContainer, uid: String): Result {
        val aulas = container.aulaDao
        val presencas = container.presencasDao

        for (pendente in aulas.pendentes(uid)) {
            enviar(container, uid, "aula ${pendente.id}", recusar = { aulas.marcarRecusada(pendente.id) }) {
                val aula = pendente.paraModelo()
                container.aulasFirestore.gravar(aula, aulasNoServidor(container, aula))
                aulas.marcarSincronizada(aula.id)
            } || return Result.retry()
        }
        for (pendente in presencas.pendentes(uid)) {
            enviar(
                container, uid, "presenças ${pendente.teoricaId}",
                recusar = { presencas.marcarRecusada(pendente.teoricaId, pendente.guardadoEm) },
            ) {
                container.teoricasFirestore.guardar(pendente.teoricaId, pendente.paraModelo())
                presencas.apagarEnviada(pendente.teoricaId, pendente.guardadoEm)
            } || return Result.retry()
        }
        return Result.success()
    }

    /** Falso se falhou e vale a pena repetir mais tarde. */
    private suspend fun enviar(
        container: AppContainer,
        uid: String,
        nome: String,
        recusar: suspend () -> Unit,
        envio: suspend () -> Unit,
    ): Boolean = try {
        if (container.authRepository.uidAtual != uid) {
            false
        } else {
            // Um envio começado vai até ao fim, mesmo que o pedido seja substituído por outro. Com limite de tempo:
            // se a sessão terminar a meio, o Firestore desliga-se e a resposta nunca chega.
            val enviada = withContext(NonCancellable) { withTimeoutOrNull(LIMITE) { envio(); true } } ?: false
            Log.i(TAG, if (enviada) "Enviada: $nome" else "Sem resposta, repete mais tarde: $nome")
            enviada
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Se as regras recusam, repetir não resolve: fica recusada e visível no ecrã. Com a conta desativada
        // ou sem sessão também recusam tudo: aí continua pendente.
        val recusada = e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED &&
            contaAtiva(container, uid)
        Log.w(TAG, if (recusada) "Recusada pelas regras: $nome" else "Falhou, repete mais tarde: $nome", e)
        if (recusada) recusar()
        recusada
    }

    private suspend fun contaAtiva(container: AppContainer, uid: String): Boolean = try {
        withTimeoutOrNull(LIMITE) { container.userRepository.contaAtiva(uid) } == true && container.authRepository.uidAtual == uid
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Não foi possível confirmar a conta", e)
        false
    }

    private suspend fun aulasNoServidor(container: AppContainer, aula: Aula): List<Aula> = try {
        container.aulasFirestore.lerDoAluno(aula.instrutorId, aula.alunoId)
    } catch (e: FirebaseFirestoreException) {
        if (e.code != FirebaseFirestoreException.Code.UNAVAILABLE) throw e
        // Em segundo plano o Firestore pode ficar como desligado, mesmo já com rede (ver VerificarWorker).
        container.religarFirestore()
        container.aulasFirestore.lerDoAluno(aula.instrutorId, aula.alunoId)
    }

    companion object {
        private const val TAG = "SyncWorker"
        private const val NOME = "sincronizar-aulas"
        private val LIMITE = 30.seconds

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
