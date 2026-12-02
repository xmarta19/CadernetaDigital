package pt.cadernetadigital.app.ui.aluno

import androidx.compose.foundation.background
import pt.cadernetadigital.app.ui.theme.FormaBotao
import pt.cadernetadigital.app.ui.theme.coresAcaoPrincipal
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import pt.cadernetadigital.app.R
import pt.cadernetadigital.app.model.EstadoMarcacao
import pt.cadernetadigital.app.model.grupoSeguido
import pt.cadernetadigital.app.model.HorarioEscola
import pt.cadernetadigital.app.ui.componentes.Cartao
import pt.cadernetadigital.app.ui.componentes.Chip
import pt.cadernetadigital.app.ui.componentes.TipoChip
import pt.cadernetadigital.app.ui.dataCurta
import java.time.Instant

/** Agenda do aluno: próximas aulas e pedidos, e as anteriores. */
@Composable
fun AlunoAgendaScreen(estado: AlunoEstado, aoPedir: () -> Unit, aoCancelarPedido: (pt.cadernetadigital.app.model.Marcacao) -> Unit) {
    var proximas by rememberSaveable { mutableStateOf(true) }
    val agora = System.currentTimeMillis()
    val lista = if (proximas) estado.marcacoes.filter { it.inicio > agora && it.estado != EstadoMarcacao.REALIZADA }
    else estado.marcacoes.filter { it.inicio <= agora || it.estado == EstadoMarcacao.REALIZADA }.asReversed()

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(start = 20.dp, end = 16.dp, top = 20.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Agenda", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
            Button(shape = FormaBotao, colors = coresAcaoPrincipal(), onClick = aoPedir) {
                Icon(painterResource(R.drawable.ic_mais), contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Pedir aula")
            }
        }
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
            SegmentedButton(proximas, { proximas = true }, SegmentedButtonDefaults.itemShape(0, 2)) { Text("Próximas") }
            SegmentedButton(!proximas, { proximas = false }, SegmentedButtonDefaults.itemShape(1, 2)) { Text("Anteriores") }
        }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (lista.isEmpty()) {
                Text(
                    if (proximas) "Não tens aulas marcadas. Carrega em \"Pedir aula\" para escolher um horário."
                    else "Ainda não há aulas anteriores na agenda.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Aulas seguidas num só cartão (ex.: 16:00 - 18:00, 2 aulas).
            val vistos = mutableSetOf<String>()
            val grupos = lista.mapNotNull { m ->
                if (m.id in vistos) null else grupoSeguido(m, lista).also { g -> vistos += g.map { it.id } }
            }
            grupos.forEach { grupo ->
                val m = grupo.first()
                val n = grupo.size
                val d = Instant.ofEpochMilli(m.inicio).atZone(HorarioEscola.ZONA)
                Cartao(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(
                            Modifier
                                .size(52.dp)
                                .clip(MaterialTheme.shapes.small)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(dataCurta(m.inicio).substringAfterLast(' ').uppercase(), style = MaterialTheme.typography.labelSmall)
                            Text("${d.dayOfMonth}", style = MaterialTheme.typography.titleLarge)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${dataCurta(m.inicio).substringBefore(',')}, %02d:00 - %02d:00".format(d.hour, d.hour + n),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                when (m.estado) {
                                    EstadoMarcacao.PEDIDA -> if (n > 1) "$n aulas, à espera de confirmação" else "À espera de confirmação"
                                    EstadoMarcacao.MARCADA -> if (n > 1) "$n aulas seguidas" else "Aula marcada"
                                    EstadoMarcacao.REALIZADA -> if (n > 1) "$n aulas feitas" else "Aula feita"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        when (m.estado) {
                            EstadoMarcacao.PEDIDA -> Chip("Pedida", TipoChip.AVISO)
                            EstadoMarcacao.MARCADA -> Chip("Marcada", TipoChip.PRINCIPAL)
                            EstadoMarcacao.REALIZADA -> Chip("Feita")
                        }
                    }
                    if (m.estado == EstadoMarcacao.PEDIDA && m.inicio > agora) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                            TextButton(onClick = { aoCancelarPedido(m) }) { Text("Cancelar pedido") }
                        }
                    }
                }
            }
        }
    }
}
