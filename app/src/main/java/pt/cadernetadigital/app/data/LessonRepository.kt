package pt.cadernetadigital.app.data

import android.content.Context
import kotlinx.coroutines.withTimeoutOrNull
import pt.cadernetadigital.app.data.local.AulaDao
import pt.cadernetadigital.app.data.local.AulaEntity
import pt.cadernetadigital.app.data.sync.SyncWorker
import pt.cadernetadigital.app.model.Aula
import kotlin.time.Duration.Companion.seconds

/** Não há internet: na abordagem A a aula não é gravada. */
class SemRedeException : Exception("Sem internet")

/** A rede existe mas o servidor não confirmou a tempo. */
class RedeFracaException : Exception("Sem confirmação do servidor")

/** Forma de gravar as aulas. Há duas implementações para comparar (A e B). */
interface LessonRepository {
    /** Letra da abordagem, para os logs e para o ecrã ("A" ou "B"). */
    val modo: String

    /** Grava a aula. Lança uma exceção se não conseguir. */
    suspend fun guardar(aula: Aula, aulasDoAluno: List<Aula>)
}

/**
 * Abordagem A (online-only): grava diretamente no Firestore.
 *
 * O Firestore, mesmo sem cache em disco, guarda as escritas em memória e fica à espera da rede
 * sem dar erro. Para o instrutor ser avisado a sério:
 * 1. sem internet, falha logo;
 * 2. com rede fraca, desiste ao fim de 10 segundos.
 */
class OnlineLessonRepository(
    private val aulas: AulasFirestore,
    private val aulaDao: AulaDao,
    private val rede: Rede,
) : LessonRepository {

    override val modo = "A"

    override suspend fun guardar(aula: Aula, aulasDoAluno: List<Aula>) {
        if (!rede.temInternet()) throw SemRedeException()
        withTimeoutOrNull(TIMEOUT) { aulas.gravar(aula, aulasDoAluno) } ?: throw RedeFracaException()
        // Já está no servidor. Fica também no telemóvel, para aparecer logo na ficha.
        aulaDao.guardar(AulaEntity.deModelo(aula, AulaEntity.SINCRONIZADA))
    }

    private companion object {
        val TIMEOUT = 10.seconds
    }
}

/**
 * Abordagem B (offline-first): grava primeiro no telemóvel (Room) com o estado PENDENTE
 * e pede ao WorkManager para enviar quando houver rede. Funciona sem rede e é instantâneo.
 *
 * O envio é feito pelo [SyncWorker], que sobrevive à app fechada e repete se falhar.
 * Como o ID da aula é sempre o mesmo e a transação não volta a gravar uma aula que já existe,
 * repetir o envio nunca cria duplicados.
 */
class OfflineLessonRepository(
    private val context: Context,
    private val aulaDao: AulaDao,
) : LessonRepository {

    override val modo = "B"

    override suspend fun guardar(aula: Aula, aulasDoAluno: List<Aula>) {
        aulaDao.guardar(AulaEntity.deModelo(aula, AulaEntity.PENDENTE))
        SyncWorker.agendar(context)
    }
}
