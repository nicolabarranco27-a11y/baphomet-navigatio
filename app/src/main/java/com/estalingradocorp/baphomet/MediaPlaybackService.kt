package com.estalingradocorp.baphomet

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.util.Log

/**
 * Servicio de reproducción en primer plano: mantiene vivo el proceso mientras
 * hay contenido multimedia sonando, para que el audio/video del WebView
 * continúe con la pantalla apagada o con la app en segundo plano.
 *
 * Notificación minimalista (sin tarjeta multimedia): IMPORTANCE_LOW, sin
 * sonido ni vibración y sin MediaSession, de modo que no enciende la pantalla
 * ni muestra controles grandes en el candado.
 *
 * Solo se mantiene activo mientras la página reporta reproducción real;
 * si se pausa, el coordinador lo detiene a los pocos segundos.
 */
class MediaPlaybackService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            // Pausa el contenido real; si no, la página avisaría "reproduciendo"
            // de nuevo y el servicio volvería a arrancar en bucle.
            MediaPlaybackController.pauseAll()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            androidx.core.app.ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } catch (e: Exception) {
            // Si el sistema deniega el primer plano, la app sigue funcionando
            // (solo se pierde la continuidad con la pantalla apagada).
            Log.w(TAG, "No se pudo iniciar el servicio en primer plano", e)
            stopSelf()
            return START_NOT_STICKY
        }
        return START_NOT_STICKY
    }

    private fun buildNotification(): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopSelf = PendingIntent.getService(
            this,
            1,
            Intent(this, MediaPlaybackService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_play)
            .setContentTitle(getString(R.string.media_notification_title))
            .setContentText(getString(R.string.media_notification_text))
            .setContentIntent(openApp)
            .addAction(
                Notification.Action.Builder(
                    null,
                    getString(R.string.media_notification_stop),
                    stopSelf
                ).build()
            )
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .build()
    }

    companion object {
        private const val TAG = "MediaPlaybackService"
        private const val CHANNEL_ID = "media_playback"
        private const val NOTIFICATION_ID = 42
        private const val ACTION_STOP = "com.estalingradocorp.baphomet.action.STOP_MEDIA"

        fun start(context: Context) {
            ensureChannel(context)
            try {
                context.startForegroundService(
                    Intent(context, MediaPlaybackService::class.java)
                )
            } catch (e: Exception) {
                Log.w(TAG, "No se pudo arrancar el servicio de reproducción", e)
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, MediaPlaybackService::class.java))
            } catch (_: Exception) {
            }
        }

        private fun ensureChannel(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.media_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }
}
