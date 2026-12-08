package pt.cadernetadigital.app.data

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import pt.cadernetadigital.app.model.DefinicoesEscola

/** Definições da escola (documento `escola/definicoes`), mudadas pelo admin no painel. */
class EscolaFirestore(private val db: FirebaseFirestore) {

    /** Definições em tempo real. Se o documento ainda não existir, usa os valores por omissão. */
    fun definicoes(): Flow<DefinicoesEscola> = callbackFlow {
        val registo = db.collection("escola").document("definicoes").addSnapshotListener { snap, erro ->
            if (erro != null) {
                close(erro)
                return@addSnapshotListener
            }
            if (snap == null || !snap.exists()) {
                trySend(DefinicoesEscola())
                return@addSnapshotListener
            }
            trySend(
                DefinicoesEscola.deValores(
                    minAulas = snap.get("minAulas") as? Number,
                    minAvaliacoes = snap.get("minAvaliacoes") as? Number,
                    mediaMinima = snap.get("mediaMinima") as? Number,
                    horario = snap.get("horario") as? Map<*, *>,
                    duracaoAula = snap.get("duracaoAula") as? Number,
                    maxSeguidas = snap.get("maxSeguidas") as? Number,
                    nome = snap.get("nome"),
                    minTeoricas = snap.get("minTeoricas") as? Number,
                    teoricasPorHora = snap.get("teoricasPorHora"),
                    prazoProposta = snap.get("prazoProposta") as? Number,
                ),
            )
        }
        awaitClose { registo.remove() }
    }
}
