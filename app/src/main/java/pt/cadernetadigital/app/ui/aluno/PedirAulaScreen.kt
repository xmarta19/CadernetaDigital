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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pt.cadernetadigital.app.model.HorarioEscola
import pt.cadernetadigital.app.ui.componentes.BarraTopo
import pt.cadernetadigital.app.ui.componentes.Bloco
import pt.cadernetadigital.app.ui.componentes.FaixaDias
import pt.cadernetadigital.app.ui.componentes.GrelhaBlocos
import pt.cadernetadigital.app.ui.componentes.diaCurto
import pt.cadernetadigital.app.ui.dataEHora
import java.time.LocalDate

/** O aluno escolhe um bloco livre do seu instrutor. O pedido fica à espera de confirmação. */
@Composable
fun PedirAulaScreen(estado: AlunoEstado, aoPedir: (inicio: Long, depois: (Boolean) -> Unit) -> Unit, aoVoltar: () -> Unit) {
    val agora = System.currentTimeMillis()
    val horario = LocalDefinicoes.current.horario
    val dias = HorarioEscola.proximosDiasAbertos(LocalDate.now(HorarioEscola.ZONA), 6, horario)
    var diaEscolhido by rememberSaveable { mutableStateOf(dias.first().toEpochDay()) }
    var inicio by rememberSaveable { mutableStateOf<Long?>(null) }
    // remember e não rememberSaveable: ao rodar o ecrã, o pedido em curso já não consegue desligar este estado.
    var aEnviar by remember { mutableStateOf(false) }
    // Se o dia guardado já passou (ecrã aberto de um dia para o outro), volta ao primeiro.
    val dia = LocalDate.ofEpochDay(diaEscolhido).takeIf { it in dias } ?: dias.first()

    val blocos = HorarioEscola.horasDoDia(dia, horario).map { h ->
        val i = HorarioEscola.inicioDoBloco(dia, h)
        Bloco(i, "%02d:00".format(h), ocupado = i in estado.ocupados || i <= agora)
    }

    Column(Modifier.fillMaxSize()) {
        BarraTopo("Pedir aula", subtitulo = "Com o teu instrutor, em blocos de 1 hora", aoVoltar = aoVoltar)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FaixaDias(dias, dia, aoEscolher = { diaEscolhido = it.toEpochDay(); inicio = null })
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
                    if (escolhido != null) "Pedido: ${dataEHora(escolhido)}" else "Escolhe um horário livre",
                    style = MaterialTheme.typography.titleSmall,
                )
                Button(
                    shape = FormaBotao,
                    colors = coresAcaoPrincipal(),
                    onClick = {
                        if (escolhido != null) {
                            aEnviar = true
                            aoPedir(escolhido) { ok ->
                                aEnviar = false
                                if (ok) aoVoltar()
                            }
                        }
                    },
                    enabled = escolhido != null && !aEnviar,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                ) {
                    if (aEnviar) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    else Text("Enviar pedido", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
