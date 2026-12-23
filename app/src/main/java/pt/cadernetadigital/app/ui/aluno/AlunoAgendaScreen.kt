package pt.cadernetadigital.app.ui.aluno

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Tab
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import java.time.Instant
import pt.cadernetadigital.app.R
import pt.cadernetadigital.app.model.EstadoMarcacao
import pt.cadernetadigital.app.model.HorarioEscola
import pt.cadernetadigital.app.model.Marcacao
import pt.cadernetadigital.app.model.ResultadoExame
import pt.cadernetadigital.app.model.grupoSeguido
import pt.cadernetadigital.app.model.tentativa
import pt.cadernetadigital.app.ui.componentes.CaixaErro
import pt.cadernetadigital.app.ui.componentes.Cartao
import pt.cadernetadigital.app.ui.componentes.Chip
import pt.cadernetadigital.app.ui.componentes.TipoChip
import pt.cadernetadigital.app.ui.dataCurta
import pt.cadernetadigital.app.ui.dataEHora
import pt.cadernetadigital.app.ui.theme.FormaBotao
import pt.cadernetadigital.app.ui.theme.Laranja
import pt.cadernetadigital.app.ui.theme.coresAcaoPrincipal

/** Agenda do aluno: aulas práticas (próximas e anteriores) e aulas teóricas. */
@Composable
fun AlunoAgendaScreen(
    estado: AlunoEstado,
    aoPedir: () -> Unit,
    aoCancelarPedido: (Marcacao) -> Unit,
    aoAceitarProposta: (Marcacao) -> Unit,
    aoRecusarProposta: (Marcacao) -> Unit,
) {
    var proximas by rememberSaveable { mutableStateOf(true) }
    var teoricas by rememberSaveable { mutableStateOf(false) }
    val agora = System.currentTimeMillis()
    val exames = estado.exames.associateBy { it.id }
    // Um exame só passa para as anteriores quando acaba, com todos os blocos juntos.
    fun futura(m: Marcacao) = (m.exameId?.let { exames[it]?.fim } ?: m.inicio) > agora
    val lista = if (proximas) estado.marcacoes.filter { futura(it) && it.estado != EstadoMarcacao.REALIZADA }
    else estado.marcacoes.filter { !futura(it) || it.estado == EstadoMarcacao.REALIZADA }.asReversed()

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(start = 20.dp, end = 16.dp, top = 20.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Agenda", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
            // Nas teóricas o botão fica invisível (e sem toque) para o cabeçalho não mudar de altura.
            Button(
                shape = FormaBotao,
                colors = coresAcaoPrincipal(),
                onClick = aoPedir,
                enabled = !teoricas,
                modifier = if (teoricas) Modifier.alpha(0f).clearAndSetSemantics {} else Modifier,
            ) {
                Icon(painterResource(R.drawable.ic_mais), contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Pedir aula")
            }
        }
        PrimaryTabRow(
            selectedTabIndex = if (teoricas) 1 else 0,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Tab(!teoricas, onClick = { teoricas = false }, text = { Text("Práticas") })
            Tab(teoricas, onClick = { teoricas = true }, text = { Text("Teóricas") })
        }
        if (estado.erro != null) {
            CaixaErro(estado.erro, Modifier.padding(16.dp))
            return@Column
        }
        if (teoricas) {
            TeoricasDoAluno(estado)
            return@Column
        }
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
            SegmentedButton(proximas, { proximas = true }, SegmentedButtonDefaults.itemShape(0, 2)) { Text("Próximas") }
            SegmentedButton(!proximas, { proximas = false }, SegmentedButtonDefaults.itemShape(1, 2)) { Text("Anteriores") }
        }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (lista.isEmpty()) {
                Text(
                    if (proximas) "Não tens aulas marcadas. Carrega em \"Pedir aula\" para escolher um horário."
                    else "Ainda não há aulas anteriores na agenda.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Aulas seguidas num só cartão (ex.: 16:00 - 18:00, 2 aulas).
            val vistos = mutableSetOf<String>()
            val grupos = lista.mapNotNull { m ->
                if (m.id in vistos) null else grupoSeguido(m, lista).also { g -> vistos += g.map { it.id } }
            }
            grupos.forEach { grupo ->
                val m = grupo.first()
                val n = grupo.size
                val d = Instant.ofEpochMilli(m.inicio).atZone(HorarioEscola.ZONA)
                val exame = m.exameId?.let { exames[it] }
                Cartao(Modifier.fillMaxWidth(), contorno = if (exame != null && proximas) Laranja else null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(
                            Modifier
                                .size(52.dp)
                                .clip(MaterialTheme.shapes.small)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(dataCurta(m.inicio).substringAfterLast(' ').uppercase(), style = MaterialTheme.typography.labelSmall)
                            Text("${d.dayOfMonth}", style = MaterialTheme.typography.titleLarge)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${dataCurta(m.inicio).substringBefore(',')}, %02d:00 - %02d:00".format(d.hour, (d.hour + n) % 24),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                if (exame != null) {
                                    val t = tentativa(exame, estado.exames)
                                    "Exame prático" + if (proximas && t > 1) ", $t.ª tentativa" else ""
                                } else when (m.estado) {
                                    EstadoMarcacao.PEDIDA -> if (m.inicio <= agora) "Sem resposta" else if (n > 1) "$n aulas, à espera de confirmação" else "À espera de confirmação"
                                    EstadoMarcacao.PROPOSTA -> (if (n > 1) "$n aulas, responde" else "Responde") + " até ${dataEHora(m.expiraEm ?: m.inicio)}"
                                    EstadoMarcacao.MARCADA -> if (n > 1) "$n aulas seguidas" else "Aula marcada"
                                    EstadoMarcacao.REALIZADA -> if (n > 1) "$n aulas feitas" else "Aula feita"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        when {
                            exame == null -> Unit
                            proximas -> Chip("Exame", TipoChip.AVISO)
                            exame.resultado == ResultadoExame.APROVADO -> Chip("Aprovado", TipoChip.PRINCIPAL)
                            exame.resultado == ResultadoExame.REPROVADO -> Chip("Reprovado", TipoChip.AVISO)
                            else -> Chip("Sem resultado")
                        }
                        if (exame == null) when (m.estado) {
                            EstadoMarcacao.PEDIDA -> Chip("Pedida", TipoChip.AVISO)
                            EstadoMarcacao.PROPOSTA -> Chip("Proposta", TipoChip.AVISO)
                            EstadoMarcacao.MARCADA -> Chip("Marcada", TipoChip.PRINCIPAL)
                            EstadoMarcacao.REALIZADA -> Chip("Feita")
                        }
                    }
                    if (m.estado == EstadoMarcacao.PEDIDA && m.inicio > agora) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                            TextButton(onClick = { aoCancelarPedido(m) }, enabled = !estado.aGravar) { Text("Cancelar pedido") }
                        }
                    }
                    if (m.estado == EstadoMarcacao.PROPOSTA) {
                        BotoesProposta(aoAceitar = { aoAceitarProposta(m) }, aoRecusar = { aoRecusarProposta(m) }, ativos = !estado.aGravar)
                    }
                }
            }
        }
    }
}
