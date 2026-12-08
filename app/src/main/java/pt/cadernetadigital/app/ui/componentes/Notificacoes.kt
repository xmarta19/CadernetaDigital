package pt.cadernetadigital.app.ui.componentes

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import pt.cadernetadigital.app.CadernetaApp
import pt.cadernetadigital.app.notificacoes.Avisador
import pt.cadernetadigital.app.notificacoes.Escolhas
import pt.cadernetadigital.app.notificacoes.TipoEvento
import pt.cadernetadigital.app.ui.theme.Contorno
import pt.cadernetadigital.app.ui.theme.LaranjaTexto
import pt.cadernetadigital.app.notificacoes.VerificarWorker

/**
 * Liga as notificações de quem tem sessão: pede a permissão uma vez e verifica a agenda
 * sempre que [chaves] mudam (com a app aberta, a mudança fica vista e não volta a avisar).
 * Um toque numa notificação chama [aoAbrirPrincipal].
 */
@Composable
fun LigarNotificacoes(vararg chaves: Any?, aoAbrirPrincipal: () -> Unit) {
    val ctx = LocalContext.current
    val container = (ctx.applicationContext as CadernetaApp).container
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val abrir by rememberUpdatedState(aoAbrirPrincipal)

    LaunchedEffect(Unit) {
        VerificarWorker.iniciar(ctx)
        if (Build.VERSION.SDK_INT >= 33 && !container.preferencias.pediuNotificacoes && !Avisador.ligadas(ctx)) {
            container.preferencias.pediuNotificacoes = true
            pedir.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    LaunchedEffect(*chaves) {
        delay(2.seconds)
        VerificarWorker.agora(ctx)
    }
    LaunchedEffect(Unit) {
        container.abrirPrincipal.collect { abrir() }
    }
}

private val NOMES_ALUNO = mapOf(24 * 60 to "1 dia", 3 * 60 to "3 h", 60 to "1 h")
private val NOMES_INSTRUTOR = mapOf(15 to "15 min", 30 to "30 min", 60 to "1 h")

private val EVENTOS_ALUNO = listOf(
    TipoEvento.PROPOSTA_NOVA to "Propostas novas",
    TipoEvento.AULA_MARCADA to "Aulas marcadas",
    TipoEvento.RECUSA to "Recusas e cancelamentos",
)
private val EVENTOS_INSTRUTOR = listOf(
    TipoEvento.PEDIDO_NOVO to "Pedidos novos",
    TipoEvento.RESPOSTA to "Respostas às propostas",
    TipoEvento.POR_REGISTAR to "Aulas por registar",
)

/** Escolhas das notificações, no Perfil do aluno e nas Definições do instrutor. */
@Composable
fun CartaoNotificacoes(instrutor: Boolean) {
    val ctx = LocalContext.current
    val prefs = (ctx.applicationContext as CadernetaApp).container.preferencias
    var escolhas by remember { mutableStateOf(prefs.escolhas(instrutor)) }
    var ligadas by remember { mutableStateOf(Avisador.ligadas(ctx)) }
    LifecycleResumeEffect(Unit) {
        ligadas = Avisador.ligadas(ctx)
        onPauseOrDispose { }
    }
    val mudar = { e: Escolhas ->
        escolhas = e
        prefs.guardarEscolhas(e)
        VerificarWorker.agora(ctx)
    }
    val nomes = if (instrutor) NOMES_INSTRUTOR else NOMES_ALUNO
    val opcoes = nomes.keys.toList<Int?>() + null

    Cartao(Modifier.fillMaxWidth()) {
        Text("Notificações", style = MaterialTheme.typography.titleMedium)
        if (!ligadas) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Desligadas no telemóvel",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LaranjaTexto,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = {
                    ctx.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName),
                    )
                }) { Text("Ativar") }
            }
        }
        Text("Lembrete antes da aula", style = MaterialTheme.typography.bodyMedium)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            opcoes.forEachIndexed { i, minutos ->
                SegmentedButton(
                    selected = escolhas.antecedenciaMin == minutos,
                    onClick = { mudar(escolhas.copy(antecedenciaMin = minutos)) },
                    shape = SegmentedButtonDefaults.itemShape(i, opcoes.size),
                    icon = {},
                ) { Text(nomes[minutos] ?: "Não", maxLines = 1) }
            }
        }
        if (instrutor) {
            LinhaInterruptor("Só a primeira aula do dia", escolhas.soPrimeiraDoDia, ativo = escolhas.antecedenciaMin != null) {
                mudar(escolhas.copy(soPrimeiraDoDia = it))
            }
        }
        HorizontalDivider(color = Contorno)
        (if (instrutor) EVENTOS_INSTRUTOR else EVENTOS_ALUNO).forEach { (tipo, texto) ->
            LinhaInterruptor(texto, escolhas.liga(tipo)) { liga ->
                mudar(escolhas.copy(desligados = if (liga) escolhas.desligados - tipo else escolhas.desligados + tipo))
            }
        }
    }
}

@Composable
private fun LinhaInterruptor(texto: String, ligado: Boolean, ativo: Boolean = true, aoMudar: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = ligado, enabled = ativo, role = Role.Switch, onValueChange = aoMudar),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            texto,
            style = MaterialTheme.typography.bodyMedium,
            color = if (ativo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = ligado, onCheckedChange = null, enabled = ativo)
    }
}
