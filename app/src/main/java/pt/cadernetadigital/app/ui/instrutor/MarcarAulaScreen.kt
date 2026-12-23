package pt.cadernetadigital.app.ui.instrutor

import pt.cadernetadigital.app.ui.componentes.LocalDefinicoes
import androidx.compose.foundation.layout.Arrangement
import pt.cadernetadigital.app.ui.theme.FormaBotao
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pt.cadernetadigital.app.model.HorarioEscola
import pt.cadernetadigital.app.model.codigoNaHora
import pt.cadernetadigital.app.ui.componentes.BarraTopo
import pt.cadernetadigital.app.ui.componentes.EscolhaSeguidas
import pt.cadernetadigital.app.ui.componentes.blocosParaMarcar
import pt.cadernetadigital.app.ui.componentes.FaixaDias
import pt.cadernetadigital.app.ui.componentes.GrelhaBlocos
import pt.cadernetadigital.app.ui.componentes.diaCurto
import pt.cadernetadigital.app.ui.dataEHora
import pt.cadernetadigital.app.ui.hora
import java.time.Instant
import java.time.LocalDate

/** Marcar uma aula na agenda do instrutor: aluno, dia e bloco livre. Fica marcada ou à espera do aluno. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MarcarAulaScreen(
    estado: InstrutorEstado,
    alunoInicial: String?,
    inicioInicial: Long?,
    propostaInicial: Boolean,
    aoMarcar: (alunoId: String, inicio: Long, quantas: Int, proposta: Boolean, depois: (Boolean) -> Unit) -> Unit,
    aoVoltar: () -> Unit,
) {
    val agora = System.currentTimeMillis()
    val hoje = LocalDate.now(HorarioEscola.ZONA)
    val definicoes = LocalDefinicoes.current
    val horario = definicoes.horario
    val dias = HorarioEscola.proximosDiasAbertos(hoje, 6, horario)
    val diaInicial = inicioInicial?.let { Instant.ofEpochMilli(it).atZone(HorarioEscola.ZONA).toLocalDate() } ?: dias.first()

    var alunoId by rememberSaveable { mutableStateOf(alunoInicial) }
    var diaEscolhido by rememberSaveable { mutableLongStateOf(diaInicial.toEpochDay()) }
    var inicio by rememberSaveable { mutableStateOf(inicioInicial) }
    // remember e não rememberSaveable: ao rodar o ecrã, a marcação em curso já não consegue desligar este estado.
    var aMarcar by remember { mutableStateOf(false) }
    var quantas by rememberSaveable { mutableIntStateOf(1) }
    var proposta by rememberSaveable { mutableStateOf(propostaInicial) }
    val dia = LocalDate.ofEpochDay(diaEscolhido).takeIf { it >= hoje } ?: dias.first()

    val blocos = blocosParaMarcar(dia, horario, estado.ocupados, agora, quantas)

    Column(Modifier.fillMaxSize()) {
        BarraTopo("Marcar aula", aoVoltar = aoVoltar)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Dia e horário primeiro: têm sempre o mesmo tamanho. A lista de alunos cresce, por isso fica no fim.
            Text("Dia", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
            FaixaDias(dias, dia, aoEscolher = { diaEscolhido = it.toEpochDay(); inicio = null })

            if (definicoes.maxSeguidas > 1) {
                Text("Aulas", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                EscolhaSeguidas(definicoes.maxSeguidas, quantas) { quantas = it; inicio = null }
            }

            Text("Horário - ${diaCurto(dia)}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
            GrelhaBlocos(blocos, inicio, aoEscolher = { inicio = it }, colunas = 4)

            Text("Como fica", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
            Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !proposta, onClick = { proposta = false }, label = { Text("Marcada") })
                FilterChip(
                    selected = proposta,
                    onClick = { proposta = true },
                    label = { Text("O aluno confirma (${definicoes.prazoProposta} h)") },
                )
            }

            Text("Aluno", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
            if (estado.alunos.isEmpty()) {
                Text("Ainda não tens alunos.", style = MaterialTheme.typography.bodyMedium)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                estado.alunos.forEach { a ->
                    FilterChip(
                        selected = alunoId == a.aluno.uid,
                        onClick = { alunoId = a.aluno.uid },
                        label = { Text(a.aluno.nome) },
                    )
                }
            }
        }

        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val escolhido = inicio
                Text(
                    if (estado.copiaLocal != null) "Precisas de internet para marcar uma aula"
                    else if (alunoId != null && escolhido != null)
                        "${estado.nomeDoAluno(alunoId!!)} - ${dataEHora(escolhido)}" + if (quantas > 1) " ($quantas aulas)" else ""
                    else "Escolhe o aluno e o horário",
                    style = MaterialTheme.typography.titleSmall,
                )
                val aluno = alunoId
                if (aluno != null && escolhido != null) codigoNaHora(estado.exames, aluno, escolhido, quantas)?.let {
                    Text(
                        "Este aluno tem o exame de código às ${hora(it.inicio)}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
                Button(
                    shape = FormaBotao,
                    onClick = {
                        val a = alunoId
                        if (a != null && escolhido != null) {
                            aMarcar = true
                            aoMarcar(a, escolhido, quantas, proposta) { ok ->
                                aMarcar = false
                                if (ok) aoVoltar()
                            }
                        }
                    },
                    enabled = alunoId != null && escolhido != null && !aMarcar && !estado.aGravar && estado.copiaLocal == null,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                ) {
                    if (aMarcar) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    else Text(
                        when {
                            proposta && quantas == 1 -> "Propor aula"
                            proposta -> "Propor $quantas aulas"
                            quantas == 1 -> "Marcar aula"
                            else -> "Marcar $quantas aulas"
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
}
