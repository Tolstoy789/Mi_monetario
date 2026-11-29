package cl.clpconversor.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import cl.clpconversor.R
import cl.clpconversor.domain.usecase.AlertFiring
import cl.clpconversor.domain.usecase.AlertTexts
import cl.clpconversor.ui.common.LaunchIntents
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Muestra las alertas de precio como notificaciones. */
@Singleton
class AlertNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(CHANNEL_ID, "Alertas de precio", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Avisos cuando un valor cruza el límite que definiste"
        }
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    /** En Android 13+ hace falta el permiso de notificaciones (se pide al crear la primera alerta). */
    fun canNotify(): Boolean {
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    @SuppressLint("MissingPermission") // revisado en canNotify()
    fun show(firing: AlertFiring) {
        if (!canNotify()) return
        val requestCode = firing.alert.id.hashCode()
        val pending = PendingIntent.getActivity(
            context,
            requestCode,
            LaunchIntents.convert(context, firing.instrument),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val body = AlertTexts.body(firing)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_clp)
            .setColor(ACCENT)
            .setContentTitle(AlertTexts.title(firing))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(requestCode, notification)
    }

    private companion object {
        const val CHANNEL_ID = "price_alerts"
        const val ACCENT = 0xFF10B981.toInt()
    }
}
