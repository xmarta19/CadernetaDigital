package pt.cadernetadigital.app.ui.instrutor

import pt.cadernetadigital.app.ui.componentes.LocalDefinicoes
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.style.TextAlign
import pt.cadernetadigital.app.model.DURACAO_MAX
import pt.cadernetadigital.app.model.DURACAO_MIN
import pt.cadernetadigital.app.model.PASSO_DURACAO
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import pt.cadernetadigital.app.R
import pt.cadernetadigital.app.ui.theme.FormaBotao
import pt.cadernetadigital.app.ui.theme.coresAcaoPrincipal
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import pt.cadernetadigital.app.model.Competencias
import pt.cadernetadigital.app.model.competenciasATreinar
import pt.cadernetadigital.app.ui.componentes.BarraTopo
import pt.cadernetadigital.app.ui.componentes.CaixaErro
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
    var proxima by rememberSaveable { mutableStateOf<Long?>(null) }
    // Guarda que a próxima aula já foi pedida: se o ecrã rodar durante a confirmação, não a marca outra vez.
    var proximaPedida by rememberSaveable { mutableStateOf(false) }
    val definicoes = LocalDefinicoes.current
    val sugestoes = remember(ocupados, definicoes.horario) {
        HorarioEscola.proximosBlocosLivres(System.currentTimeMillis(), ocupados, horario = definicoes.horario)
    }

    LaunchedEffect(estado.guardada) {
        if (estado.guardada) {
            if (!proximaPedida) {
                proximaPedida = true
                proxima?.let(aoMarcarProxima)
            }
            delay(900.milliseconds) // tempo para ver a confirmação
            aoGuardar()
        }
    }

    // O gesto de voltar do Android (deslizar a partir da borda) fechava o ecrã e perdiam-se as notas.
    // Agora, se já há alguma coisa preenchida, pergunta antes de sair.
    val temDados = estado.notas.isNotEmpty() || estado.observacoes.isNotBlank()
    var confirmarSaida by remember { mutableStateOf(false) }
    val voltar = { if (temDados && !estado.guardada) confirmarSaida = true else aoVoltar() }
    BackHandler(enabled = temDados && !estado.guardada && !estado.aGuardar) { confirmarSaida = true }
    if (confirmarSaida) {
        AlertDialog(
            onDismissRequest = { confirmarSaida = false },
            title = { Text("Sair sem guardar?") },
            text = { Text("As notas desta aula ainda não foram guardadas e perdem-se.") },
            confirmButton = {
                TextButton(onClick = { confirmarSaida = false; aoVoltar() }) {
                    Text("Sair", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmarSaida = false }) { Text("Continuar a registar") } },
        )
    }

    // Duração fora das rápidas (45, 60, 90): mostra os botões de menos e mais.
    var outraDuracao by rememberSaveable { mutableStateOf(estado.duracaoMin !in definicoes.duracoes) }

    val aTreinar = item?.let { competenciasATreinar(it.prontidao).filter { t -> t.emFalta } }
        .orEmpty().map { it.competencia.id }.toSet()

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().imePadding()) {
        BarraTopo(
            "Registar aula",
            subtitulo = "${item?.aluno?.nome ?: "Aluno"} - ${dataEHora(viewModel.inicio)}",
            aoVoltar = voltar,
        )

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Spacer(Modifier.height(10.dp))
            Titulo("Duração")
            Escolhas(
                opcoes = definicoes.duracoes + OUTRA_DURACAO,
                escolhida = if (outraDuracao) OUTRA_DURACAO else estado.duracaoMin,
                texto = { if (it == OUTRA_DURACAO) "Outra" else "$it min" },
                aoEscolher = { min ->
                    outraDuracao = min == OUTRA_DURACAO
                    if (min != OUTRA_DURACAO) viewModel.escolherDuracao(min)
                },
                descricao = "Duração",
                emPilula = true,
            )
            if (outraDuracao) {
                AcertarDuracao(estado.duracaoMin ?: 60, viewModel::escolherDuracao)
            }

            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Titulo("Competências", Modifier.weight(1f))
                Text(
                    "${estado.notas.size} de 12 avaliadas",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            val (primeiro, resto) = Competencias.TODAS.partition { it.id in aTreinar }
            if (primeiro.isNotEmpty()) Titulo("A treinar")
            primeiro.forEach { c -> CartaoCompetencia(c.nome, c.id, estado.notas[c.id], aTreinar = true, viewModel::darNota) }
            if (primeiro.isNotEmpty()) Titulo("Outras competências")
            resto.forEach { c -> CartaoCompetencia(c.nome, c.id, estado.notas[c.id], aTreinar = false, viewModel::darNota) }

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
                Titulo("Marcar a próxima aula")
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
                    shape = FormaBotao,
                    colors = coresAcaoPrincipal(),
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
    ConfirmacaoGuardada(visivel = estado.guardada, modo = viewModel.modo)
    }
}

/** Confirmação curta depois de guardar: um visto que aparece a crescer, por cima do ecrã. */
@Composable
private fun ConfirmacaoGuardada(visivel: Boolean, modo: String) {
    AnimatedVisibility(visible = visivel, enter = fadeIn(), modifier = Modifier.fillMaxSize()) {
        val escala = remember { Animatable(0.6f) }
        LaunchedEffect(Unit) { escala.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 400f)) }
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
                .semantics { liveRegion = LiveRegionMode.Assertive },
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier
                        .size(88.dp)
                        .graphicsLayer { scaleX = escala.value; scaleY = escala.value }
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(R.drawable.ic_certo),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(44.dp),
                    )
                }
                Text("Aula guardada", style = MaterialTheme.typography.titleLarge)
                Text(
                    if (modo == "A") "Já está no servidor." else "Fica no telemóvel e é enviada quando houver rede.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Uma competência com as notas de 1 a 5. */
@Composable
private fun CartaoCompetencia(nome: String, id: Int, nota: Int?, aTreinar: Boolean, aoDarNota: (Int, Int) -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, if (aTreinar) AmbarClaroBorda else Contorno),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(nome, style = MaterialTheme.typography.titleSmall)
            Escolhas(
                opcoes = (1..5).toList(),
                escolhida = nota,
                texto = { it.toString() },
                aoEscolher = { aoDarNota(id, it) },
                descricao = nome,
                emPilula = false,
            )
        }
    }
}

private val AmbarClaroBorda = androidx.compose.ui.graphics.Color(0xFFF1C9B5)

@Composable
private fun Titulo(texto: String, modifier: Modifier = Modifier) {
    Text(texto, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary, modifier = modifier)
}

/** Valor do botão "Outra" na fila das durações (não é uma duração). */
private const val OUTRA_DURACAO = -1

/** Menos e mais para acertar a duração, de 15 em 15 minutos, entre 15 min e 4 h. */
@Composable
private fun AcertarDuracao(minutos: Int, aoMudar: (Int) -> Unit) {
    val vibracao = LocalHapticFeedback.current
    fun mudar(novo: Int) {
        vibracao.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        aoMudar(novo)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(
            onClick = { mudar(minutos - PASSO_DURACAO) },
            enabled = minutos - PASSO_DURACAO >= DURACAO_MIN,
            shape = FormaBotao,
            modifier = Modifier.size(56.dp, 48.dp).semantics { contentDescription = "Menos 15 minutos" },
            contentPadding = PaddingValues(0.dp),
        ) { Icon(painterResource(R.drawable.ic_menos), contentDescription = null) }
        Text(
            formatarDuracao(minutos),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
        )
        OutlinedButton(
            onClick = { mudar(minutos + PASSO_DURACAO) },
            enabled = minutos + PASSO_DURACAO <= DURACAO_MAX,
            shape = FormaBotao,
            modifier = Modifier.size(56.dp, 48.dp).semantics { contentDescription = "Mais 15 minutos" },
            contentPadding = PaddingValues(0.dp),
        ) { Icon(painterResource(R.drawable.ic_mais), contentDescription = null) }
    }
}

/** 75 -> "1 h 15 min", 45 -> "45 min", 120 -> "2 h". */
private fun formatarDuracao(minutos: Int): String {
    val h = minutos / 60
    val m = minutos % 60
    return when {
        h == 0 -> "$m min"
        m == 0 -> "$h h"
        else -> "$h h $m min"
    }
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
    val forma = if (emPilula) RoundedCornerShape(12.dp) else RoundedCornerShape(10.dp)
    val vibracao = LocalHapticFeedback.current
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
                    .selectable(selected = sel, role = Role.RadioButton, onClick = {
                        vibracao.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        aoEscolher(opcao)
                    })
                    .semantics { contentDescription = "$descricao: ${texto(opcao)}" },
            ) {
                Text(texto(opcao), style = MaterialTheme.typography.labelLarge, color = corTexto)
            }
        }
    }
}
