package pt.cadernetadigital.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// Só tema claro no MVP. Sem cores dinâmicas, para a app ter sempre o mesmo aspeto.
private val EsquemaClaro = lightColorScheme(
    primary = Verde,
    onPrimary = Color.White,
    primaryContainer = VerdeClaro,
    onPrimaryContainer = VerdeEscuro,
    secondary = TextoCorpo,
    onSecondary = Color.White,
    secondaryContainer = SuperficieVariante,
    onSecondaryContainer = Texto,
    tertiary = LaranjaTexto,
    onTertiary = Color.White,
    tertiaryContainer = LaranjaClaro,
    onTertiaryContainer = LaranjaTexto,
    error = Erro,
    onError = Color.White,
    errorContainer = ErroClaro,
    onErrorContainer = ErroTexto,
    background = Fundo,
    onBackground = Texto,
    surface = Superficie,
    onSurface = Texto,
    surfaceVariant = SuperficieVariante,
    onSurfaceVariant = TextoSecundario,
    surfaceContainerLowest = Superficie,
    surfaceContainerLow = Superficie,
    surfaceContainer = Superficie,
    surfaceContainerHigh = SuperficieVariante,
    surfaceContainerHighest = Contorno,
    outline = ContornoForte,
    outlineVariant = Contorno,
)

/** Botões com cantos de 12 dp, em vez de pílulas. */
val FormaBotao = RoundedCornerShape(12.dp)

/** Cores do botão laranja: só para a ação principal de cada ecrã (os 10%). */
@Composable
fun coresAcaoPrincipal() = ButtonDefaults.buttonColors(containerColor = Laranja, contentColor = Color.White)

private val Formas = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun CadernetaDigitalTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = EsquemaClaro,
        typography = Typography,
        shapes = Formas,
        content = content,
    )
}
