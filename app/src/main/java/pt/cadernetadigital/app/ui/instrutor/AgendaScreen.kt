package pt.cadernetadigital.app.ui.instrutor

import pt.cadernetadigital.app.ui.componentes.LocalDefinicoes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import pt.cadernetadigital.app.ui.theme.FormaBotao
import pt.cadernetadigital.app.ui.theme.coresAcaoPrincipal
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import pt.cadernetadigital.app.R
import pt.cadernetadigital.app.model.EstadoMarcacao
import pt.cadernetadigital.app.model.HorarioEscola
import pt.cadernetadigital.app.model.Marcacao
import pt.cadernetadigital.app.model.RespostaProposta
import pt.cadernetadigital.app.model.Teorica
import pt.cadernetadigital.app.model.grupoSeguido
import pt.cadernetadigital.app.model.tentativa
import pt.cadernetadigital.app.ui.componentes.Cartao
import pt.cadernetadigital.app.ui.componentes.Chip
import pt.cadernetadigital.app.ui.componentes.TipoChip
import pt.cadernetadigital.app.ui.componentes.FaixaDias
import pt.cadernetadigital.app.ui.componentes.diaCurto
import pt.cadernetadigital.app.ui.dataEHora
import pt.cadernetadigital.app.ui.theme.Laranja
import pt.cadernetadigital.app.ui.theme.LaranjaClaro
import pt.cadernetadigital.app.ui.theme.LaranjaTexto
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
    aoAbrirTeorica: (String) -> Unit,
    aoProporOutra: (RespostaProposta) -> Unit,
    aoFecharResposta: (RespostaProposta) -> Unit,
    aoVerRecusados: () -> Unit,
) {
    val hoje = LocalDate.now(HorarioEscola.ZONA)
    val horario = LocalDefinicoes.current.horario
    // Atualiza a hora a cada 30 segundos, para o botão "Registar aula" aparecer quando a aula começa.
    val agora by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(30.seconds)
            value = System.currentTimeMillis()
        }
    }
    fun diaDe(inicio: Long) = Instant.ofEpochMilli(inicio).atZone(HorarioEscola.ZONA).toLocalDate()
    val dias = HorarioEscola.diasDaAgenda(
        hoje, 6, horario,
        comAulas = (estado.marcacoes.map { it.inicio } + estado.teoricas.map { it.inicio }).map(::diaDe).toSet(),
        porRegistar = estado.marcacoes
            .filter { it.inicio <= agora && it.estado == EstadoMarcacao.MARCADA && it.exameId == null && !estado.registada(it) }
            .map { diaDe(it.inicio) }.toSet(),
    )
    val primeiroDia = dias.firstOrNull { it >= hoje } ?: hoje
    var diaEscolhido by rememberSaveable { mutableLongStateOf(primeiroDia.toEpochDay()) }
    // Se o dia guardado já passou (app aberta de um dia para o outro), volta a hoje.
    // Um pedido pode abrir um dia mais à frente do que a faixa.
    val dia = LocalDate.ofEpochDay(diaEscolhido).takeIf { it >= hoje || it in dias } ?: primeiroDia
    val porInicio = estado.marcacoes.associateBy { it.inicio }
    // A próxima aula marcada ainda por registar (pode já ter começado há menos de 1 hora).
    val aSeguir = estado.marcacoes
        .filter { it.estado == EstadoMarcacao.MARCADA && it.exameId == null && !estado.registada(it) && it.inicio + 3_600_000 > agora }
        .minByOrNull { it.inicio }?.id

    // Com o ecrã rodado não cabe a agenda por baixo do cabeçalho: rola tudo junto.
    val posicao = rememberScrollState()
    val rodado = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } < 480.dp

    Column(Modifier.fillMaxSize().then(if (rodado) Modifier.verticalScroll(posicao) else Modifier)) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(start = 20.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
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
            Button(shape = FormaBotao, onClick = { aoMarcar(null) }) {
                Icon(painterResource(R.drawable.ic_mais), contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Marcar")
            }
        }

        val pedidos = estado.gruposDePedidos
        val diasComPedidos = pedidos.map { it.first() }.map { Instant.ofEpochMilli(it.inicio).atZone(HorarioEscola.ZONA).toLocalDate() }.toSet()

        Column(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
        ) {
            FaixaDias(dias, dia, aoEscolher = { diaEscolhido = it.toEpochDay() }, comAviso = diasComPedidos)
        }
        Column(Modifier.padding(top = 10.dp)) { AvisosSincronizacao(estado, aoVerRecusados) }

        Column(
            (if (rodado) Modifier else Modifier.verticalScroll(posicao)).padding(16.dp),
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
            if (estado.respostas.isNotEmpty()) {
                CartaoRespostas(
                    estado,
                    aoVerDia = { r ->
                        diaEscolhido = Instant.ofEpochMilli(r.inicio).atZone(HorarioEscola.ZONA).toLocalDate().toEpochDay()
                    },
                    aoProporOutra = aoProporOutra,
                    aoFechar = aoFecharResposta,
                )
            }
            // As horas ocupadas aparecem sempre, mesmo fora do horário (ex.: horário mudado depois de marcar).
            val ocupadas = (porInicio.keys + estado.teoricas.flatMap { it.blocosOcupados })
                .map { Instant.ofEpochMilli(it).atZone(HorarioEscola.ZONA) }
                .filter { it.toLocalDate() == dia }
                .map { it.hour }
            val horas = (HorarioEscola.horasDoDia(dia, horario) + ocupadas).distinct().sorted()
            var algum = false
            horas.forEach { hora ->
                val inicio = HorarioEscola.inicioDoBloco(dia, hora)
                val m = porInicio[inicio]
                val teorica = estado.teoricaNoBloco(inicio)
                val textoHora = "%02d:00".format(hora)
                when {
                    teorica != null -> {
                        algum = true
                        LinhaHora(textoHora) { CartaoTeorica(teorica, continuacao = teorica.inicio != inicio, aoAbrirTeorica) }
                    }
                    m?.exameId != null -> {
                        algum = true
                        LinhaHora(textoHora) { CartaoExame(estado, m, aoAbrirFicha) }
                    }
                    m != null -> {
                        algum = true
                        LinhaHora(textoHora) { CartaoMarcacao(estado, m, m.id == aSeguir, comecou = m.inicio <= agora, aoAbrirFicha, aoRegistar, aoAceitar, aoCancelar) }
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
    pedidos: List<List<Marcacao>>,
    aoVerDia: (Marcacao) -> Unit,
    aoAceitar: (Marcacao) -> Unit,
    aoCancelar: (Marcacao) -> Unit,
) {
    Surface(color = LaranjaClaro, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                if (pedidos.size == 1) "1 pedido de aula por responder" else "${pedidos.size} pedidos de aula por responder",
                style = MaterialTheme.typography.titleMedium,
                color = LaranjaTexto,
            )
            pedidos.forEach { grupo ->
                val m = grupo.first()
                Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(
                            Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Ver o dia") { aoVerDia(m) },
                        ) {
                            Text(estado.nomeDoAluno(m.alunoId), style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (grupo.size > 1) "${dataEHora(m.inicio)}, ${grupo.size} aulas" else dataEHora(m.inicio),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(shape = FormaBotao, onClick = { aoAceitar(m) }, enabled = !estado.aGravar, modifier = Modifier.weight(1f)) { Text("Aceitar") }
                            OutlinedButton(shape = FormaBotao, onClick = { aoCancelar(m) }, enabled = !estado.aGravar, modifier = Modifier.weight(1f)) { Text("Recusar") }
                        }
                    }
                }
            }
        }
    }
}

/** Propostas que o aluno recusou ou deixou caducar. Saem com Ok. */
@Composable
private fun CartaoRespostas(
    estado: InstrutorEstado,
    aoVerDia: (RespostaProposta) -> Unit,
    aoProporOutra: (RespostaProposta) -> Unit,
    aoFechar: (RespostaProposta) -> Unit,
) {
    Cartao(Modifier.fillMaxWidth()) {
        Text("Por remarcar", style = MaterialTheme.typography.titleMedium)
        estado.respostas.forEach { r ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, Contorno),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Ver o dia") { aoVerDia(r) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(estado.nomeDoAluno(r.alunoId), style = MaterialTheme.typography.titleSmall)
                            Text(
                                dataEHora(r.inicio) + if (r.quantas > 1) ", ${r.quantas} aulas" else "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (r.recusou) Chip("Recusou", TipoChip.AVISO) else Chip("Sem resposta")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(shape = FormaBotao, onClick = { aoProporOutra(r) }, modifier = Modifier.weight(1f)) { Text("Propor outra") }
                        OutlinedButton(shape = FormaBotao, onClick = { aoFechar(r) }, enabled = !estado.aGravar, modifier = Modifier.weight(1f)) { Text("Ok") }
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
            maxLines = 1,
            // Com letra grande a hora cresce: largura mínima e um espaço até ao cartão.
            modifier = Modifier.widthIn(min = 52.dp).padding(top = 14.dp, end = 8.dp),
        )
        Column(Modifier.weight(1f)) { conteudo() }
    }
}

/** Aula teórica: tema e presenças. Ao tocar abre as presenças e o sumário. */
@Composable
private fun CartaoTeorica(t: Teorica, continuacao: Boolean, aoAbrir: (String) -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = "Abrir presenças") { aoAbrir(t.id) },
    ) {
        Column(Modifier.padding(14.dp)) {
            if (continuacao) {
                Text("Aula teórica (continua)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                val hora = Instant.ofEpochMilli(t.inicio).atZone(HorarioEscola.ZONA).hour
                val n = t.presencas.size
                Text("Aula teórica", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                // O tema inteiro vê-se ao abrir a aula.
                Text(t.tema, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    "%02d:00 - %02d:00, ".format(hora, (hora + t.blocos) % 24) + if (n == 1) "1 presença" else "$n presenças",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Bloco de um exame prático: só se vê. Quem o marca e cancela é a secretaria. */
@Composable
private fun CartaoExame(estado: InstrutorEstado, m: Marcacao, aoAbrirFicha: (String) -> Unit) {
    val grupo = grupoSeguido(m, estado.marcacoes)
    val continuacao = grupo.indexOfFirst { it.id == m.id } > 0
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, Laranja),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = "Abrir ficha") { aoAbrirFicha(m.alunoId) },
    ) {
        Column(Modifier.padding(14.dp)) {
            if (continuacao) {
                Text("Exame prático (continua)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                val hora = Instant.ofEpochMilli(m.inicio).atZone(HorarioEscola.ZONA).hour
                val n = estado.exames.firstOrNull { it.id == m.exameId }?.let { tentativa(it, estado.exames) } ?: 1
                Text("Exame prático", style = MaterialTheme.typography.labelLarge, color = LaranjaTexto)
                Text(estado.nomeDoAluno(m.alunoId), style = MaterialTheme.typography.titleMedium)
                Text(
                    "%02d:00 - %02d:00".format(hora, (hora + grupo.size) % 24) + if (n > 1) ", $n.ª tentativa" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CartaoMarcacao(
    estado: InstrutorEstado,
    m: Marcacao,
    aSeguir: Boolean,
    /** Só se regista uma aula depois de ela começar. */
    comecou: Boolean,
    aoAbrirFicha: (String) -> Unit,
    aoRegistar: (Marcacao) -> Unit,
    aoAceitar: (Marcacao) -> Unit,
    aoCancelar: (Marcacao) -> Unit,
) {
    val nome = estado.nomeDoAluno(m.alunoId)
    val registada = estado.registada(m)
    val recusada = estado.recusada(m)
    val pedido = m.estado == EstadoMarcacao.PEDIDA
    val proposta = m.estado == EstadoMarcacao.PROPOSTA
    // Aulas seguidas: só a primeira do grupo tem botões; as outras dizem que continuam.
    val grupo = grupoSeguido(m, estado.marcacoes)
    val posicao = grupo.indexOfFirst { it.id == m.id }
    val continuacao = posicao > 0

    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (pedido) LaranjaClaro else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            if (aSeguir) 2.dp else 1.dp,
            if (aSeguir) MaterialTheme.colorScheme.primary else Contorno,
        ),
        modifier = Modifier.fillMaxWidth().alpha(if (registada && !recusada) 0.7f else 1f),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(
                    Modifier
                        .weight(1f)
                        .clickable(role = Role.Button, onClickLabel = "Abrir ficha") { aoAbrirFicha(m.alunoId) },
                ) {
                    if (aSeguir) {
                        Text("A seguir", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(nome, style = MaterialTheme.typography.titleMedium)
                    val hora = Instant.ofEpochMilli(m.inicio).atZone(HorarioEscola.ZONA).hour
                    Text(
                        if (continuacao) "${posicao + 1}.ª de ${grupo.size} aulas seguidas"
                        else "%02d:00 - %02d:00, ".format(hora, (hora + grupo.size) % 24) +
                            if (grupo.size > 1) "${grupo.size} aulas seguidas" else "1 aula",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!continuacao) {
                        val (texto, cor) = when {
                            recusada -> "Não foi aceite" to LaranjaTexto
                            registada -> "Aula registada" to MaterialTheme.colorScheme.onSurfaceVariant
                            pedido -> "Pedido do aluno" to LaranjaTexto
                            proposta -> "À espera do aluno" to MaterialTheme.colorScheme.primary
                            comecou -> "Por registar" to LaranjaTexto
                            else -> "Marcada" to MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Text(texto, style = MaterialTheme.typography.bodySmall, color = cor)
                    }
                }
                when {
                    recusada -> Unit
                    registada -> Icon(
                        painterResource(R.drawable.ic_certo),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    continuacao -> Unit
                    !pedido -> IconButton(onClick = { aoCancelar(m) }, enabled = !estado.aGravar) {
                        Icon(
                            painterResource(R.drawable.ic_fechar),
                            contentDescription = if (proposta) "Cancelar proposta" else "Cancelar marcação",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            // Margem mais curta: com letra grande, "Registar aula" fica numa linha.
            val margem = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            when {
                registada || continuacao || proposta || (!pedido && !comecou) -> Unit
                pedido -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(shape = FormaBotao, onClick = { aoAceitar(m) }, enabled = !estado.aGravar, modifier = Modifier.weight(1f)) { Text("Aceitar") }
                    OutlinedButton(shape = FormaBotao, onClick = { aoCancelar(m) }, enabled = !estado.aGravar, modifier = Modifier.weight(1f)) { Text("Recusar") }
                }
                else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(shape = FormaBotao, onClick = { aoAbrirFicha(m.alunoId) }, contentPadding = margem, modifier = Modifier.weight(1f)) { Text("Ver ficha", maxLines = 1) }
                    Button(shape = FormaBotao, colors = coresAcaoPrincipal(), onClick = { aoRegistar(m) }, contentPadding = margem, modifier = Modifier.weight(1f)) { Text("Registar aula", maxLines = 1) }
                }
            }
        }
    }
}
