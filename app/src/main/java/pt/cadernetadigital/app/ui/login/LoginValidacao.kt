package pt.cadernetadigital.app.ui.login

private val FORMATO_EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

/**
 * Valida os campos antes de falar com o Firebase (função pura, com testes).
 * Devolve a mensagem de erro, ou null se estiver tudo bem.
 */
fun validarLogin(email: String, password: String): String? {
    val e = email.trim()
    return when {
        e.isEmpty() && password.isEmpty() -> "Preenche o email e a password."
        e.isEmpty() -> "Preenche o email."
        password.isEmpty() -> "Preenche a password."
        !FORMATO_EMAIL.matches(e) -> "O email não é válido."
        else -> null
    }
}
