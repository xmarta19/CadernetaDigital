package pt.cadernetadigital.app.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import pt.cadernetadigital.app.ui.theme.Laranja
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import pt.cadernetadigital.app.ui.theme.Contorno
import pt.cadernetadigital.app.ui.theme.ContornoForte
import java.time.LocalDate

private val DIAS_SEMANA = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")
private val MESES = listOf("jan", "fev", "mar", "abr", "mai", "jun", "jul", "ago", "set", "out", "nov", "dez")

fun nomeDia(dia: LocalDate) = DIAS_SEMANA[dia.dayOfWeek.value - 1]

/** "Seg, 30 nov" */
fun diaCurto(dia: LocalDate) = "${nomeDia(dia)}, ${dia.dayOfMonth} ${MESES[dia.monthValue - 1]}"

/**
 * Faixa de dias (Seg 30, Ter 1...) em que só um fica escolhido.
 * Os dias em [comAviso] levam um ponto laranja (por exemplo, dias com pedidos por responder).
 */
@Composable
fun FaixaDias(
    dias: List<LocalDate>,
    escolhido: LocalDate,
    aoEscolher: (LocalDate) -> Unit,
    comAviso: Set<LocalDate> = emptySet(),
) {
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        dias.forEach { dia ->
            val sel = dia == escolhido
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .quadradoOuBaixo()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                    .border(1.dp, if (sel) MaterialTheme.colorScheme.primary else Contorno, RoundedCornerShape(16.dp))
                    .selectable(selected = sel, role = Role.Tab, onClick = { aoEscolher(dia) })
                    .semantics {
                        contentDescription = diaCurto(dia) + if (dia in comAviso) ", tem pedidos por responder" else ""
                    },
            ) {
                val cor = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                Text(nomeDia(dia), style = MaterialTheme.typography.labelSmall, color = cor)
                Text("${dia.dayOfMonth}", style = MaterialTheme.typography.titleMedium, color = cor)
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (dia in comAviso) Laranja else Color.Transparent),
                )
            }
        }
    }
}

/** Quadrado num telemóvel ao alto. Com o ecrã rodado os quadrados tapavam o resto: aí ficam baixos. */
private fun Modifier.quadradoOuBaixo() = layout { conteudo, limites ->
    val altura = if (limites.maxWidth <= 72.dp.roundToPx()) limites.maxWidth else 56.dp.roundToPx()
    val lugar = conteudo.measure(limites.copy(minHeight = altura, maxHeight = altura))
    layout(lugar.width, lugar.height) { lugar.place(0, 0) }
}

/** Um bloco de hora para escolher (livre, ocupado ou escolhido). */
data class Bloco(val inicio: Long, val hora: String, val ocupado: Boolean)

/** Grelha de blocos de 1 hora. Os ocupados aparecem riscados e não se podem escolher. */
@Composable
fun GrelhaBlocos(blocos: List<Bloco>, escolhido: Long?, aoEscolher: (Long) -> Unit, colunas: Int = 3) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocos.chunked(colunas).forEach { linha ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                linha.forEach { b ->
                    val sel = b.inicio == escolhido
                    val forma = RoundedCornerShape(14.dp)
                    val fundo = when {
                        b.ocupado -> MaterialTheme.colorScheme.surfaceVariant
                        sel -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.surface
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .clip(forma)
                            .background(fundo)
                            .border(1.dp, if (sel) MaterialTheme.colorScheme.primary else if (b.ocupado) fundo else ContornoForte, forma)
                            .selectable(
                                selected = sel,
                                enabled = !b.ocupado,
                                role = Role.RadioButton,
                                onClick = { aoEscolher(b.inicio) },
                            )
                            .semantics { contentDescription = "${b.hora}, " + if (b.ocupado) "ocupado" else "livre" },
                    ) {
                        val cor = when {
                            b.ocupado -> MaterialTheme.colorScheme.onSurfaceVariant
                            sel -> MaterialTheme.colorScheme.onPrimary
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        Text(
                            b.hora,
                            style = MaterialTheme.typography.titleSmall,
                            color = cor,
                            textDecoration = if (b.ocupado) TextDecoration.LineThrough else null,
                        )
                        Text(if (b.ocupado) "Ocupado" else "Livre", style = MaterialTheme.typography.labelSmall, color = cor)
                    }
                }
                repeat(colunas - linha.size) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/**
 * Blocos de um dia para marcar [quantas] aulas seguidas: uma hora só fica livre se ela e as seguintes
 * estiverem livres, ainda não tiverem começado e couberem no horário desse dia.
 */
fun blocosParaMarcar(
    dia: LocalDate,
    horario: pt.cadernetadigital.app.model.Horario,
    ocupados: Set<Long>,
    agora: Long,
    quantas: Int,
): List<Bloco> {
    val horas = pt.cadernetadigital.app.model.HorarioEscola.horasDoDia(dia, horario)
    return horas.map { h ->
        val seguidas = (h until h + quantas)
        val livre = seguidas.all { it in horas } && seguidas.all { hs ->
            val i = pt.cadernetadigital.app.model.HorarioEscola.inicioDoBloco(dia, hs)
            i !in ocupados && i > agora
        }
        Bloco(pt.cadernetadigital.app.model.HorarioEscola.inicioDoBloco(dia, h), "%02d:00".format(h), ocupado = !livre)
    }
}

/** Escolha de 1, 2 ou 3 aulas seguidas (até ao máximo da escola). Não aparece se a escola não tiver aulas seguidas. */
@Composable
fun EscolhaSeguidas(maximo: Int, escolhida: Int, aoEscolher: (Int) -> Unit) {
    if (maximo <= 1) return
    Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (1..maximo).forEach { n ->
            androidx.compose.material3.FilterChip(
                selected = n == escolhida,
                onClick = { aoEscolher(n) },
                label = { Text(if (n == 1) "1 aula" else "$n seguidas") },
            )
        }
    }
}
