package pt.cadernetadigital.app.ui.aluno

import pt.cadernetadigital.app.ui.componentes.LocalDefinicoes
import androidx.compose.foundation.layout.Arrangement
import pt.cadernetadigital.app.ui.theme.FormaBotao
import pt.cadernetadigital.app.ui.theme.coresAcaoPrincipal
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import java.time.LocalDate

/** O aluno escolhe um bloco livre do seu instrutor. O pedido fica à espera de confirmação. */
@Composable
fun PedirAulaScreen(
    estado: AlunoEstado,
    aoPedir: (inicio: Long, quantas: Int, depois: (Boolean) -> Unit) -> Unit,
    aoVoltar: () -> Unit,
) {
    val agora = System.currentTimeMillis()
    val definicoes = LocalDefinicoes.current
    val horario = definicoes.horario
    val dias = HorarioEscola.proximosDiasAbertos(LocalDate.now(HorarioEscola.ZONA), 6, horario)
    var diaEscolhido by rememberSaveable { mutableLongStateOf(dias.first().toEpochDay()) }
    var inicio by rememberSaveable { mutableStateOf<Long?>(null) }
    // remember e não rememberSaveable: ao rodar o ecrã, o pedido em curso já não consegue desligar este estado.
    var aEnviar by remember { mutableStateOf(false) }
    var quantas by rememberSaveable { mutableIntStateOf(1) }
    // Se o dia guardado já passou (ecrã aberto de um dia para o outro), volta ao primeiro.
    val dia = LocalDate.ofEpochDay(diaEscolhido).takeIf { it in dias } ?: dias.first()

    val blocos = blocosParaMarcar(dia, horario, estado.ocupados, agora, quantas)

    Column(Modifier.fillMaxSize()) {
        BarraTopo("Pedir aula", aoVoltar = aoVoltar)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FaixaDias(dias, dia, aoEscolher = { diaEscolhido = it.toEpochDay(); inicio = null })
            EscolhaSeguidas(definicoes.maxSeguidas, quantas) { quantas = it; inicio = null }
            Text(
                "Horários - ${diaCurto(dia)}",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            GrelhaBlocos(blocos, inicio, aoEscolher = { inicio = it })
        }
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val escolhido = inicio
                Text(
                    if (estado.copiaLocal != null) "Precisas de internet para pedir uma aula"
                    else if (escolhido != null) "Pedido: ${dataEHora(escolhido)}" + (if (quantas > 1) " ($quantas aulas)" else "")
                    else "Escolhe um horário livre",
                    style = MaterialTheme.typography.titleSmall,
                )
                if (escolhido != null) codigoNaHora(estado.exames, estado.aluno?.uid.orEmpty(), escolhido, quantas)?.let {
                    Text(
                        "Tens o exame de código às ${hora(it.inicio)}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
                Button(
                    shape = FormaBotao,
                    colors = coresAcaoPrincipal(),
                    onClick = {
                        if (escolhido != null) {
                            aEnviar = true
                            aoPedir(escolhido, quantas) { ok ->
                                aEnviar = false
                                if (ok) aoVoltar()
                            }
                        }
                    },
                    enabled = escolhido != null && !aEnviar && !estado.aGravar && estado.copiaLocal == null,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                ) {
                    if (aEnviar) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    else Text("Enviar pedido", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
