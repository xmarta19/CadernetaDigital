package pt.cadernetadigital.app.data

import android.content.Context
import androidx.core.content.edit
import pt.cadernetadigital.app.model.DURACAO_AULA
import pt.cadernetadigital.app.model.DefinicoesEscola
import pt.cadernetadigital.app.model.MAX_SEGUIDAS
import pt.cadernetadigital.app.model.MEDIA_MINIMA
import pt.cadernetadigital.app.model.MIN_AULAS
import pt.cadernetadigital.app.model.MIN_AVALIACOES
import pt.cadernetadigital.app.model.MIN_TEORICAS
import pt.cadernetadigital.app.model.PRAZO_PROPOSTA
import pt.cadernetadigital.app.model.Perfil
import pt.cadernetadigital.app.model.Utilizador
import pt.cadernetadigital.app.notificacoes.Alarme
import pt.cadernetadigital.app.notificacoes.Escolhas
import pt.cadernetadigital.app.notificacoes.TipoEvento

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

    /** Quem entrou por último, se não terminou a sessão na app (o Firebase também a pode terminar). */
    val ultimoUid: String? get() = prefs.getString(UID, null)

    fun limparUtilizador() = prefs.edit {
        remove(UID)
        remove(NOME)
        remove(PERFIL)
        remove(INSTRUTOR_ID)
    }

    /** Guarda as definições da escola, para a app as ter mesmo sem rede. */
    fun guardarDefinicoes(d: DefinicoesEscola) = prefs.edit {
        putInt(DEF_MIN_AULAS, d.minAulas)
        putInt(DEF_MIN_AVALIACOES, d.minAvaliacoes)
        putFloat(DEF_MEDIA, d.mediaMinima.toFloat())
        // "1=9-19;6=9-13" (dia da semana = abre - fecha)
        putString(DEF_HORARIO, d.horario.entries.joinToString(";") { (dia, h) -> "${dia.value}=${h.abre}-${h.fecha}" })
        putInt(DEF_DURACAO_AULA, d.duracaoAula)
        putInt(DEF_MAX_SEGUIDAS, d.maxSeguidas)
        putString(DEF_NOME, d.nome)
        putInt(DEF_MIN_TEORICAS, d.minTeoricas)
        putBoolean(DEF_TEORICAS_POR_HORA, d.teoricasPorHora)
        putInt(DEF_PRAZO_PROPOSTA, d.prazoProposta)
    }

    /** Últimas definições da escola guardadas, ou as por omissão se ainda não houver. */
    fun definicoes(): DefinicoesEscola {
        if (!prefs.contains(DEF_MIN_AULAS)) return DefinicoesEscola()
        val horario = prefs.getString(DEF_HORARIO, "").orEmpty().split(";").mapNotNull { parte ->
            val (dia, horas) = parte.split("=").takeIf { it.size == 2 } ?: return@mapNotNull null
            dia to horas.split("-").mapNotNull { it.toIntOrNull() }
        }.toMap()
        return DefinicoesEscola.deValores(
            minAulas = prefs.getInt(DEF_MIN_AULAS, MIN_AULAS),
            minAvaliacoes = prefs.getInt(DEF_MIN_AVALIACOES, MIN_AVALIACOES),
            mediaMinima = prefs.getFloat(DEF_MEDIA, MEDIA_MINIMA.toFloat()).toDouble(),
            horario = horario,
            duracaoAula = prefs.getInt(DEF_DURACAO_AULA, DURACAO_AULA),
            maxSeguidas = prefs.getInt(DEF_MAX_SEGUIDAS, MAX_SEGUIDAS),
            nome = prefs.getString(DEF_NOME, null),
            minTeoricas = prefs.getInt(DEF_MIN_TEORICAS, MIN_TEORICAS),
            teoricasPorHora = prefs.getBoolean(DEF_TEORICAS_POR_HORA, false),
            prazoProposta = prefs.getInt(DEF_PRAZO_PROPOSTA, PRAZO_PROPOSTA),
        )
    }

    /** Última vez que os dados vieram do servidor, ou null se ainda não vieram. */
    var atualizadoEm: Long?
        get() = prefs.getLong(ATUALIZADO, 0).takeIf { it > 0 }
        set(valor) = prefs.edit { if (valor == null) remove(ATUALIZADO) else putLong(ATUALIZADO, valor) }

    /** Notificações que a pessoa escolheu no Perfil. */
    fun escolhas(instrutor: Boolean): Escolhas {
        val omissao = Escolhas.porOmissao(instrutor)
        return Escolhas(
            antecedenciaMin = if (prefs.contains(NOTIF_ANTES)) prefs.getInt(NOTIF_ANTES, 0).takeIf { it > 0 } else omissao.antecedenciaMin,
            soPrimeiraDoDia = prefs.getBoolean(NOTIF_PRIMEIRA, false),
            desligados = prefs.getStringSet(NOTIF_DESLIGADOS, null).orEmpty()
                .mapNotNull { n -> TipoEvento.entries.firstOrNull { it.name == n } }.toSet(),
        )
    }

    fun guardarEscolhas(e: Escolhas) = prefs.edit {
        putInt(NOTIF_ANTES, e.antecedenciaMin ?: 0)
        putBoolean(NOTIF_PRIMEIRA, e.soPrimeiraDoDia)
        putStringSet(NOTIF_DESLIGADOS, e.desligados.map { it.name }.toSet())
    }

    /** O que se sabia da agenda na última verificação. Null antes da primeira. */
    var estadoNotificacoes: Set<String>?
        get() = prefs.getStringSet(NOTIF_ESTADO, null)?.toSet()
        set(valor) = prefs.edit { putStringSet(NOTIF_ESTADO, valor) }

    /** Alarmes agendados, para os voltar a pôr depois de o telemóvel reiniciar. */
    var alarmes: List<Alarme>
        get() = prefs.getStringSet(NOTIF_ALARMES, null).orEmpty().mapNotNull { linha ->
            val p = linha.split(SEP)
            if (p.size != 4) return@mapNotNull null
            Alarme(p[0], p[1].toLongOrNull() ?: return@mapNotNull null, p[2].ifEmpty { null }, p[3])
        }
        set(lista) = prefs.edit {
            putStringSet(NOTIF_ALARMES, lista.map { listOf(it.id, it.quando, it.titulo.orEmpty(), it.texto).joinToString(SEP) }.toSet())
        }

    /** A permissão de notificações só se pede uma vez. */
    var pediuNotificacoes: Boolean
        get() = prefs.getBoolean(NOTIF_PEDIU, false)
        set(valor) = prefs.edit { putBoolean(NOTIF_PEDIU, valor) }

    fun limparNotificacoes() = prefs.edit {
        listOf(NOTIF_ANTES, NOTIF_PRIMEIRA, NOTIF_DESLIGADOS, NOTIF_ESTADO, NOTIF_ALARMES).forEach(::remove)
    }

    private companion object {
        const val SEP = "\t"
        const val NOTIF_ANTES = "notifAntecedencia"
        const val NOTIF_PRIMEIRA = "notifSoPrimeira"
        const val NOTIF_DESLIGADOS = "notifDesligados"
        const val NOTIF_ESTADO = "notifEstado"
        const val NOTIF_ALARMES = "notifAlarmes"
        const val NOTIF_PEDIU = "notifPediu"
        const val ATUALIZADO = "atualizadoEm"
        const val DEF_MIN_AULAS = "defMinAulas"
        const val DEF_MIN_AVALIACOES = "defMinAvaliacoes"
        const val DEF_MEDIA = "defMediaMinima"
        const val DEF_HORARIO = "defHorario"
        const val DEF_DURACAO_AULA = "defDuracaoAula"
        const val DEF_MAX_SEGUIDAS = "defMaxSeguidas"
        const val DEF_NOME = "defNome"
        const val DEF_MIN_TEORICAS = "defMinTeoricas"
        const val DEF_TEORICAS_POR_HORA = "defTeoricasPorHora"
        const val DEF_PRAZO_PROPOSTA = "defPrazoProposta"
        const val UID = "uid"
        const val NOME = "nome"
        const val PERFIL = "perfil"
        const val INSTRUTOR_ID = "instrutorId"
    }
}
