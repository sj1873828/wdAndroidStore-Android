package com.example.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.model.SdkVersionUtil
import java.util.Locale
import kotlin.math.abs

class UpdateNotificationManager(private val context: Context) {

    private val notificationManager: NotificationManager?
        get() = context.getSystemService(NotificationManager::class.java)

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = notificationManager ?: return
        val progressChannel = NotificationChannel(
            CHANNEL_DOWNLOAD_PROGRESS_ID,
            "Descargas de actualizaciones",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Muestra el progreso individual de cada APK en descarga"
            setShowBadge(false)
        }
        val readyChannel = NotificationChannel(
            CHANNEL_DOWNLOAD_READY_ID,
            "Actualizaciones listas para instalar",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Notifica cuando un APK descargado está listo para instalar"
        }
        val storeSyncChannel = NotificationChannel(
            CHANNEL_STORE_SYNC_ID,
            "Actualización de wdStore WebDAV",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Muestra el estado de conexión con el servidor WebDAV de wdStore"
            setShowBadge(false)
        }
        nm.createNotificationChannel(progressChannel)
        nm.createNotificationChannel(readyChannel)
        nm.createNotificationChannel(storeSyncChannel)
    }

    fun showDownloadProgress(
        packageName: String,
        appName: String,
        versionName: String,
        downloadedBytes: Long,
        totalBytes: Long
    ) {
        ensureChannels()
        val nm = notificationManager ?: return
        val indeterminate = totalBytes <= 0L
        val percent = if (!indeterminate) {
            ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
        } else {
            0
        }
        val sizeSummary = if (!indeterminate) {
            "${SdkVersionUtil.formatFileSize(downloadedBytes)} / ${SdkVersionUtil.formatFileSize(totalBytes)} ($percent%)"
        } else if (downloadedBytes > 0L) {
            SdkVersionUtil.formatFileSize(downloadedBytes)
        } else {
            "Iniciando descarga…"
        }

        val notif = NotificationCompat.Builder(context, CHANNEL_DOWNLOAD_PROGRESS_ID)
            .setSmallIcon(R.drawable.ic_wdandroidstore_logo)
            .setContentTitle("Descargando $appName v$versionName")
            .setContentText(sizeSummary)
            .setProgress(100, percent, indeterminate)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(createOpenAppIntent(packageName))
            .build()

        runCatching { nm.notify(notificationIdForPackage(packageName), notif) }
    }

    fun showDownloadCompleteReadyToInstall(
        packageName: String,
        appName: String,
        versionName: String,
        versionCode: Long
    ) {
        ensureChannels()
        val nm = notificationManager ?: return
        val installPendingIntent = createInstallPendingIntent(packageName, versionCode)

        val notif = NotificationCompat.Builder(context, CHANNEL_DOWNLOAD_READY_ID)
            .setSmallIcon(R.drawable.ic_wdandroidstore_logo)
            .setContentTitle("$appName v$versionName descargada")
            .setContentText("APK lista para instalar en el dispositivo")
            .setOngoing(false)
            .setAutoCancel(true)
            .setContentIntent(createOpenAppIntent(packageName))
            .addAction(
                android.R.drawable.stat_sys_download_done,
                "Instalar",
                installPendingIntent
            )
            .build()

        runCatching { nm.notify(notificationIdForPackage(packageName), notif) }
    }

    fun showDownloadError(
        packageName: String,
        appName: String,
        errorMessage: String
    ) {
        ensureChannels()
        val nm = notificationManager ?: return
        val notif = NotificationCompat.Builder(context, CHANNEL_DOWNLOAD_READY_ID)
            .setSmallIcon(R.drawable.ic_wdandroidstore_logo)
            .setContentTitle("Error al descargar $appName")
            .setContentText(errorMessage.ifBlank { "No se pudo completar la descarga" })
            .setStyle(NotificationCompat.BigTextStyle().bigText(errorMessage))
            .setOngoing(false)
            .setAutoCancel(true)
            .setContentIntent(createOpenAppIntent(packageName))
            .build()

        runCatching { nm.notify(notificationIdForPackage(packageName), notif) }
    }

    fun cancelPackageNotification(packageName: String) {
        runCatching { notificationManager?.cancel(notificationIdForPackage(packageName)) }
    }

    fun showStoreRefreshing(serverUrl: String) {
        ensureChannels()
        val nm = notificationManager ?: return
        val notif = NotificationCompat.Builder(context, CHANNEL_STORE_SYNC_ID)
            .setSmallIcon(R.drawable.ic_wdandroidstore_logo)
            .setContentTitle("Conectando con servidor WebDAV")
            .setContentText("Actualizando aplicaciones de wdStore desde $serverUrl…")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("Conectando con el servidor WebDAV ($serverUrl) para actualizar las aplicaciones de la tienda…")
            )
            .setProgress(0, 0, true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(createOpenStoreTabIntent())
            .build()

        runCatching { nm.notify(NOTIFICATION_ID_STORE_REFRESH, notif) }
    }

    fun showStoreRefreshComplete(appCount: Int, updateCount: Int) {
        ensureChannels()
        val nm = notificationManager ?: return
        val detail = if (updateCount > 0) {
            "$appCount app(s) en wdStore · $updateCount nueva(s) versión(es) instalada(s)"
        } else {
            "$appCount app(s) sincronizadas desde el servidor WebDAV"
        }
        val notif = NotificationCompat.Builder(context, CHANNEL_STORE_SYNC_ID)
            .setSmallIcon(R.drawable.ic_wdandroidstore_logo)
            .setContentTitle("wdStore actualizada")
            .setContentText(detail)
            .setOngoing(false)
            .setAutoCancel(true)
            .setContentIntent(createOpenStoreTabIntent())
            .build()

        runCatching { nm.notify(NOTIFICATION_ID_STORE_REFRESH, notif) }
    }

    fun showStoreRefreshError(errorMessage: String) {
        ensureChannels()
        val nm = notificationManager ?: return
        val notif = NotificationCompat.Builder(context, CHANNEL_STORE_SYNC_ID)
            .setSmallIcon(R.drawable.ic_wdandroidstore_logo)
            .setContentTitle("Error al actualizar wdStore")
            .setContentText(errorMessage.ifBlank { "No se pudo conectar al servidor WebDAV" })
            .setStyle(NotificationCompat.BigTextStyle().bigText(errorMessage))
            .setOngoing(false)
            .setAutoCancel(true)
            .setContentIntent(createOpenStoreTabIntent())
            .build()

        runCatching { nm.notify(NOTIFICATION_ID_STORE_REFRESH, notif) }
    }

    private fun createOpenAppIntent(packageName: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_UPDATES_TAB
            putExtra(EXTRA_PACKAGE_NAME, packageName)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val reqCode = 20000 + abs(packageName.lowercase(Locale.ROOT).hashCode() % 10000)
        return PendingIntent.getActivity(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createInstallPendingIntent(packageName: String, versionCode: Long): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_INSTALL_DOWNLOADED_UPDATE
            putExtra(EXTRA_PACKAGE_NAME, packageName)
            putExtra(EXTRA_VERSION_CODE, versionCode)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val reqCode = 30000 + abs(packageName.lowercase(Locale.ROOT).hashCode() % 10000)
        return PendingIntent.getActivity(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createOpenStoreTabIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_STORE_TAB
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            40001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val ACTION_INSTALL_DOWNLOADED_UPDATE = "com.example.wdandroidstore.INSTALL_DOWNLOADED_UPDATE"
        const val ACTION_OPEN_UPDATES_TAB = "com.example.wdandroidstore.OPEN_UPDATES_TAB"
        const val ACTION_OPEN_STORE_TAB = "com.example.wdandroidstore.OPEN_STORE_TAB"
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
        const val EXTRA_VERSION_CODE = "extra_version_code"

        const val CHANNEL_DOWNLOAD_PROGRESS_ID = "update_downloads_progress"
        const val CHANNEL_DOWNLOAD_READY_ID = "update_downloads_ready"
        const val CHANNEL_STORE_SYNC_ID = "store_sync_status"

        const val NOTIFICATION_ID_STORE_REFRESH = 4301
        private const val BASE_PACKAGE_NOTIFICATION_ID = 6100

        fun notificationIdForPackage(packageName: String): Int {
            return BASE_PACKAGE_NOTIFICATION_ID + abs(packageName.lowercase(Locale.ROOT).hashCode() % 10000)
        }
    }
}
