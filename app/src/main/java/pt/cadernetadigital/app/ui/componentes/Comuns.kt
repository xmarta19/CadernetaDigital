package pt.cadernetadigital.app.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import pt.cadernetadigital.app.R
import pt.cadernetadigital.app.ui.iniciais
import pt.cadernetadigital.app.ui.theme.Ambar
import pt.cadernetadigital.app.ui.theme.AmbarClaro
import pt.cadernetadigital.app.ui.theme.AmbarTexto
import pt.cadernetadigital.app.ui.theme.Contorno

/** Cartão branco com contorno fino, como na preview. */
@Composable
fun Cartao(
    modifier: Modifier = Modifier,
    conteudo: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, Contorno),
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
            .background(MaterialTheme.colorScheme.primaryContainer),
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
        TipoChip.AVISO -> AmbarClaro to AmbarTexto
    }
    Text(
        texto,
        style = MaterialTheme.typography.labelMedium,
        color = cor,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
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
                .background(if (aviso) Ambar else MaterialTheme.colorScheme.primary),
        )
    }
}

/** Barra de cima simples: botão voltar, título e subtítulo. */
@Composable
fun BarraTopo(titulo: String, subtitulo: String? = null, aoVoltar: (() -> Unit)? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
    ) {
        if (aoVoltar != null) {
            IconButton(onClick = aoVoltar) {
                Icon(painterResource(R.drawable.ic_voltar), contentDescription = "Voltar")
            }
        }
        Column(Modifier.padding(start = if (aoVoltar == null) 16.dp else 0.dp)) {
            Text(titulo, style = MaterialTheme.typography.headlineSmall)
            if (subtitulo != null) {
                Text(subtitulo, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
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
