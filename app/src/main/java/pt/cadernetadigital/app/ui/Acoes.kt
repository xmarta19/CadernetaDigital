package pt.cadernetadigital.app.ui

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Tempo para o segundo toque de quem toca duas vezes. */
val PAUSA_TOQUE = 600.milliseconds

/**
 * Depois de uma ação, o cartão sai da lista e o de baixo sobe para o mesmo sítio. Espera que a lista deixe de
 * ser [antes] (2 segundos no máximo) e mais um instante, para o segundo toque não cair no cartão que subiu.
 */
suspend fun <T> Flow<T>.esperarMudanca(antes: T) {
    withTimeoutOrNull(2.seconds) { first { it != antes } }
    delay(PAUSA_TOQUE)
}
