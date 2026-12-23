package pt.cadernetadigital.app.ui.instrutor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import pt.cadernetadigital.app.model.RegistoRecusado
import pt.cadernetadigital.app.ui.PAUSA_TOQUE
import pt.cadernetadigital.app.ui.dataEHora
import pt.cadernetadigital.app.ui.theme.Contorno
import pt.cadernetadigital.app.ui.theme.FormaBotao

/** As aulas que as regras não aceitaram: enviar outra vez ou apagar. */
@Composable
fun JanelaRecusados(
    estado: InstrutorEstado,
    aoRepetir: (RegistoRecusado, comHoraDeAgora: Boolean) -> Unit,
    aoApagar: (RegistoRecusado) -> Unit,
    aoFechar: () -> Unit,
) {
    var porApagar by remember { mutableStateOf<RegistoRecusado?>(null) }
    // Quando uma aula sai, a de baixo sobe: o segundo toque não pode cair nela.
    var ativos by remember { mutableStateOf(false) }
    LaunchedEffect(estado.recusados) {
        if (estado.recusados.isEmpty()) aoFechar()
        ativos = false
        delay(PAUSA_TOQUE)
        ativos = true
    }
    fun nome(r: RegistoRecusado) = r.aula?.let { estado.nomeDoAluno(it.alunoId) } ?: "Aula teórica"

    porApagar?.let { r ->
        AlertDialog(
            onDismissRequest = { porApagar = null },
            title = { Text("Apagar esta aula?") },
            text = {
                Text("${nome(r)} - ${dataEHora(r.inicio)}. " + if (r.aula != null) "As notas perdem-se." else "As presenças perdem-se.")
            },
            confirmButton = {
                TextButton(onClick = { aoApagar(r); porApagar = null }) { Text("Apagar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { porApagar = null }) { Text("Voltar") } },
        )
        return
    }
    AlertDialog(
        onDismissRequest = aoFechar,
        title = { Text(if (estado.recusados.size == 1) "Aula não aceite" else "Aulas não aceites") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                estado.recusados.forEach { r ->
                    val comHoraDeAgora = r.precisaDeHora(System.currentTimeMillis())
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, Contorno),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp)) {
                            Text(nome(r), style = MaterialTheme.typography.titleSmall)
                            Text(
                                dataEHora(r.inicio),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                            Button(
                                shape = FormaBotao,
                                onClick = { aoRepetir(r, comHoraDeAgora) },
                                enabled = ativos,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    if (comHoraDeAgora) "Enviar com a hora de agora" else "Tentar outra vez",
                                    textAlign = TextAlign.Center,
                                )
                            }
                            TextButton(
                                shape = FormaBotao,
                                onClick = { porApagar = r },
                                enabled = ativos,
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Apagar", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = aoFechar) { Text("Fechar") } },
    )
}
