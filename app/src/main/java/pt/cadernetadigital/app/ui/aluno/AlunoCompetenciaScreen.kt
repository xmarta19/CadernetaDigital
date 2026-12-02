package pt.cadernetadigital.app.ui.aluno

import pt.cadernetadigital.app.ui.componentes.LocalDefinicoes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import pt.cadernetadigital.app.model.Aula
import pt.cadernetadigital.app.model.Competencias
import pt.cadernetadigital.app.model.ULTIMAS_AVALIACOES
import pt.cadernetadigital.app.model.formatarMedia
import pt.cadernetadigital.app.ui.componentes.BarraTopo
import pt.cadernetadigital.app.ui.componentes.Cartao
import pt.cadernetadigital.app.ui.componentes.Chip
import pt.cadernetadigital.app.ui.componentes.TipoChip
import pt.cadernetadigital.app.ui.dataCurta
import pt.cadernetadigital.app.ui.theme.ContornoForte
import pt.cadernetadigital.app.ui.theme.Texto

/** Evolução de uma competência: as notas aula a aula e o que o instrutor escreveu. */
@Composable
fun AlunoCompetenciaScreen(estado: AlunoEstado, competenciaId: Int, aoVoltar: () -> Unit) {
    val competencia = Competencias.porId(competenciaId)
    val resumo = estado.prontidao.competencias.firstOrNull { it.competencia.id == competenciaId }
    // Aulas em que esta competência foi avaliada, da mais antiga para a mais recente.
    val avaliadas: List<Pair<Aula, Int>> = estado.aulas.mapNotNull { a ->
        a.avaliacoes[competenciaId]?.takeIf { it in 1..5 }?.let { a to it }
    }

    Column(Modifier.fillMaxSize()) {
        BarraTopo("Competência", aoVoltar = aoVoltar)
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(competencia?.nome ?: "Competência", style = MaterialTheme.typography.headlineLarge)

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(resumo?.media?.let(::formatarMedia) ?: "-", style = MaterialTheme.typography.displaySmall)
                Spacer(Modifier.width(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    when {
                        resumo == null || resumo.avaliacoes == 0 -> Chip("Ainda não avaliada", TipoChip.AVISO)
                        resumo.avaliacoes < estado.prontidao.minAvaliacoes ->
                            Chip(if (resumo.avaliacoes == 1) "Avaliada só 1 vez" else "Avaliada só ${resumo.avaliacoes} vezes", TipoChip.AVISO)
                        resumo.cumpre -> Chip("Cumpre o mínimo", TipoChip.PRINCIPAL)
                        else -> Chip("Abaixo de ${formatarMedia(estado.prontidao.mediaMinima)}", TipoChip.AVISO)
                    }
                    Text(
                        "Média das $ULTIMAS_AVALIACOES últimas - ${avaliadas.size} " +
                            if (avaliadas.size == 1) "avaliação" else "avaliações",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (avaliadas.isNotEmpty()) {
                Cartao(Modifier.fillMaxWidth()) {
                    Text("Evolução", style = MaterialTheme.typography.titleMedium)
                    GraficoEvolucao(avaliadas.takeLast(10))
                }

                Text("O que o instrutor disse", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp))
                avaliadas.asReversed().take(5).forEach { (aula, nota) ->
                    Cartao(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(36.dp)
                                    .clip(MaterialTheme.shapes.small)
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center,
                            ) { Text("$nota", style = MaterialTheme.typography.titleMedium) }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    dataCurta(aula.data),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    aula.observacoes.ifBlank { "Sem observações nesta aula." },
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }
            } else {
                Text(
                    "Esta competência ainda não foi avaliada. Fala com o teu instrutor para a treinarem numa próxima aula.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Colunas com as notas, aula a aula (desenhado em Compose, sem bibliotecas).
 * As 3 últimas, que contam para a média, ficam com a cor principal. A linha tracejada marca o 4.
 */
@Composable
private fun GraficoEvolucao(notas: List<Pair<Aula, Int>>) {
    val mediaMinima = LocalDefinicoes.current.mediaMinima
    val principal = MaterialTheme.colorScheme.primary
    val descricao = "Notas por aula: " + notas.joinToString(", ") { it.second.toString() }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row {
            notas.forEach { (_, nota) ->
                Text("$nota", style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(120.dp)
                .semantics { contentDescription = descricao },
        ) {
            val n = notas.size
            val passo = size.width / n
            val largura = (passo * 0.6f).coerceAtMost(28.dp.toPx())
            notas.forEachIndexed { i, (_, nota) ->
                val altura = size.height * nota / 5f
                val conta = i >= n - ULTIMAS_AVALIACOES
                drawRoundRect(
                    color = if (conta) principal else ContornoForte,
                    topLeft = Offset(i * passo + (passo - largura) / 2, size.height - altura),
                    size = Size(largura, altura),
                    cornerRadius = CornerRadius(6.dp.toPx()),
                )
            }
            val yMinimo = size.height * (1 - mediaMinima.toFloat() / 5f)
            drawLine(
                color = Texto.copy(alpha = 0.6f),
                start = Offset(0f, yMinimo),
                end = Offset(size.width, yMinimo),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
            )
        }
        Row {
            notas.forEach { (aula, _) ->
                Text(
                    dataCurta(aula.data).substringAfter(", "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
