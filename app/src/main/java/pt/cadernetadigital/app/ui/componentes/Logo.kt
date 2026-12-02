package pt.cadernetadigital.app.ui.componentes

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import pt.cadernetadigital.app.R

/** Logótipo da app: caderneta com um visto e um marcador laranja, num quadrado verde (igual ao ícone e ao painel). */
@Composable
fun Logo(modifier: Modifier = Modifier, tamanho: Dp = 40.dp) {
    Image(
        painter = painterResource(R.drawable.logo_caderneta),
        contentDescription = null,
        modifier = modifier.size(tamanho),
    )
}
