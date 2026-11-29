package pt.cadernetadigital.app.data

import android.content.Context
import androidx.core.content.edit
import pt.cadernetadigital.app.model.Perfil
import pt.cadernetadigital.app.model.Utilizador

/**
 * Preferências guardadas no telemóvel (SharedPreferences).
 * Guarda o último utilizador que entrou, para a app abrir no ecrã certo mesmo sem rede.
 */
class Preferencias(context: Context) {

    private val prefs = context.getSharedPreferences("caderneta", Context.MODE_PRIVATE)

    fun guardarUtilizador(u: Utilizador) = prefs.edit {
        putString(UID, u.uid)
        putString(NOME, u.nome)
        putString(PERFIL, u.perfil.valor)
        putString(INSTRUTOR_ID, u.instrutorId)
    }

    /** Utilizador guardado, só se for o mesmo [uid] que está com sessão iniciada. */
    fun utilizadorGuardado(uid: String): Utilizador? {
        if (prefs.getString(UID, null) != uid) return null
        val perfil = Perfil.deValor(prefs.getString(PERFIL, null)) ?: return null
        return Utilizador(
            uid = uid,
            nome = prefs.getString(NOME, "") ?: "",
            perfil = perfil,
            instrutorId = prefs.getString(INSTRUTOR_ID, null),
        )
    }

    fun limparUtilizador() = prefs.edit {
        remove(UID)
        remove(NOME)
        remove(PERFIL)
        remove(INSTRUTOR_ID)
    }

    /** Abordagem de gravação das aulas ("A" ou "B"), escolhida nas definições. Por omissão, B. */
    var modoGravacao: String
        get() = prefs.getString(MODO, "B") ?: "B"
        set(valor) = prefs.edit { putString(MODO, valor) }

    private companion object {
        const val MODO = "modoGravacao"
        const val UID = "uid"
        const val NOME = "nome"
        const val PERFIL = "perfil"
        const val INSTRUTOR_ID = "instrutorId"
    }
}
