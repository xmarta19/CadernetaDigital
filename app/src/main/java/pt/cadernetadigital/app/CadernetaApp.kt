package pt.cadernetadigital.app

import android.app.Application

/** Ponto de entrada da app. Cria o AppContainer uma única vez. */
class CadernetaApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
