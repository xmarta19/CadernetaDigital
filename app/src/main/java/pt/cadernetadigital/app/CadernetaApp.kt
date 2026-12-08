package pt.cadernetadigital.app

import android.app.Application
import pt.cadernetadigital.app.notificacoes.Avisador

/** Ponto de entrada da app. Cria o AppContainer uma única vez. */
class CadernetaApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Avisador.criarCanais(this)
    }

    companion object {
        /** Com a app à vista não se mostram notificações da agenda (o ecrã já mostra a mudança). */
        @Volatile
        var emPrimeiroPlano = false
    }
}
