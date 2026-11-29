package pt.cadernetadigital.app.model

/** Uma competência avaliada nas aulas práticas (categoria B). */
data class Competencia(val id: Int, val nome: String)

/** Lista fixa das 12 competências. Os IDs são os guardados no mapa `avaliacoes` das aulas. */
object Competencias {
    val TODAS: List<Competencia> = listOf(
        Competencia(1, "Verificações antes de arrancar"),
        Competencia(2, "Arranque e paragem"),
        Competencia(3, "Mudanças de velocidade"),
        Competencia(4, "Posição na via e direção"),
        Competencia(5, "Cruzamentos e prioridades"),
        Competencia(6, "Rotundas"),
        Competencia(7, "Sinalização e semáforos"),
        Competencia(8, "Mudança de direção e de faixa"),
        Competencia(9, "Arranque em subida"),
        Competencia(10, "Estacionamento"),
        Competencia(11, "Marcha-atrás"),
        Competencia(12, "Condução em via rápida"),
    )

    private val porId = TODAS.associateBy { it.id }

    fun porId(id: Int): Competencia? = porId[id]
}
