package pt.cadernetadigital.app.ui.componentes

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import pt.cadernetadigital.app.R
import pt.cadernetadigital.app.ui.textoAtualizado
import pt.cadernetadigital.app.data.CopiaLocal
import pt.cadernetadigital.app.ui.iniciais
import pt.cadernetadigital.app.ui.theme.Laranja
import pt.cadernetadigital.app.ui.theme.LaranjaClaro
import pt.cadernetadigital.app.ui.theme.LaranjaTexto
import pt.cadernetadigital.app.ui.theme.Contorno

/** Cartão branco com contorno fino, como na preview. Com [contorno], a borda fica dessa cor e mais grossa. */
@Composable
fun Cartao(
    modifier: Modifier = Modifier,
    contorno: Color? = null,
    conteudo: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = if (contorno != null) BorderStroke(1.5.dp, contorno) else BorderStroke(1.dp, Contorno),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = conteudo)
    }
}

/** Círculo com as iniciais do nome. */
@Composable
fun Avatar(nome: String, tamanho: Dp = 44.dp) {
    Box(
        modifier = Modifier
            .size(tamanho)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer)
            // Contorno verde: o avatar aparece em cima do cabeçalho, que tem a mesma cor de fundo.
            .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            iniciais(nome),
            style = if (tamanho > 50.dp) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

enum class TipoChip { NEUTRO, PRINCIPAL, AVISO }

/** Etiqueta pequena e arredondada (estado, nota, aviso). */
@Composable
fun Chip(texto: String, tipo: TipoChip = TipoChip.NEUTRO) {
    val (fundo, cor) = when (tipo) {
        TipoChip.NEUTRO -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.secondary
        TipoChip.PRINCIPAL -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        TipoChip.AVISO -> LaranjaClaro to LaranjaTexto
    }
    Text(
        texto,
        style = MaterialTheme.typography.labelMedium,
        color = cor,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(fundo)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** Barra de progresso fina. Âmbar quando [aviso] é verdadeiro. */
@Composable
fun BarraProgresso(fracao: Float, modifier: Modifier = Modifier, aviso: Boolean = false, altura: Dp = 6.dp) {
    Box(
        modifier
            .fillMaxWidth()
            .height(altura)
            .clip(RoundedCornerShape(50))
            .background(Contorno),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fracao.coerceIn(0f, 1f))
                .height(altura)
                .clip(RoundedCornerShape(50))
                .background(if (aviso) Laranja else MaterialTheme.colorScheme.primary),
        )
    }
}

/** Barra de cima simples: botão voltar, título e subtítulo. */
@Composable
fun BarraTopo(titulo: String, subtitulo: String? = null, aoVoltar: (() -> Unit)? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(start = 4.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
    ) {
        if (aoVoltar != null) {
            IconButton(onClick = aoVoltar) {
                Icon(painterResource(R.drawable.ic_voltar), contentDescription = "Voltar")
            }
        }
        Column(Modifier.padding(start = if (aoVoltar == null) 16.dp else 0.dp)) {
            Text(titulo, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
            if (subtitulo != null) {
                Text(subtitulo, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
            }
        }
    }
}

/** Uma linha no topo quando não há ligação, com a hora dos dados que se estão a ver. */
@Composable
fun LinhaSemLigacao(copia: CopiaLocal?) {
    if (copia == null) return
    val quando = copia.atualizadaEm?.let { " " + textoAtualizado(it, System.currentTimeMillis()) }.orEmpty()
    Text(
        "Sem ligação.$quando",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** Caixa de erro (vermelho claro) que é lida pelos leitores de ecrã quando aparece. */
@Composable
fun CaixaErro(texto: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.small,
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(
            texto,
            color = MaterialTheme.colorScheme.onErrorContainer,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        )
    }
}

/** Cartões cinzentos a pulsar enquanto os dados carregam (em vez de uma roda a girar no meio do ecrã). */
@Composable
fun EsqueletoCartoes(quantos: Int = 3, altura: Dp = 96.dp) {
    val transicao = rememberInfiniteTransition(label = "esqueleto")
    val alfa by transicao.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "alfa",
    )
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.semantics { contentDescription = "A carregar" },
    ) {
        repeat(quantos) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(altura)
                    .graphicsLayer { alpha = alfa }
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
        }
    }
}
