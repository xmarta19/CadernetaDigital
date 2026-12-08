package pt.cadernetadigital.app.model

import java.time.DayOfWeek

/** Horário de um dia: a escola abre às [abre] horas e fecha às [fecha] horas. O último bloco começa às fecha - 1. */
data class HorarioDia(val abre: Int, val fecha: Int) {
    val horas: List<Int> get() = (abre until fecha).toList()
}

/**
 * Regras que mudam de escola para escola (documento `escola/definicoes` no Firestore).
 * Só o admin as muda, no painel web. Os valores por omissão são os que a app usava antes.
 */
data class DefinicoesEscola(
    /** Nome da escola (pode estar vazio). Aparece nas fichas. */
    val nome: String = "",
    /** Mínimo de aulas para ir a exame. */
    val minAulas: Int = MIN_AULAS,
    /** Quantas vezes cada competência tem de ser avaliada. */
    val minAvaliacoes: Int = MIN_AVALIACOES,
    /** Média mínima das últimas avaliações de cada competência. */
    val mediaMinima: Double = MEDIA_MINIMA,
    /** Dias em que a escola abre. Um dia que não está no mapa está fechado. */
    val horario: Map<DayOfWeek, HorarioDia> = HORARIO_PADRAO,
    /** Duração de uma aula, em minutos. Aulas seguidas duram o dobro ou o triplo. */
    val duracaoAula: Int = DURACAO_AULA,
    /** Quantas aulas seguidas se podem marcar de uma vez (1 = não há aulas seguidas). */
    val maxSeguidas: Int = MAX_SEGUIDAS,
    /** Aulas teóricas para ir ao exame de código. */
    val minTeoricas: Int = MIN_TEORICAS,
    /** Uma teórica de várias horas conta uma aula por hora (true) ou uma só (false). */
    val teoricasPorHora: Boolean = false,
    /** Horas que o aluno tem para aceitar uma proposta do instrutor ou da secretaria. */
    val prazoProposta: Int = PRAZO_PROPOSTA,
) {
    companion object {
        /** Segunda a sexta das 9h às 19h, sábado das 9h às 13h, domingo fechado. */
        val HORARIO_PADRAO: Map<DayOfWeek, HorarioDia> = buildMap {
            listOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
                .forEach { put(it, HorarioDia(9, 19)) }
            put(DayOfWeek.SATURDAY, HorarioDia(9, 13))
        }

        /**
         * Lê os valores vindos do Firestore. O que faltar ou estiver fora dos limites volta ao valor
         * por omissão, para a app nunca ficar com regras impossíveis (as regras do Firestore validam o mesmo).
         *
         * @param horario dia da semana ("1" = segunda ... "7" = domingo) -> [abre, fecha].
         */
        fun deValores(
            minAulas: Number?,
            minAvaliacoes: Number?,
            mediaMinima: Number?,
            horario: Map<*, *>?,
            duracaoAula: Number?,
            maxSeguidas: Number?,
            nome: Any? = null,
            minTeoricas: Number? = null,
            teoricasPorHora: Any? = null,
            prazoProposta: Number? = null,
        ): DefinicoesEscola {
            val padrao = DefinicoesEscola()
            val dias = horario?.mapNotNull { (chave, valor) ->
                val dia = (chave as? String)?.toIntOrNull()?.takeIf { it in 1..7 } ?: return@mapNotNull null
                val horas = (valor as? List<*>)?.mapNotNull { (it as? Number)?.toInt() } ?: return@mapNotNull null
                if (horas.size != 2 || horas[0] !in 6..23 || horas[1] !in 7..24 || horas[0] >= horas[1]) return@mapNotNull null
                DayOfWeek.of(dia) to HorarioDia(horas[0], horas[1])
            }?.toMap()
            return DefinicoesEscola(
                nome = (nome as? String)?.trim()?.take(80).orEmpty(),
                minAulas = minAulas?.toInt()?.takeIf { it in 1..200 } ?: padrao.minAulas,
                minAvaliacoes = minAvaliacoes?.toInt()?.takeIf { it in 1..10 } ?: padrao.minAvaliacoes,
                mediaMinima = mediaMinima?.toDouble()?.takeIf { it in 1.0..5.0 } ?: padrao.mediaMinima,
                horario = dias?.takeIf { it.isNotEmpty() } ?: padrao.horario,
                duracaoAula = duracaoAula?.toInt()?.takeIf { duracaoAulaValida(it) } ?: padrao.duracaoAula,
                maxSeguidas = maxSeguidas?.toInt()?.takeIf { it in 1..3 } ?: padrao.maxSeguidas,
                minTeoricas = minTeoricas?.toInt()?.takeIf { it in 1..100 } ?: padrao.minTeoricas,
                teoricasPorHora = teoricasPorHora as? Boolean ?: padrao.teoricasPorHora,
                prazoProposta = prazoProposta?.toInt()?.takeIf { it in 1..168 } ?: padrao.prazoProposta,
            )
        }
    }
}
