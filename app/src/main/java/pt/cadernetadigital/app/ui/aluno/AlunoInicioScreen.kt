package pt.cadernetadigital.app.ui.aluno

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import pt.cadernetadigital.app.R
import pt.cadernetadigital.app.model.Aviso
import pt.cadernetadigital.app.model.Competencias
import pt.cadernetadigital.app.model.Marcacao
import pt.cadernetadigital.app.model.TipoAviso
import pt.cadernetadigital.app.model.TipoExame
import pt.cadernetadigital.app.model.grupoSeguido
import pt.cadernetadigital.app.model.tentativa
import pt.cadernetadigital.app.ui.componentes.Avatar
import pt.cadernetadigital.app.ui.componentes.CaixaErro
import pt.cadernetadigital.app.ui.componentes.Cartao
import pt.cadernetadigital.app.ui.componentes.LocalDefinicoes
import pt.cadernetadigital.app.ui.componentes.Chip
import pt.cadernetadigital.app.ui.componentes.EsqueletoCartoes
import pt.cadernetadigital.app.ui.dataCurta
import pt.cadernetadigital.app.ui.dataEHora
import pt.cadernetadigital.app.ui.theme.Contorno
import pt.cadernetadigital.app.ui.theme.FormaBotao
import pt.cadernetadigital.app.ui.theme.Laranja
import pt.cadernetadigital.app.ui.theme.LaranjaClaro
import pt.cadernetadigital.app.ui.theme.LaranjaTexto
import pt.cadernetadigital.app.ui.theme.VerdeClaro
import pt.cadernetadigital.app.ui.theme.VerdeEscuro

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlunoInicioScreen(
    estado: AlunoEstado,
    aoAbrirProgresso: () -> Unit,
    aoAbrirPerfil: () -> Unit,
    aoAbrirAgenda: () -> Unit,
    aoAceitarProposta: (Marcacao) -> Unit,
    aoRecusarProposta: (Marcacao) -> Unit,
    aoPedir: () -> Unit,
    aoFecharAviso: (Aviso) -> Unit,
) {
    val nome = estado.aluno?.nome.orEmpty()
    val p = estado.prontidao

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(start = 20.dp, end = 12.dp, top = 20.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    dataCurta(System.currentTimeMillis()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("Olá, ${nome.substringBefore(' ')}", style = MaterialTheme.typography.headlineLarge)
            }
            Box(
                Modifier
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClickLabel = "Abrir perfil", onClick = aoAbrirPerfil)
                    .padding(4.dp),
            ) { Avatar(nome) }
        }

        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when {
                estado.aCarregar -> EsqueletoCartoes(3)
                estado.erro != null -> CaixaErro(estado.erro)
                else -> {
                    // Propostas primeiro: são o que o aluno tem de responder.
                    val propostas = estado.propostas
                    if (propostas.isNotEmpty()) CartaoPropostas(propostas, !estado.aGravar, aoAceitarProposta, aoRecusarProposta)
                    // O mesmo aviso repetido (cancelada duas vezes) aparece uma vez só.
                    estado.avisos.distinctBy { it.tipo to it.inicio }.forEach { CartaoAviso(it, !estado.aGravar, aoPedir, aoFecharAviso) }

                    val proxima = estado.proximaAula
                    Surface(
                        color = if (proxima != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = if (proxima != null) null else BorderStroke(1.dp, Contorno),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button, onClickLabel = "Abrir agenda", onClick = aoAbrirAgenda),
                    ) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (proxima != null) {
                                val cor = MaterialTheme.colorScheme.onPrimary
                                Text("Próxima aula", style = MaterialTheme.typography.labelLarge, color = cor.copy(alpha = 0.9f))
                                Text(dataEHora(proxima.inicio), style = MaterialTheme.typography.headlineSmall, color = cor)
                                val n = grupoSeguido(proxima, estado.marcacoes).count { it.inicio >= proxima.inicio }
                                Text(if (n > 1) "$n aulas seguidas" else "${LocalDefinicoes.current.duracaoAula} min", style = MaterialTheme.typography.bodyMedium, color = cor.copy(alpha = 0.9f))
                            } else {
                                Text("Próxima aula", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Não tens aulas marcadas", style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }

                    estado.exameMarcado?.let { exame ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.5.dp, Laranja),
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button, onClickLabel = "Abrir agenda", onClick = aoAbrirAgenda),
                        ) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                val n = tentativa(exame, estado.exames)
                                val codigo = exame.tipo == TipoExame.CODIGO
                                Text(
                                    if (codigo) "Exame de código" else "Exame prático",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = LaranjaTexto,
                                )
                                Text(dataEHora(exame.inicio), style = MaterialTheme.typography.headlineSmall)
                                val detalhe = listOfNotNull(
                                    if (codigo) null else if (exame.blocos == 1) "1 hora" else "${exame.blocos} horas",
                                    if (n > 1) "$n.ª tentativa" else null,
                                ).joinToString(", ")
                                if (detalhe.isNotEmpty()) {
                                    Text(detalhe, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    estado.pedidos.firstOrNull()?.let { pedido ->
                        Surface(
                            color = LaranjaClaro,
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Text("Pedido: ${dataEHora(pedido.inicio)}", style = MaterialTheme.typography.titleSmall, color = LaranjaTexto)
                                Text("À espera de confirmação", style = MaterialTheme.typography.bodySmall, color = LaranjaTexto)
                            }
                        }
                    }

                    val aprovado = estado.aprovado
                    if (aprovado != null) {
                        Surface(
                            color = VerdeClaro,
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button, onClickLabel = "Ver progresso", onClick = aoAbrirProgresso),
                        ) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Aprovado no exame prático", style = MaterialTheme.typography.titleMedium, color = VerdeEscuro)
                                Text(
                                    "${dataCurta(aprovado.inicio)}, à ${tentativa(aprovado, estado.exames)}.ª tentativa",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VerdeEscuro,
                                )
                            }
                        }
                    } else Cartao(
                        Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button, onClickLabel = "Ver progresso", onClick = aoAbrirProgresso),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AnelAulas(p.aulasFeitas, p.minAulas)
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (p.pronto) "Já podes ir a exame" else "Ainda não podes ir a exame",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    if (p.pronto) "Cumpres todas as regras da escola."
                                    else "${p.aulasFeitas} de ${p.minAulas} aulas. " +
                                        if (p.faltas.size == 1) "Falta 1 ponto." else "Faltam ${p.faltas.size} pontos.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                painterResource(R.drawable.ic_seta),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    val ultima = estado.aulas.lastOrNull()
                    if (ultima == null) {
                        Cartao(Modifier.fillMaxWidth()) {
                            Text("Ainda não tens aulas registadas.", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Depois de cada aula, o teu instrutor regista o que treinaste e aparece aqui.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Cartao(Modifier.fillMaxWidth()) {
                            Row {
                                Text(
                                    "Última aula - ${dataCurta(ultima.data)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    "${ultima.duracaoMin} min",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (ultima.observacoes.isNotBlank()) {
                                Text("\"${ultima.observacoes}\"", style = MaterialTheme.typography.bodyLarge)
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                ultima.avaliacoes.toSortedMap().forEach { (id, nota) ->
                                    Chip("${Competencias.porId(id)?.nome ?: id} $nota")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Propostas do instrutor ou da secretaria, com Aceitar e Recusar. */
@Composable
private fun CartaoPropostas(
    propostas: List<List<Marcacao>>,
    ativos: Boolean,
    aoAceitar: (Marcacao) -> Unit,
    aoRecusar: (Marcacao) -> Unit,
) {
    Surface(color = LaranjaClaro, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                if (propostas.size == 1) "Proposta de aula" else "${propostas.size} propostas de aula",
                style = MaterialTheme.typography.titleMedium,
                color = LaranjaTexto,
            )
            propostas.forEach { grupo ->
                val m = grupo.first()
                Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column {
                            Text(dataEHora(m.inicio), style = MaterialTheme.typography.titleSmall)
                            Text(
                                (if (grupo.size > 1) "${grupo.size} aulas seguidas. " else "") +
                                    "Responde até ${dataEHora(m.expiraEm ?: m.inicio)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        BotoesProposta(aoAceitar = { aoAceitar(m) }, aoRecusar = { aoRecusar(m) }, ativos)
                    }
                }
            }
        }
    }
}

/** Uma aula que o instrutor ou a secretaria recusaram ou cancelaram. Sai com Ok. */
@Composable
private fun CartaoAviso(aviso: Aviso, ativos: Boolean, aoPedir: () -> Unit, aoFechar: (Aviso) -> Unit) {
    Cartao(Modifier.fillMaxWidth()) {
        Column {
            Text(
                when (aviso.tipo) {
                    TipoAviso.PEDIDO_RECUSADO -> "Pedido recusado"
                    TipoAviso.PROPOSTA_CANCELADA -> "Proposta cancelada"
                    else -> if (aviso.quantas > 1) "Aulas canceladas" else "Aula cancelada"
                },
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                dataEHora(aviso.inicio) + if (aviso.quantas > 1) ", ${aviso.quantas} aulas." else ".",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(shape = FormaBotao, onClick = aoPedir, modifier = Modifier.weight(1f)) { Text("Pedir outra hora") }
            TextButton(onClick = { aoFechar(aviso) }, enabled = ativos) { Text("Ok") }
        }
    }
}

/** Aceitar e Recusar uma proposta, lado a lado. */
@Composable
fun BotoesProposta(aoAceitar: () -> Unit, aoRecusar: () -> Unit, ativos: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(shape = FormaBotao, onClick = aoAceitar, enabled = ativos, modifier = Modifier.weight(1f)) { Text("Aceitar") }
        OutlinedButton(shape = FormaBotao, onClick = aoRecusar, enabled = ativos, modifier = Modifier.weight(1f)) { Text("Recusar") }
    }
}

/** Anel com as aulas feitas face ao mínimo da escola. */
@Composable
private fun AnelAulas(feitas: Int, minimo: Int) {
    val cor = MaterialTheme.colorScheme.primary
    val texto = MaterialTheme.typography.titleMedium
    Box(
        Modifier.size(72.dp).semantics { contentDescription = "$feitas de $minimo aulas" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(72.dp)) {
            val traco = 8.dp.toPx()
            val arco = Stroke(traco, cap = StrokeCap.Round)
            val inset = traco / 2
            val tamanho = androidx.compose.ui.geometry.Size(size.width - traco, size.height - traco)
            val topo = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(Contorno, 0f, 360f, false, topo, tamanho, style = Stroke(traco))
            drawArc(cor, -90f, 360f * (feitas.toFloat() / minimo).coerceIn(0f, 1f), false, topo, tamanho, style = arco)
        }
        Text("$feitas", style = texto)
    }
}
