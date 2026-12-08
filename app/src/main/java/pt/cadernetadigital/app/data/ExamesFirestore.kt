package pt.cadernetadigital.app.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import pt.cadernetadigital.app.model.Exame
import pt.cadernetadigital.app.model.ResultadoExame
import pt.cadernetadigital.app.model.TipoExame

/** Exames (código e prático) no Firestore. Na app só se leem: quem marca e regista é a secretaria, no painel. */
class ExamesFirestore(private val db: FirebaseFirestore) {

    fun doAluno(alunoId: String): Flow<List<Exame>> = ouvir("alunoId", alunoId)

    fun doInstrutor(instrutorId: String): Flow<List<Exame>> = ouvir("instrutorId", instrutorId)

    /** Todos os exames de código da escola (o instrutor conta os de quem foi às teóricas dele). */
    fun codigos(): Flow<List<Exame>> = ouvir("tipo", "codigo")

    /** Exames do aluno, lidos de uma vez do servidor (notificações). */
    suspend fun lerDoAluno(alunoId: String): List<Exame> =
        db.collection("exames").whereEqualTo("alunoId", alunoId).get(Source.SERVER).await().documents.mapNotNull(::paraExame)

    private fun ouvir(campo: String, valor: String): Flow<List<Exame>> = callbackFlow {
        val registo = db.collection("exames").whereEqualTo(campo, valor).addSnapshotListener { snap, erro ->
            if (erro != null) {
                close(erro)
                return@addSnapshotListener
            }
            trySend(snap?.documents.orEmpty().mapNotNull(::paraExame).sortedBy { it.inicio })
        }
        awaitClose { registo.remove() }
    }

    private fun paraExame(doc: DocumentSnapshot): Exame? {
        val tipo = if (doc.getString("tipo") == "codigo") TipoExame.CODIGO else TipoExame.PRATICO
        return Exame(
            id = doc.id,
            alunoId = doc.getString("alunoId") ?: return null,
            instrutorId = doc.getString("instrutorId") ?: if (tipo == TipoExame.PRATICO) return null else null,
            inicio = doc.getLong("inicio") ?: return null,
            blocos = doc.getLong("blocos")?.toInt() ?: 1,
            resultado = doc.getString("resultado")?.let { r -> ResultadoExame.entries.firstOrNull { it.name == r } },
            tipo = tipo,
            erradas = doc.getLong("erradas")?.toInt(),
        )
    }
}
