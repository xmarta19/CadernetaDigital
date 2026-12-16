package pt.cadernetadigital.app.ui.instrutor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import pt.cadernetadigital.app.model.MudancasTeorica
import pt.cadernetadigital.app.ui.componentes.BarraTopo
import pt.cadernetadigital.app.ui.componentes.CaixaErro
import pt.cadernetadigital.app.ui.horarioTeorica
import pt.cadernetadigital.app.ui.theme.FormaBotao
import pt.cadernetadigital.app.ui.theme.coresAcaoPrincipal
import kotlinx.coroutines.delay
import java.text.Normalizer
import kotlin.time.Duration.Companion.milliseconds

private fun semAcentos(texto: String) =
    Normalizer.normalize(texto, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase()

/**
 * Presenças e sumário de uma aula teórica. Qualquer aluno da escola pode ter ido.
 * As presenças só se marcam depois de a aula começar; o sumário pode escrever-se antes.
 */
@Composable
fun TeoricaScreen(
    estado: InstrutorEstado,
    teoricaId: String,
    aoVoltar: () -> Unit,
    aoGuardar: (mudancas: MudancasTeorica, total: Int) -> Unit,
) {
    val teorica = estado.teoricas.firstOrNull { it.id == teoricaId }
    if (teorica == null) {
        Column(Modifier.fillMaxSize()) {
            BarraTopo("Aula teórica", aoVoltar = aoVoltar)
            CaixaErro("Não foi possível abrir esta aula.", Modifier.padding(16.dp))
        }
        return
    }
    // O que estava marcado ao abrir: ao guardar só se mandam as mudanças, para não apagar as de outra pessoa.
    val inicial = rememberSaveable(teoricaId) { teorica.presencas }
    val sumarioInicial = rememberSaveable(teoricaId) { teorica.sumario }
    var presentes by rememberSaveable(teoricaId) { mutableStateOf(teorica.presencas) }
    var sumario by rememberSaveable(teoricaId) { mutableStateOf(teorica.sumario) }
    var procura by rememberSaveable { mutableStateOf("") }
    var aGuardar by remember { mutableStateOf(false) }
    // Ativa as presenças à hora de início, mesmo com o ecrã já aberto.
    var agora by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(teorica.inicio) {
        val falta = teorica.inicio - System.currentTimeMillis()
        if (falta > 0) delay(falta.milliseconds)
        agora = System.currentTimeMillis()
    }
    val comecou = teorica.inicio <= agora
    // Alunos ativos, e os desativados que já estavam marcados (para não se perderem ao guardar).
    val alunos = estado.nomes.filter { it.ativo || it.uid in presentes }
        .filter { procura.isBlank() || semAcentos(it.nome).contains(semAcentos(procura.trim())) }

    Column(Modifier.fillMaxSize().imePadding()) {
        BarraTopo("Aula teórica", subtitulo = horarioTeorica(teorica), aoVoltar = aoVoltar)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp)) {
            item {
                Text(teorica.tema, style = MaterialTheme.typography.titleLarge.copy(lineBreak = LineBreak.Heading))
                Text(
                    "Sumário",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = 16.dp, bottom = 6.dp),
                )
                OutlinedTextField(
                    value = sumario,
                    onValueChange = { sumario = it.take(1000) },
                    minLines = 2,
                    shape = MaterialTheme.shapes.small,
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "Presenças",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = 20.dp, bottom = 6.dp),
                )
                if (!comecou) {
                    Text(
                        "As presenças marcam-se quando a aula começar.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                OutlinedTextField(
                    value = procura,
                    onValueChange = { procura = it },
                    placeholder = { Text("Procurar aluno") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                    ),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                )
                if (alunos.isEmpty()) {
                    Text(
                        if (estado.nomes.isEmpty()) "Ainda não há alunos para mostrar." else "Nenhum aluno com esse nome.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            items(alunos, key = { it.uid }) { a ->
                val marcado = a.uid in presentes
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clickable(enabled = comecou, role = Role.Checkbox) {
                            presentes = if (marcado) presentes - a.uid else presentes + a.uid
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = marcado, onCheckedChange = null, enabled = comecou)
                    Text(a.nome, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 8.dp))
                }
                HorizontalDivider()
            }
        }

        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    shape = FormaBotao,
                    colors = coresAcaoPrincipal(),
                    enabled = !aGuardar,
                    onClick = {
                        aGuardar = true
                        val final = presentes.toSet()
                        val mudancas = MudancasTeorica(
                            adicionar = final - inicial.toSet(),
                            remover = inicial.toSet() - final,
                            sumario = sumario.trim().takeIf { it != sumarioInicial },
                        )
                        aoGuardar(mudancas, final.size)
                    },
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                ) {
                    Text(
                        when (presentes.size) {
                            0 -> "Guardar"
                            1 -> "Guardar, 1 presença"
                            else -> "Guardar, ${presentes.size} presenças"
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
}
