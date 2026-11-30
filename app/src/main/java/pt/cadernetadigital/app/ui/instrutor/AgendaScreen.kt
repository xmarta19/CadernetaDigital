package pt.cadernetadigital.app.ui.instrutor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import pt.cadernetadigital.app.R
import pt.cadernetadigital.app.model.EstadoMarcacao
import pt.cadernetadigital.app.model.HorarioEscola
import pt.cadernetadigital.app.model.Marcacao
import pt.cadernetadigital.app.ui.componentes.Chip
import pt.cadernetadigital.app.ui.componentes.FaixaDias
import pt.cadernetadigital.app.ui.componentes.TipoChip
import pt.cadernetadigital.app.ui.componentes.diaCurto
import pt.cadernetadigital.app.ui.dataEHora
import pt.cadernetadigital.app.ui.theme.AmbarClaro
import pt.cadernetadigital.app.ui.theme.AmbarTexto
import java.time.Instant
import pt.cadernetadigital.app.ui.theme.Contorno
import pt.cadernetadigital.app.ui.theme.ContornoForte
import java.time.LocalDate

/** Agenda do instrutor: os blocos de um dia, com as aulas marcadas, os pedidos e os livres. */
@Composable
fun AgendaScreen(
    estado: InstrutorEstado,
    aoMarcar: (inicio: Long?) -> Unit,
    aoAbrirFicha: (alunoId: String) -> Unit,
    aoRegistar: (Marcacao) -> Unit,
    aoAceitar: (Marcacao) -> Unit,
    aoCancelar: (Marcacao) -> Unit,
) {
    val hoje = LocalDate.now(HorarioEscola.ZONA)
    val dias = HorarioEscola.proximosDiasAbertos(hoje, 6)
    var diaEscolhido by rememberSaveable { mutableStateOf(dias.first().toEpochDay()) }
    val dia = LocalDate.ofEpochDay(diaEscolhido)
    val agora = System.currentTimeMillis()
    val porInicio = estado.marcacoes.associateBy { it.inicio }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Olá, ${estado.instrutor?.nome.orEmpty().substringBefore(' ')}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(diaCurto(dia), style = MaterialTheme.typography.headlineLarge)
            }
            Button(onClick = { aoMarcar(null) }) {
                Icon(painterResource(R.drawable.ic_mais), contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Marcar")
            }
        }

        val pedidos = estado.pedidosPorResponder
        val diasComPedidos = pedidos.map { Instant.ofEpochMilli(it.inicio).atZone(HorarioEscola.ZONA).toLocalDate() }.toSet()

        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FaixaDias(dias, dia, aoEscolher = { diaEscolhido = it.toEpochDay() }, comAviso = diasComPedidos)
            AvisosSincronizacao(estado)
        }

        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (pedidos.isNotEmpty()) {
                CartaoPedidos(
                    estado,
                    pedidos,
                    aoVerDia = { m ->
                        diaEscolhido = Instant.ofEpochMilli(m.inicio).atZone(HorarioEscola.ZONA).toLocalDate().toEpochDay()
                    },
                    aoAceitar = aoAceitar,
                    aoCancelar = aoCancelar,
                )
            }
            val horas = HorarioEscola.horasDoDia(dia)
            var algum = false
            horas.forEach { hora ->
                val inicio = HorarioEscola.inicioDoBloco(dia, hora)
                val m = porInicio[inicio]
                val textoHora = "%02d:00".format(hora)
                when {
                    m != null -> {
                        algum = true
                        LinhaHora(textoHora) { CartaoMarcacao(estado, m, aoAbrirFicha, aoRegistar, aoAceitar, aoCancelar) }
                    }
                    inicio > agora -> {
                        algum = true
                        LinhaHora(textoHora) {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.background,
                                border = BorderStroke(1.dp, ContornoForte),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(role = Role.Button, onClickLabel = "Marcar aula às $textoHora") { aoMarcar(inicio) },
                            ) {
                                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("Livre", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                                    Text("+ Marcar", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
            if (!algum) {
                Text(
                    "Não há mais aulas nem horários livres neste dia.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** Todos os pedidos dos alunos por responder, de qualquer dia, no topo da agenda. */
@Composable
private fun CartaoPedidos(
    estado: InstrutorEstado,
    pedidos: List<Marcacao>,
    aoVerDia: (Marcacao) -> Unit,
    aoAceitar: (Marcacao) -> Unit,
    aoCancelar: (Marcacao) -> Unit,
) {
    Surface(color = AmbarClaro, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                if (pedidos.size == 1) "1 pedido de aula por responder" else "${pedidos.size} pedidos de aula por responder",
                style = MaterialTheme.typography.titleMedium,
                color = AmbarTexto,
            )
            pedidos.forEach { m ->
                Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(
                            Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Ver o dia") { aoVerDia(m) },
                        ) {
                            Text(estado.nomeDoAluno(m.alunoId), style = MaterialTheme.typography.titleSmall)
                            Text(
                                dataEHora(m.inicio),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { aoAceitar(m) }, modifier = Modifier.weight(1f)) { Text("Aceitar") }
                            OutlinedButton(onClick = { aoCancelar(m) }, modifier = Modifier.weight(1f)) { Text("Recusar") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LinhaHora(hora: String, conteudo: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.Top) {
        Text(
            hora,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(52.dp).padding(top = 14.dp),
        )
        Column(Modifier.weight(1f)) { conteudo() }
    }
}

@Composable
private fun CartaoMarcacao(
    estado: InstrutorEstado,
    m: Marcacao,
    aoAbrirFicha: (String) -> Unit,
    aoRegistar: (Marcacao) -> Unit,
    aoAceitar: (Marcacao) -> Unit,
    aoCancelar: (Marcacao) -> Unit,
) {
    val nome = estado.nomeDoAluno(m.alunoId)
    val registada = estado.registada(m)
    val pedido = m.estado == EstadoMarcacao.PEDIDA

    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (pedido) AmbarClaro else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, Contorno),
        modifier = Modifier.fillMaxWidth().alpha(if (registada) 0.7f else 1f),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    nome,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(role = Role.Button, onClickLabel = "Abrir ficha") { aoAbrirFicha(m.alunoId) },
                )
                when {
                    registada -> Chip("Aula registada", TipoChip.PRINCIPAL)
                    pedido -> Chip("Pedido do aluno", TipoChip.AVISO)
                    else -> Chip("Marcada")
                }
            }
            when {
                registada -> Unit
                pedido -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { aoAceitar(m) }, modifier = Modifier.weight(1f)) { Text("Aceitar") }
                    OutlinedButton(onClick = { aoCancelar(m) }, modifier = Modifier.weight(1f)) { Text("Recusar") }
                }
                else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { aoAbrirFicha(m.alunoId) }, modifier = Modifier.weight(1f)) { Text("Ver ficha") }
                    Button(onClick = { aoRegistar(m) }, modifier = Modifier.weight(1f)) { Text("Registar aula") }
                }
            }
            if (!registada && !pedido) {
                TextButton(onClick = { aoCancelar(m) }, modifier = Modifier.align(Alignment.End)) {
                    Text("Cancelar marcação", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
