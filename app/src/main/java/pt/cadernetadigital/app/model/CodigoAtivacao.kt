package pt.cadernetadigital.app.model

/** Letras dos códigos de ativação (sem 0, O, 1 e I, para não se confundirem). */
private const val LETRAS_CODIGO = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"

/**
 * Põe o código como está guardado: sem espaços nem hífenes e em maiúsculas.
 * Assim "abcd-2345" e "ABCD 2345" dão o mesmo código.
 */
fun normalizarCodigo(texto: String): String =
    texto.filter { it.isLetterOrDigit() }.uppercase()

/** Devolve a mensagem de erro, ou null se o código tiver o formato certo (8 caracteres das letras permitidas). */
fun validarCodigo(texto: String): String? {
    val codigo = normalizarCodigo(texto)
    return when {
        codigo.isEmpty() -> "Escreve o código que a escola te deu."
        codigo.length != 8 || codigo.any { it !in LETRAS_CODIGO } ->
            "O código tem 8 letras e números, por exemplo ABCD-2345. Confirma com a escola."
        else -> null
    }
}
