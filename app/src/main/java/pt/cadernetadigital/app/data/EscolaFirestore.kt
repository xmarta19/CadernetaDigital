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
            else if (snap != null) trySend(Leitura(if (snap.exists()) paraDefinicoes(snap) else null, !snap.metadata.isFromCache))
        }
        awaitClose { registo.remove() }
    }

    private fun paraDefinicoes(doc: DocumentSnapshot) = DefinicoesEscola.deValores(
        minAulas = doc.get("minAulas") as? Number,
        minAvaliacoes = doc.get("minAvaliacoes") as? Number,
        mediaMinima = doc.get("mediaMinima") as? Number,
        horario = doc.get("horario") as? Map<*, *>,
        duracaoAula = doc.get("duracaoAula") as? Number,
        maxSeguidas = doc.get("maxSeguidas") as? Number,
        nome = doc.get("nome"),
        minTeoricas = doc.get("minTeoricas") as? Number,
        teoricasPorHora = doc.get("teoricasPorHora"),
        prazoProposta = doc.get("prazoProposta") as? Number,
    )
}
