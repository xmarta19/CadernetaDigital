package pt.cadernetadigital.app.notificacoes

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import pt.cadernetadigital.app.MainActivity
import pt.cadernetadigital.app.R

/** Mostra as notificações nos dois canais: lembretes das aulas e mudanças na agenda. */
object Avisador {
    const val LEMBRETES = "lembretes"
    const val AGENDA = "agenda"

    /** Extra do toque numa notificação: a app volta ao primeiro separador. */
    const val EXTRA_ABRIR = "abrirPrincipal"

    private const val GRUPO = "caderneta"

    fun criarCanais(ctx: Context) {
        ctx.getSystemService(NotificationManager::class.java).createNotificationChannels(
            listOf(
                NotificationChannel(LEMBRETES, "Lembretes", NotificationManager.IMPORTANCE_DEFAULT),
                NotificationChannel(AGENDA, "Agenda", NotificationManager.IMPORTANCE_DEFAULT),
            ),
        )
    }

    /** Falso se a pessoa recusou a permissão ou desligou as notificações da app. */
    fun ligadas(ctx: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(ctx).areNotificationsEnabled()

    fun mostrar(ctx: Context, canal: String, chave: String, titulo: String, texto: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val abrir = PendingIntent.getActivity(
            ctx,
            0,
            Intent(ctx, MainActivity::class.java)
                .putExtra(EXTRA_ABRIR, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        fun nova() = NotificationCompat.Builder(ctx, canal)
            .setSmallIcon(R.drawable.ic_notificacao)
            .setColor(ContextCompat.getColor(ctx, R.color.verde))
            .setContentIntent(abrir)
            .setAutoCancel(true)
            .setGroup(GRUPO)
        val n = nova()
            .setContentTitle(titulo)
            .setContentText(texto.ifEmpty { null })
            .setCategory(if (canal == LEMBRETES) NotificationCompat.CATEGORY_REMINDER else NotificationCompat.CATEGORY_EVENT)
            .build()
        // O grupo é nosso: num grupo feito pelo Android, o toque não leva à agenda.
        val grupo = nova().setGroupSummary(true).setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN).build()
        NotificationManagerCompat.from(ctx).apply {
            notify(canal, chave.hashCode(), n)
            notify(GRUPO, 0, grupo)
        }
    }

    fun limpar(ctx: Context) = NotificationManagerCompat.from(ctx).cancelAll()
}
