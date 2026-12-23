package pt.cadernetadigital.app.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import pt.cadernetadigital.app.model.DefinicoesEscola

/** Definições da escola (documento `escola/definicoes`), mudadas pelo admin no painel. */
class EscolaFirestore(private val db: FirebaseFirestore) {

    /** Definições em tempo real. Null se o documento não existir. Também avisa quando a ligação cai ou volta. */
    fun definicoes(): Flow<Leitura<DefinicoesEscola?>> = callbackFlow {
        val registo = db.collection("escola").document("definicoes").addSnapshotListener(MetadataChanges.INCLUDE) { snap, erro ->
            if (erro != null) close(erro)
            else if (snap != null) trySend(Leitura(if (snap.exists()) snap.paraDefinicoes() else null, !snap.metadata.isFromCache))
        }
        awaitClose { registo.remove() }
    }
}

/** As definições que estão no documento. O que faltar ou estiver errado fica com o valor por omissão. */
fun DocumentSnapshot.paraDefinicoes() = DefinicoesEscola.deValores(
    minAulas = get("minAulas") as? Number,
    minAvaliacoes = get("minAvaliacoes") as? Number,
    mediaMinima = get("mediaMinima") as? Number,
    horario = get("horario") as? Map<*, *>,
    duracaoAula = get("duracaoAula") as? Number,
    maxSeguidas = get("maxSeguidas") as? Number,
    nome = get("nome"),
    minTeoricas = get("minTeoricas") as? Number,
    teoricasPorHora = get("teoricasPorHora"),
    prazoProposta = get("prazoProposta") as? Number,
)
