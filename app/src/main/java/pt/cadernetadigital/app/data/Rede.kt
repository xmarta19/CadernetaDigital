package pt.cadernetadigital.app.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/** Diz se o telemóvel tem ligação à internet neste momento. */
class Rede(context: Context) {
    private val cm = context.getSystemService(ConnectivityManager::class.java)

    fun temInternet(): Boolean {
        val capacidades = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return capacidades.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capacidades.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
}
