package pt.cadernetadigital.app.ui.instrutor

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import pt.cadernetadigital.app.model.HorarioEscola
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import pt.cadernetadigital.app.model.Competencias
import pt.cadernetadigital.app.model.DURACOES_AULA
import pt.cadernetadigital.app.model.competenciasATreinar
import pt.cadernetadigital.app.ui.componentes.BarraTopo
import pt.cadernetadigital.app.ui.componentes.CaixaErro
import pt.cadernetadigital.app.ui.componentes.Chip
import pt.cadernetadigital.app.ui.componentes.TipoChip
import pt.cadernetadigital.app.ui.dataEHora
import pt.cadernetadigital.app.ui.theme.Contorno
import pt.cadernetadigital.app.ui.theme.ContornoForte

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RegistarAulaScreen(
    item: AlunoComAulas?,
    ocupados: Set<Long>,
    aoVoltar: () -> Unit,
    aoGuardar: () -> Unit,
    aoMarcarProxima: (inicio: Long) -> Unit,
    viewModel: RegistarAulaViewModel = viewModel(factory = RegistarAulaViewModel.Factory),
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val contexto = LocalContext.current
    var proxima by rememberSaveable { mutableStateOf<Long?>(null) }
    val sugestoes = remember(ocupados) { HorarioEscola.proximosBlocosLivres(System.currentTimeMillis(), ocupados) }

    LaunchedEffect(estado.guardada) {
        if (estado.guardada) {
            Toast.makeText(contexto, "Aula guardada", Toast.LENGTH_SHORT).show()
            proxima?.let(aoMarcarProxima)
            aoGuardar()
        }
    }

    val aTreinar = item?.let { competenciasATreinar(it.prontidao).filter { t -> t.emFalta } }
        .orEmpty().map { it.competencia.id }.toSet()

    Column(Modifier.fillMaxSize().imePadding()) {
        BarraTopo(
            "Registar aula",
            subtitulo = "${item?.aluno?.nome ?: "Aluno"} - ${dataEHora(viewModel.inicio)}",
            aoVoltar = aoVoltar,
        )

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Titulo("Duração")
            Escolhas(
                opcoes = DURACOES_AULA,
                escolhida = estado.duracaoMin,
                texto = { "$it min" },
                aoEscolher = viewModel::escolherDuracao,
                descricao = "Duração",
                emPilula = true,
            )

            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Titulo("Competências", Modifier.weight(1f))
                Text(
                    if (estado.notas.size == 1) "1 avaliada" else "${estado.notas.size} avaliadas",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                "Só as competências tocadas ficam gravadas",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Competencias.TODAS.forEach { c ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, Contorno),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(c.nome, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            if (c.id in aTreinar) Chip("A treinar", TipoChip.AVISO)
                        }
                        Escolhas(
                            opcoes = (1..5).toList(),
                            escolhida = estado.notas[c.id],
                            texto = { it.toString() },
                            aoEscolher = { viewModel.darNota(c.id, it) },
                            descricao = c.nome,
                            emPilula = false,
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            Titulo("Observações (opcional)")
            OutlinedTextField(
                value = estado.observacoes,
                onValueChange = viewModel::mudarObservacoes,
                minLines = 3,
                placeholder = { Text("Ex.: rotundas melhor, treinar a saída pela direita") },
                shape = MaterialTheme.shapes.small,
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                ),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Observações" },
            )

            if (sugestoes.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Titulo("Marcar a próxima aula (opcional)")
                Text(
                    "Primeiros horários livres na tua agenda",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    sugestoes.forEach { s ->
                        FilterChip(
                            selected = proxima == s,
                            onClick = { proxima = if (proxima == s) null else s },
                            label = { Text(dataEHora(s)) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                estado.erro?.let { CaixaErro(it) }
                Button(
                    onClick = { viewModel.guardar(item?.aulas.orEmpty()) },
                    enabled = !estado.aGuardar,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                ) {
                    if (estado.aGuardar) {
                        CircularProgressIndicator(
                            Modifier.size(22.dp),
                            strokeWidth = 2.5.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Text("Guardar aula", style = MaterialTheme.typography.titleMedium)
                    }
                }
                Text(
                    if (viewModel.modo == "A") "Modo A: grava direto no servidor. Sem rede não grava."
                    else "Modo B: fica no telemóvel e sincroniza quando houver rede.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }
    }
}

@Composable
private fun Titulo(texto: String, modifier: Modifier = Modifier) {
    Text(texto, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary, modifier = modifier)
}

/**
 * Fila de botões em que só um fica escolhido (duração ou nota de 1 a 5).
 * Cada botão tem pelo menos 44 dp de altura, para se tocar bem dentro do carro.
 */
@Composable
private fun <T> Escolhas(
    opcoes: List<T>,
    escolhida: T?,
    texto: (T) -> String,
    aoEscolher: (T) -> Unit,
    descricao: String,
    emPilula: Boolean,
) {
    val forma = if (emPilula) RoundedCornerShape(50) else RoundedCornerShape(10.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .selectableGroup()
            .then(
                if (emPilula) Modifier
                else Modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(3.dp),
            ),
        horizontalArrangement = Arrangement.spacedBy(if (emPilula) 8.dp else 3.dp),
    ) {
        opcoes.forEach { opcao ->
            val sel = opcao == escolhida
            val fundo = when {
                sel && emPilula -> MaterialTheme.colorScheme.primaryContainer
                sel -> MaterialTheme.colorScheme.primary
                emPilula -> MaterialTheme.colorScheme.surface
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
            val corTexto = when {
                sel && emPilula -> MaterialTheme.colorScheme.onPrimaryContainer
                sel -> MaterialTheme.colorScheme.onPrimary
                else -> MaterialTheme.colorScheme.onSurface
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(forma)
                    .background(fundo)
                    .then(
                        if (emPilula) Modifier.border(
                            if (sel) 1.5.dp else 1.dp,
                            if (sel) MaterialTheme.colorScheme.primary else ContornoForte,
                            forma,
                        ) else Modifier,
                    )
                    .selectable(selected = sel, role = Role.RadioButton, onClick = { aoEscolher(opcao) })
                    .semantics { contentDescription = "$descricao: ${texto(opcao)}" },
            ) {
                Text(texto(opcao), style = MaterialTheme.typography.labelLarge, color = corTexto)
            }
        }
    }
}
