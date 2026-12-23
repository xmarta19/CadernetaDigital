package pt.cadernetadigital.app.ui

import pt.cadernetadigital.app.model.HorarioEscola
import pt.cadernetadigital.app.model.Teorica
import java.time.Instant
import java.time.ZonedDateTime

private val DIAS = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")
private val MESES = listOf("jan", "fev", "mar", "abr", "mai", "jun", "jul", "ago", "set", "out", "nov", "dez")

private fun local(epochMillis: Long): ZonedDateTime =
    Instant.ofEpochMilli(epochMillis).atZone(HorarioEscola.ZONA)

/** "Sex, 27 nov" */
fun dataCurta(epochMillis: Long): String {
    val d = local(epochMillis)
    return "${DIAS[d.dayOfWeek.value - 1]}, ${d.dayOfMonth} ${MESES[d.monthValue - 1]}"
}

/** "Sex, 27 nov, 10:30" */
fun dataEHora(epochMillis: Long): String = "${dataCurta(epochMillis)}, ${hora(epochMillis)}"

/** "10:30" */
fun hora(epochMillis: Long): String = local(epochMillis).let { "%02d:%02d".format(it.hour, it.minute) }

/** "Sex, 27 nov, 10:00 - 12:00, 2 aulas seguidas", ou "Sex, 27 nov, 10:00" se for só uma aula. */
fun horarioDasAulas(inicio: Long, quantas: Int): String {
    if (quantas <= 1) return dataEHora(inicio)
    val h = local(inicio).hour
    return "${dataCurta(inicio)}, %02d:00 - %02d:00, $quantas aulas seguidas".format(h, (h + quantas) % 24)
}

/** Iniciais para o avatar: "Ana Ribeiro" -> "AR". */
fun iniciais(nome: String): String =
    nome.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        .let { partes -> listOfNotNull(partes.firstOrNull(), partes.drop(1).lastOrNull()) }
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { "?" }

/** "Ter, 8 dez, 10:00 - 11:00" */
fun horarioTeorica(t: Teorica): String {
    val h = local(t.inicio).hour
    return "${dataCurta(t.inicio)}, %02d:00 - %02d:00".format(h, (h + t.blocos) % 24)
}

/** "Atualizado às 14:32", ou "Atualizado a 14 dez, 18:05" se não foi hoje. */
fun textoAtualizado(quando: Long, agora: Long): String {
    val d = local(quando)
    return if (d.toLocalDate() == local(agora).toLocalDate()) "Atualizado às ${hora(quando)}"
    else "Atualizado a ${d.dayOfMonth} ${MESES[d.monthValue - 1]}, ${hora(quando)}"
}
