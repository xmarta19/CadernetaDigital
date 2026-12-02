package pt.cadernetadigital.app.ui.theme

import androidx.compose.ui.graphics.Color

// Regra 60-30-10:
// 60% branco (fundo e cartões),
// 30% verde (cabeçalhos em verde claro, e verde no que está escolhido: dia, separador, "Marcar", "A seguir"),
// 10% laranja (só o que é mesmo importante: a ação principal de cada ecrã, os pedidos por responder e os avisos).
// Vermelho só para erros.

val Verde = Color(0xFF4F7D64)
val VerdeEscuro = Color(0xFF2F4A3B) // texto sobre o verde claro
val VerdeClaro = Color(0xFFE3EBE4) // cabeçalhos

val Laranja = Color(0xFFB4572A) // ação principal e marcas de atenção
val LaranjaTexto = Color(0xFF8F4320) // texto de aviso sobre o laranja claro
val LaranjaClaro = Color(0xFFFBEDE6) // fundo dos avisos

val Erro = Color(0xFFB42318)
val ErroTexto = Color(0xFF8E1B12)
val ErroClaro = Color(0xFFFEECEB)

val Fundo = Color(0xFFFFFFFF)
val Superficie = Color(0xFFFFFFFF)
val SuperficieVariante = Color(0xFFF1F3F1)
val Texto = Color(0xFF1E2328)
val TextoSecundario = Color(0xFF5B635D)
val TextoCorpo = Color(0xFF3F4742)
val Contorno = Color(0xFFE4E7E3)
val ContornoForte = Color(0xFFCFD6CC)
