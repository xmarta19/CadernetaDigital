package pt.cadernetadigital.app.ui.componentes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Logótipo da app: um volante branco num quadrado com a cor principal. */
@Composable
fun Logo(modifier: Modifier = Modifier, tamanho: Dp = 40.dp) {
    Box(
        modifier = modifier
            .size(tamanho)
            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(tamanho * 0.3f)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(tamanho).padding(tamanho * 0.2f)) {
            val traco = size.minDimension * 0.09f
            val raio = size.minDimension / 2 - traco / 2
            val c = center
            drawCircle(Color.White, radius = raio, center = c, style = Stroke(traco))
            drawCircle(Color.White, radius = raio * 0.28f, center = c, style = Stroke(traco))
            val linha = { de: Offset, ate: Offset ->
                drawLine(Color.White, de, ate, strokeWidth = traco, cap = StrokeCap.Round)
            }
            linha(Offset(c.x - raio, c.y - raio * 0.15f), Offset(c.x - raio * 0.28f, c.y - raio * 0.05f))
            linha(Offset(c.x + raio * 0.28f, c.y - raio * 0.05f), Offset(c.x + raio, c.y - raio * 0.15f))
            linha(Offset(c.x, c.y + raio * 0.28f), Offset(c.x, c.y + raio))
        }
    }
}
