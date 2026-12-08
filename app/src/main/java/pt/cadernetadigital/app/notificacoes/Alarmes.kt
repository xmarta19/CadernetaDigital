package pt.cadernetadigital.app.notificacoes

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import pt.cadernetadigital.app.CadernetaApp
import pt.cadernetadigital.app.data.Preferencias

/**
 * Alarmes dos lembretes, no próprio telemóvel. Os lembretes são exatos (USE_EXACT_ALARM, dada sem
 * perguntar a apps de agenda); se o sistema não deixar, tocam numa janela de 10 minutos.
 * Os de verificar no fim da aula podem atrasar.
 */
object Alarmes {

    /** Põe os [novos] alarmes e tira os que já não estão na lista. */
    fun agendar(ctx: Context, novos: List<Alarme>, prefs: Preferencias) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val ids = novos.map { it.id }.toSet()
        prefs.alarmes.filter { it.id !in ids }.forEach { cancelar(ctx, am, it.id) }
        val exatos = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        novos.forEach { a ->
            val pi = intencao(ctx, a)
            when {
                a.titulo == null -> am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, a.quando, pi)
                exatos -> am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, a.quando, pi)
                else -> am.setWindow(AlarmManager.RTC_WAKEUP, a.quando, JANELA, pi)
            }
        }
        prefs.alarmes = novos
    }

    /** Depois de reiniciar o telemóvel os alarmes perdem-se: volta a pôr os que ainda não passaram. */
    fun repor(ctx: Context, prefs: Preferencias) =
        agendar(ctx, prefs.alarmes.filter { it.quando > System.currentTimeMillis() }, prefs)

    fun cancelarTodos(ctx: Context, prefs: Preferencias) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        prefs.alarmes.forEach { cancelar(ctx, am, it.id) }
        prefs.alarmes = emptyList()
    }

    private fun cancelar(ctx: Context, am: AlarmManager, id: String) {
        PendingIntent.getBroadcast(ctx, 0, intent(ctx, id), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE)
            ?.let { am.cancel(it); it.cancel() }
    }

    private fun intencao(ctx: Context, a: Alarme): PendingIntent = PendingIntent.getBroadcast(
        ctx,
        0,
        intent(ctx, a.id).putExtra(TITULO, a.titulo).putExtra(TEXTO, a.texto),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    // A ação diferente separa os alarmes uns dos outros.
    private fun intent(ctx: Context, id: String) = Intent(ctx, AlarmeReceiver::class.java).setAction("alarme:$id")

    private const val JANELA = 10 * 60_000L

    const val TITULO = "titulo"
    const val TEXTO = "texto"
}

/** Mostra o lembrete ou, no fim de uma aula, manda verificar se ficou registada. */
class AlarmeReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val titulo = intent.getStringExtra(Alarmes.TITULO)
        if (titulo == null) {
            VerificarWorker.agora(ctx)
        } else {
            Avisador.mostrar(ctx, Avisador.LEMBRETES, intent.action.orEmpty(), titulo, intent.getStringExtra(Alarmes.TEXTO).orEmpty())
        }
    }
}

/** Ao ligar o telemóvel (ou depois de atualizar a app), volta a pôr os alarmes e a verificação. */
class ArranqueReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val container = (ctx.applicationContext as CadernetaApp).container
        if (container.utilizadorAtual() == null) return
        Alarmes.repor(ctx, container.preferencias)
        VerificarWorker.iniciar(ctx)
    }
}
