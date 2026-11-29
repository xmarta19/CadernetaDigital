package pt.cadernetadigital.app.data

import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import pt.cadernetadigital.app.model.Aula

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
 * 2. com rede fraca, desiste ao fim de [TIMEOUT_MS].
 */
class OnlineLessonRepository(
    private val aulas: AulasFirestore,
    private val rede: Rede,
) : LessonRepository {

    override val modo = "A"

    override suspend fun guardar(aula: Aula, aulasDoAluno: List<Aula>) {
        if (!rede.temInternet()) throw SemRedeException()
        try {
            withTimeout(TIMEOUT_MS) { aulas.gravar(aula, aulasDoAluno) }
        } catch (e: TimeoutCancellationException) {
            throw RedeFracaException()
        }
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
