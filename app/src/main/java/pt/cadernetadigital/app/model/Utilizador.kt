package pt.cadernetadigital.app.model

/**
 * Perfil do utilizador. O `valor` é o texto guardado no campo `role` do Firestore.
 * ADMIN gere a escola no painel web: vê tudo e faz o mesmo que a secretaria.
 */
enum class Perfil(val valor: String) {
    ALUNO("aluno"),
    INSTRUTOR("instrutor"),
    SECRETARIA("secretaria"),
    ADMIN("admin");

    companion object {
        fun deValor(valor: String?): Perfil? = entries.firstOrNull { it.valor == valor }
    }
}

/** Documento `users/{uid}`. O `instrutorId` só existe nos alunos. */
data class Utilizador(
    val uid: String,
    val nome: String,
    val perfil: Perfil,
    val instrutorId: String? = null,
)
