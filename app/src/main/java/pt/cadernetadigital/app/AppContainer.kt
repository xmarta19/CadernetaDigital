package pt.cadernetadigital.app

import android.content.Context

/**
 * Injeção de dependências manual (sem Hilt).
 * Os repositórios, a base de dados Room e o Firebase são criados aqui nos próximos passos,
 * e os ViewModels recebem-nos a partir deste objeto.
 */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
}
