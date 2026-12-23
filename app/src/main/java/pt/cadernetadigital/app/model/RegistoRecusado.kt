package pt.cadernetadigital.app.model

/** Folga para relógios de telemóvel um pouco adiantados (as regras do Firestore usam a mesma). */
private const val MARGEM_RELOGIO_MS = 10 * 60 * 1000L

/** Uma aula com início em [inicio] ainda não se pode registar: as regras do Firestore recusam-na. */
fun aindaNaoComecou(inicio: Long, agora: Long): Boolean = inicio > agora + MARGEM_RELOGIO_MS

/** Um registo que as regras do Firestore não aceitaram: uma [aula] prática ou, sem ela, as presenças de uma teórica. */
data class RegistoRecusado(val id: String, val inicio: Long, val aula: Aula? = null) {

    /** Registada com o relógio adiantado: com esta data volta a ser recusada. */
    fun precisaDeHora(agora: Long): Boolean = aula != null && aindaNaoComecou(inicio, agora)

    companion object {
        /** O ID da teórica é instrutorId_inicio. */
        fun dePresencas(teoricaId: String, guardadoEm: Long) =
            RegistoRecusado(teoricaId, teoricaId.substringAfterLast('_').toLongOrNull() ?: guardadoEm)
    }
}
