package pt.cadernetadigital.app.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map

/** Uma leitura do Firestore. Se não vem [doServidor], é a cópia do telemóvel e pode estar incompleta. */
data class Leitura<T>(val dados: T, val doServidor: Boolean)

/** Está a ver-se a cópia do telemóvel. [atualizadaEm] é null se nunca houve nada para copiar. */
data class CopiaLocal(val atualizadaEm: Long?)

/** Ouve a consulta em tempo real. Também avisa quando a ligação cai ou volta, mesmo sem dados novos. */
fun <T> Query.ouvir(converter: (List<DocumentSnapshot>) -> T): Flow<Leitura<T>> = callbackFlow {
    val registo = addSnapshotListener(MetadataChanges.INCLUDE) { snap, erro ->
        if (erro != null) close(erro)
        else if (snap != null) trySend(Leitura(converter(snap.documents), !snap.metadata.isFromCache))
    }
    awaitClose { registo.remove() }
}.distinctUntilChanged()

/** Para mostrar: serve a cópia do telemóvel. */
fun <T> Flow<Leitura<T>>.dados(): Flow<T> = map { it.dados }.distinctUntilChanged()

/** Para copiar: uma lista vazia por falta de rede não pode apagar o que está guardado. */
fun <T> Flow<Leitura<T>>.soDoServidor(): Flow<T> = filter { it.doServidor }.map { it.dados }.distinctUntilChanged()
