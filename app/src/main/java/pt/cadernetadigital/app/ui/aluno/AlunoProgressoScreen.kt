package pt.cadernetadigital.app.ui.aluno

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import pt.cadernetadigital.app.model.EstadoCompetencia
import pt.cadernetadigital.app.model.MEDIA_MINIMA
import pt.cadernetadigital.app.model.formatarMedia
import pt.cadernetadigital.app.ui.componentes.BarraProgresso
import pt.cadernetadigital.app.ui.componentes.BarraTopo
import pt.cadernetadigital.app.ui.componentes.CaixaErro
import pt.cadernetadigital.app.ui.componentes.Cartao
import pt.cadernetadigital.app.ui.dataCurta
import pt.cadernetadigital.app.ui.theme.Ambar
import pt.cadernetadigital.app.ui.theme.AmbarClaro
import pt.cadernetadigital.app.ui.theme.AmbarTexto
import pt.cadernetadigital.app.ui.theme.Contorno
import pt.cadernetadigital.app.ui.theme.Texto

@Composable
fun AlunoProgressoScreen(estado: AlunoEstado, aoAbrirCompetencia: (Int) -> Unit) {
    val p = estado.prontidao
    Column(Modifier.fillMaxSize()) {
        BarraTopo("Progresso")
        when {
            estado.aCarregar -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            estado.erro != null -> CaixaErro(estado.erro, Modifier.padding(16.dp))
            else -> Column(
                Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Cartao(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("Aulas feitas", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text("${p.aulasFeitas}", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            " de ${p.minAulas}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                    BarraProgresso(p.aulasFeitas.toFloat() / p.minAulas, altura = 8.dp)
                    Text(
                        "Mínimo definido pela escola: ${p.minAulas} aulas",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                CartaoProntidao(estado)

                Cartao(Modifier.fillMaxWidth()) {
                    Text("Média por competência", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Média das 3 últimas avaliações. A linha marca o mínimo 4. Toca numa competência para ver a evolução.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    p.competencias.forEach { c ->
                        LinhaGrafico(c, aoAbrir = { aoAbrirCompetencia(c.competencia.id) })
                    }
                }

                if (estado.aulas.isNotEmpty()) {
                    Text("Aulas recentes", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
                    estado.aulas.asReversed().take(5).forEach { aula ->
                        Cartao(Modifier.fillMaxWidth()) {
                            Row {
                                Text(dataCurta(aula.data), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                Text(
                                    "${aula.duracaoMin} min",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (aula.observacoes.isNotBlank()) {
                                Text(aula.observacoes, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CartaoProntidao(estado: AlunoEstado) {
    val p = estado.prontidao
    val (fundo, cor) = if (p.pronto) MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    else AmbarClaro to AmbarTexto
    Surface(color = fundo, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("PRONTO PARA EXAME?", style = MaterialTheme.typography.labelMedium, color = cor)
            Text(
                when {
                    p.pronto -> "Sim. Cumpres todas as regras da escola."
                    p.faltas.size == 1 -> "Ainda não. Falta 1 ponto."
                    else -> "Ainda não. Faltam ${p.faltas.size} pontos."
                },
                style = MaterialTheme.typography.titleLarge,
                color = cor,
            )
            p.faltas.forEach { falta ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(cor))
                    Spacer(Modifier.width(10.dp))
                    Text(falta, style = MaterialTheme.typography.bodyMedium, color = cor)
                }
            }
        }
    }
}

/**
 * Uma barra do gráfico (desenhado em Compose, sem bibliotecas).
 * Verde quando cumpre, âmbar quando está abaixo de 4, vazia quando ainda não foi avaliada.
 */
@Composable
private fun LinhaGrafico(c: EstadoCompetencia, aoAbrir: () -> Unit) {
    val media = c.media
    val valor = media?.let(::formatarMedia) ?: "-"
    val abaixo = media != null && media < MEDIA_MINIMA
    val descricao = when {
        media == null -> "${c.competencia.nome}: ainda não avaliada"
        else -> "${c.competencia.nome}: média $valor" + if (abaixo) ", abaixo de 4" else ""
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(role = Role.Button, onClickLabel = "Ver evolução", onClick = aoAbrir)
            .clearAndSetSemantics { contentDescription = descricao }
            .padding(vertical = 6.dp, horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row {
            Text(c.competencia.nome, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(
                valor,
                style = MaterialTheme.typography.titleSmall,
                color = if (abaixo) AmbarTexto else MaterialTheme.colorScheme.onSurface,
            )
        }
        BoxWithConstraints(Modifier.fillMaxWidth().height(14.dp), contentAlignment = Alignment.CenterStart) {
            val largura = maxWidth
            Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(Contorno))
            if (media != null) {
                Box(
                    Modifier
                        .width(largura * (media / 5.0).toFloat())
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (abaixo) Ambar else MaterialTheme.colorScheme.primary),
                )
            }
            // Linha do mínimo (4 em 5 = 80% da largura)
            Box(
                Modifier
                    .offset(x = largura * (MEDIA_MINIMA / 5.0).toFloat() - 1.dp)
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(Texto),
            )
        }
    }
}
