package pt.cadernetadigital.app.ui.instrutor

import androidx.compose.foundation.layout.Arrangement
import pt.cadernetadigital.app.ui.theme.FormaBotao
import pt.cadernetadigital.app.ui.theme.coresAcaoPrincipal
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import pt.cadernetadigital.app.R
import pt.cadernetadigital.app.model.Competencias
import pt.cadernetadigital.app.model.competenciasATreinar
import pt.cadernetadigital.app.model.formatarMedia
import pt.cadernetadigital.app.model.mediaGeral
import pt.cadernetadigital.app.ui.componentes.Avatar
import pt.cadernetadigital.app.ui.componentes.BarraTopo
import pt.cadernetadigital.app.ui.componentes.Cartao
import pt.cadernetadigital.app.ui.componentes.Chip
import pt.cadernetadigital.app.ui.componentes.TipoChip
import pt.cadernetadigital.app.ui.dataCurta
import pt.cadernetadigital.app.ui.theme.Contorno

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FichaAlunoScreen(item: AlunoComAulas?, aoVoltar: () -> Unit, aoRegistar: () -> Unit, aoMarcar: () -> Unit) {
    if (item == null) {
        Column {
            BarraTopo("Ficha do aluno", aoVoltar = aoVoltar)
            Text("Este aluno já não está na tua lista.", Modifier.padding(20.dp))
        }
        return
    }
    val p = item.prontidao
    val treino = competenciasATreinar(p)

    Column(Modifier.fillMaxSize()) {
        BarraTopo("Ficha do aluno", aoVoltar = aoVoltar)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(item.aluno.nome, tamanho = 56.dp)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(item.aluno.nome, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        when {
                            p.pronto -> "Pronto para exame"
                            p.faltas.size == 1 -> "1 ponto em falta para o exame"
                            else -> "${p.faltas.size} pontos em falta para o exame"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Numero("Aulas", "${p.aulasFeitas}", "/ ${p.minAulas}", Modifier.weight(1f))
                Numero("Média geral", mediaGeral(p)?.let(::formatarMedia) ?: "-", "", Modifier.weight(1f))
                Numero("Prontas", "${p.competenciasProntas}", "/ 12", Modifier.weight(1f))
            }

            Cartao(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painterResource(R.drawable.ic_alvo),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("A treinar na próxima aula", style = MaterialTheme.typography.titleMedium)
                }
                treino.forEach { t ->
                    Surface(color = MaterialTheme.colorScheme.background, shape = MaterialTheme.shapes.small) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(t.competencia.nome, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    t.motivo,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Chip(t.valor, if (t.emFalta) TipoChip.AVISO else TipoChip.NEUTRO)
                        }
                    }
                }
            }

            Text("Últimas aulas", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp))
            if (item.aulas.isEmpty()) {
                Text(
                    "Ainda não há aulas registadas.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
            item.aulas.sortedByDescending { it.data }.take(5).forEach { aula ->
                Cartao(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(dataCurta(aula.data), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        if (aula.pendente) {
                            Chip("Por sincronizar", TipoChip.AVISO)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            "${aula.duracaoMin} min",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (aula.observacoes.isNotBlank()) {
                        Text(aula.observacoes, style = MaterialTheme.typography.bodyMedium)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        aula.avaliacoes.toSortedMap().forEach { (id, nota) ->
                            Chip("${Competencias.porId(id)?.nome ?: id} $nota")
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        Surface(color = MaterialTheme.colorScheme.surface) {
            Column {
                HorizontalDivider(color = Contorno)
                // Margem mais curta: com letra grande, "Registar aula" fica numa linha.
                val margem = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(shape = FormaBotao, onClick = aoMarcar, contentPadding = margem, modifier = Modifier.weight(1f).height(54.dp)) {
                        Icon(painterResource(R.drawable.ic_agenda), contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Marcar aula", style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    }
                    Button(shape = FormaBotao, colors = coresAcaoPrincipal(), onClick = aoRegistar, contentPadding = margem, modifier = Modifier.weight(1f).height(54.dp)) {
                        Icon(painterResource(R.drawable.ic_mais), contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Registar aula", style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun Numero(rotulo: String, valor: String, sufixo: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, Contorno),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(rotulo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(valor, style = MaterialTheme.typography.titleLarge)
                if (sufixo.isNotEmpty()) {
                    Text(
                        " $sufixo",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                }
            }
        }
    }
}
