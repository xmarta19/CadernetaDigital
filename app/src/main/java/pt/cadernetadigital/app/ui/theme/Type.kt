package pt.cadernetadigital.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import pt.cadernetadigital.app.R

// Letra Inter (licença SIL Open Font License), ficheiro variável em res/font/inter.ttf.
// Um só ficheiro dá os 4 pesos usados na app.
@OptIn(ExperimentalTextApi::class)
private fun inter(peso: FontWeight) = Font(
    resId = R.font.inter,
    weight = peso,
    variationSettings = FontVariation.Settings(FontVariation.weight(peso.weight)),
)

val Inter: FontFamily = FontFamily(
    inter(FontWeight.Normal),
    inter(FontWeight.Medium),
    inter(FontWeight.SemiBold),
    inter(FontWeight.Bold),
)

private fun estilo(
    tamanho: Int,
    peso: FontWeight,
    altura: Int,
    espacamento: Double = 0.0,
) = TextStyle(
    fontFamily = Inter,
    fontWeight = peso,
    fontSize = tamanho.sp,
    lineHeight = altura.sp,
    letterSpacing = espacamento.sp,
)

val Typography = Typography(
    displaySmall = estilo(34, FontWeight.Bold, 40, -1.0),
    headlineLarge = estilo(28, FontWeight.Bold, 34, -0.84),
    headlineMedium = estilo(24, FontWeight.Bold, 30, -0.5),
    headlineSmall = estilo(22, FontWeight.Bold, 28, -0.44),
    titleLarge = estilo(18, FontWeight.SemiBold, 24, -0.2),
    titleMedium = estilo(16, FontWeight.SemiBold, 22),
    titleSmall = estilo(14, FontWeight.SemiBold, 20),
    bodyLarge = estilo(16, FontWeight.Normal, 24),
    bodyMedium = estilo(14, FontWeight.Normal, 20),
    bodySmall = estilo(12, FontWeight.Normal, 16),
    labelLarge = estilo(14, FontWeight.SemiBold, 20),
    labelMedium = estilo(12, FontWeight.Medium, 16),
    labelSmall = estilo(11, FontWeight.Medium, 14),
)
