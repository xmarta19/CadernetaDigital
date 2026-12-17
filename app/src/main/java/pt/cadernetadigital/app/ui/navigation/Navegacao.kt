package pt.cadernetadigital.app.ui.navigation

import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController

/** Abre um ecrã. Um segundo toque durante a animação não abre outro igual. */
fun NavController.abrir(rota: String) {
    if (currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) navigate(rota)
}

/**
 * Sai de [ecra], só se ainda for o ecrã à vista. Dois toques seguidos em voltar, ou uma resposta do servidor
 * que chega depois de a pessoa já ter saído, tiravam também o ecrã de baixo e ficava tudo em branco.
 */
fun NavController.voltarDe(ecra: NavBackStackEntry) {
    if (currentBackStackEntry?.id == ecra.id) popBackStack()
}
