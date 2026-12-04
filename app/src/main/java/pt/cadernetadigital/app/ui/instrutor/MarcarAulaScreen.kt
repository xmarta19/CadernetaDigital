package pt.cadernetadigital.app.ui.instrutor

import pt.cadernetadigital.app.ui.componentes.LocalDefinicoes
import androidx.compose.foundation.layout.Arrangement
import pt.cadernetadigital.app.ui.theme.FormaBotao
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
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
import pt.cadernetadigital.app.ui.componentes.BarraTopo
import pt.cadernetadigital.app.ui.componentes.EscolhaSeguidas
import pt.cadernetadigital.app.ui.componentes.blocosParaMarcar
import pt.cadernetadigital.app.ui.componentes.FaixaDias
import pt.cadernetadigital.app.ui.componentes.GrelhaBlocos
import pt.cadernetadigital.app.ui.componentes.diaCurto
import pt.cadernetadigital.app.ui.dataEHora
import java.time.Instant
import java.time.LocalDate

/** Marcar uma aula na agenda do instrutor: aluno, dia e bloco livre. Fica logo marcada. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MarcarAulaScreen(
    estado: InstrutorEstado,
    alunoInicial: String?,
    inicioInicial: Long?,
    aoMarcar: (alunoId: String, inicio: Long, quantas: Int, depois: (Boolean) -> Unit) -> Unit,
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
    val dia = LocalDate.ofEpochDay(diaEscolhido).takeIf { it in dias } ?: dias.first()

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
                    if (alunoId != null && escolhido != null)
                        "${estado.nomeDoAluno(alunoId!!)} - ${dataEHora(escolhido)}" + if (quantas > 1) " ($quantas aulas)" else ""
                    else "Escolhe o aluno e o horário",
                    style = MaterialTheme.typography.titleSmall,
                )
                Button(
                    shape = FormaBotao,
                    onClick = {
                        val a = alunoId
                        if (a != null && escolhido != null) {
                            aMarcar = true
                            aoMarcar(a, escolhido, quantas) { ok ->
                                aMarcar = false
                                if (ok) aoVoltar()
                            }
                        }
                    },
                    enabled = alunoId != null && escolhido != null && !aMarcar,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                ) {
                    if (aMarcar) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    else Text(if (quantas == 1) "Marcar aula" else "Marcar $quantas aulas", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
