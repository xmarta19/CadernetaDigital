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
        !FORMATO_EMAIL.matches(e) -> "O email não é válido. Confirma se tem @ e o domínio, por exemplo nome@gmail.com."
        else -> null
    }
}

/** Tamanho mínimo da password que a pessoa escolhe ao ativar a conta. */
const val MIN_PASSWORD = 8

/** Valida o formulário de ativação (email, código da escola e a password escolhida). */
fun validarAtivacao(email: String, codigo: String, password: String): String? {
    val e = email.trim()
    return when {
        e.isEmpty() -> "Preenche o email."
        !FORMATO_EMAIL.matches(e) -> "O email não é válido. Confirma se tem @ e o domínio, por exemplo nome@gmail.com."
        else -> pt.cadernetadigital.app.model.validarCodigo(codigo)
            ?: if (password.length < MIN_PASSWORD) "Escolhe uma password com pelo menos $MIN_PASSWORD caracteres." else null
    }
}

/** Valida o email antes de pedir uma password nova. */
fun validarEmail(email: String): String? {
    val e = email.trim()
    return when {
        e.isEmpty() -> "Escreve o teu email em cima e carrega outra vez em \"Esqueci-me da password\"."
        !FORMATO_EMAIL.matches(e) -> "O email não é válido. Confirma se tem @ e o domínio, por exemplo nome@gmail.com."
        else -> null
    }
}
