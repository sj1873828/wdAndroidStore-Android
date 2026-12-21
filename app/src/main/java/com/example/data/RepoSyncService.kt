package com.example.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.GitHubReposUtil
import com.example.model.RepoFilterSortUtil
import com.example.model.RepoSyncProgressState
import com.example.model.RepoVersionCompareUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class RepoSyncCompletionEvent {
    data class Finished(val result: RepoSyncResult) : RepoSyncCompletionEvent()
    data class Failed(val message: String, val cancelled: Boolean) : RepoSyncCompletionEvent()
}

object RepoSyncCoordinator {
    private val _progress = MutableStateFlow(RepoSyncProgressState())
    val progress: StateFlow<RepoSyncProgressState> = _progress.asStateFlow()

    private val _completions = MutableSharedFlow<RepoSyncCompletionEvent>(extraBufferCapacity = 4)
    val completions: SharedFlow<RepoSyncCompletionEvent> = _completions.asSharedFlow()

    @Volatile
    private var activeJob: Job? = null

    fun startSyncService(context: Context, targetSourceId: String? = null) {
        if (_progress.value.isSyncing) return
        val intent = Intent(context, RepoSyncService::class.java).apply {
            action = RepoSyncService.ACTION_START_SYNC
            if (!targetSourceId.isNullOrBlank()) {
                putExtra(RepoSyncService.EXTRA_TARGET_SOURCE_ID, targetSourceId)
            }
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun cancelSync(context: Context) {
        activeJob?.cancel()
        val intent = Intent(context, RepoSyncService::class.java).apply {
            action = RepoSyncService.ACTION_CANCEL_SYNC
        }
        runCatching { context.startService(intent) }
    }

    internal fun setActiveJob(job: Job?) {
        activeJob = job
    }

    internal fun updateProgress(isSyncing: Boolean, percent: Int, statusText: String) {
        _progress.value = RepoSyncProgressState(
            isSyncing = isSyncing,
            percent = percent.coerceIn(0, 100),
            statusText = statusText
        )
    }

    internal fun emitCompletion(event: RepoSyncCompletionEvent) {
        _completions.tryEmit(event)
    }
}

class RepoSyncService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var syncJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannels()

        when (intent?.action) {
            ACTION_CANCEL_SYNC -> {
                syncJob?.cancel()
                RepoSyncCoordinator.updateProgress(false, 0, "")
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START_SYNC, null -> {
                if (syncJob?.isActive == true) {
                    return START_NOT_STICKY
                }
                val targetSourceId = intent?.getStringExtra(EXTRA_TARGET_SOURCE_ID)?.takeIf { it.isNotBlank() }
                startForegroundWithProgress(0, "Preparando sincronización…")
                RepoSyncCoordinator.updateProgress(true, 0, "Preparando sincronización…")
                launchSync(targetSourceId)
            }
        }
        return START_NOT_STICKY
    }

    private fun launchSync(targetSourceId: String?) {
        val appContext = applicationContext
        val settingsRepo = SettingsRepository(appContext)
        val fdroidRepo = FdroidRepoRepository(appContext)
        val deviceAppManager = DeviceAppManager(appContext, settingsRepo)

        val job = serviceScope.launch {
            try {
                val settings = settingsRepo.getSettings()
                val enabledRepos = settings.repositories.filter { it.enabled }
                val gitHubRepos = settingsRepo.getCachedGitHubRepos(settings.normalizedBaseUrl)
                val enabledGitHubRepos = gitHubRepos.filter { it.enabled }

                val targetFdroid = when (targetSourceId) {
                    null -> enabledRepos
                    GitHubReposUtil.ALL_GITHUB_SOURCE_ID -> emptyList()
                    else -> enabledRepos.filter { it.id == targetSourceId }
                }
                val targetGitHub = when (targetSourceId) {
                    null -> enabledGitHubRepos
                    GitHubReposUtil.ALL_GITHUB_SOURCE_ID -> enabledGitHubRepos
                    else -> enabledGitHubRepos.filter { it.repoId == targetSourceId }
                }

                if (targetFdroid.isEmpty() && targetGitHub.isEmpty()) {
                    RepoSyncCoordinator.updateProgress(false, 0, "")
                    RepoSyncCoordinator.emitCompletion(
                        RepoSyncCompletionEvent.Failed(
                            message = if (targetSourceId != null) {
                                "No hay repositorios activos para el filtro seleccionado."
                            } else {
                                "No hay repositorios activos. Añade o activa uno en Ajustes → Repositorios."
                            },
                            cancelled = false
                        )
                    )
                    return@launch
                }

                val targetLabel = when (targetSourceId) {
                    null -> null
                    GitHubReposUtil.ALL_GITHUB_SOURCE_ID -> GitHubReposUtil.ALL_GITHUB_SOURCE_LABEL
                    else -> targetFdroid.firstOrNull()?.name ?: targetGitHub.firstOrNull()?.displayRepoName
                }

                var lastNotifiedPct = -1
                val result = fdroidRepo.syncRepositories(
                    repos = settings.repositories,
                    gitHubProjects = gitHubRepos,
                    targetSourceId = targetSourceId
                ) { pct, status ->
                    RepoSyncCoordinator.updateProgress(true, pct, status)
                    if (pct != lastNotifiedPct) {
                        lastNotifiedPct = pct
                        updateProgressNotification(pct, status)
                    }
                }

                val now = System.currentTimeMillis()
                result.syncedRepoCounts.forEach { (repoId, count) ->
                    settingsRepo.updateRepoSyncStats(
                        repoId = repoId,
                        syncedMillis = now,
                        appCount = count,
                        repoDescription = result.repoDescriptions[repoId]
                    )
                }
                if (result.gitHubProjectsMetadata.isNotEmpty()) {
                    val updatedList = gitHubRepos.map { existing ->
                        result.gitHubProjectsMetadata[existing.id] ?: existing
                    }
                    settingsRepo.saveCachedGitHubRepos(settings.normalizedBaseUrl, updatedList)
                }

                val installedByPkg = runCatching {
                    deviceAppManager.getInstalledApps(includeSystemApps = false)
                        .associateBy { it.packageName.lowercase() }
                }.getOrDefault(emptyMap())

                val appsForNotification = if (targetSourceId != null) {
                    result.apps.filter { RepoFilterSortUtil.matchesSourceFilter(it, targetSourceId) }
                } else {
                    result.apps
                }

                val updatesCount = appsForNotification.count { repoApp ->
                    val inst = installedByPkg[repoApp.packageName.lowercase()]
                    inst != null && RepoVersionCompareUtil.isVersionNewer(
                        candidate = repoApp.latest,
                        installed = inst,
                        isGitHubSource = repoApp.isGitHubSource
                    )
                }

                RepoSyncCoordinator.updateProgress(false, 100, "")
                RepoSyncCoordinator.emitCompletion(RepoSyncCompletionEvent.Finished(result))
                postCompletionNotification(
                    totalApps = if (targetLabel != null) {
                        result.syncedRepoCounts.values.sum()
                    } else {
                        result.apps.size
                    },
                    updatesCount = updatesCount,
                    failedRepos = result.failedRepos,
                    targetLabel = targetLabel
                )
            } catch (_: CancellationException) {
                RepoSyncCoordinator.updateProgress(false, 0, "")
                RepoSyncCoordinator.emitCompletion(
                    RepoSyncCompletionEvent.Failed("Sincronización cancelada", cancelled = true)
                )
            } catch (err: Exception) {
                RepoSyncCoordinator.updateProgress(false, 0, "")
                val msg = err.message ?: "Error al sincronizar repositorios"
                RepoSyncCoordinator.emitCompletion(
                    RepoSyncCompletionEvent.Failed(msg, cancelled = false)
                )
                postErrorNotification(msg)
            } finally {
                RepoSyncCoordinator.setActiveJob(null)
                stopForegroundCompat()
                stopSelf()
            }
        }
        syncJob = job
        RepoSyncCoordinator.setActiveJob(job)
    }

    override fun onDestroy() {
        syncJob?.cancel()
        RepoSyncCoordinator.setActiveJob(null)
        super.onDestroy()
    }

    private fun startForegroundWithProgress(percent: Int, statusText: String) {
        val notification = buildProgressNotification(percent, statusText)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID_PROGRESS,
                    notification,
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                    } else {
                        0
                    }
                )
            } else {
                startForeground(NOTIFICATION_ID_PROGRESS, notification)
            }
        }
    }

    private fun updateProgressNotification(percent: Int, statusText: String) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        runCatching {
            nm.notify(NOTIFICATION_ID_PROGRESS, buildProgressNotification(percent, statusText))
        }
    }

    private fun buildProgressNotification(percent: Int, statusText: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cancelIntent = PendingIntent.getService(
            this,
            101,
            Intent(this, RepoSyncService::class.java).apply { action = ACTION_CANCEL_SYNC },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val clamped = percent.coerceIn(0, 100)
        return NotificationCompat.Builder(this, CHANNEL_PROGRESS_ID)
            .setSmallIcon(R.drawable.ic_wdandroidstore_logo)
            .setContentTitle("Sincronizando repositorios ($clamped%)")
            .setContentText(statusText.ifBlank { "Descargando índices…" })
            .setProgress(100, clamped, clamped == 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(0, "Cancelar", cancelIntent)
            .build()
    }

    private fun postCompletionNotification(
        totalApps: Int,
        updatesCount: Int,
        failedRepos: List<Pair<String, String>>,
        targetLabel: String? = null
    ) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val openIntent = PendingIntent.getActivity(
            this,
            102,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = when {
            failedRepos.isEmpty() && targetLabel != null -> "$targetLabel actualizado"
            failedRepos.isEmpty() -> "Repositorios sincronizados"
            else -> "Sincronización parcial de repositorios"
        }
        val updatesSuffix = if (updatesCount > 0) {
            " · $updatesCount actualización(es) disponible(s)"
        } else {
            ""
        }
        val body = if (failedRepos.isEmpty()) {
            "$totalApps aplicaciones disponibles$updatesSuffix"
        } else {
            "$totalApps apps$updatesSuffix · Fallo en: ${failedRepos.joinToString { it.first }}"
        }

        val notif = NotificationCompat.Builder(this, CHANNEL_COMPLETE_ID)
            .setSmallIcon(R.drawable.ic_wdandroidstore_logo)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()

        runCatching { nm.notify(NOTIFICATION_ID_COMPLETE, notif) }
    }

    private fun postErrorNotification(errorMessage: String) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val notif = NotificationCompat.Builder(this, CHANNEL_COMPLETE_ID)
            .setSmallIcon(R.drawable.ic_wdandroidstore_logo)
            .setContentTitle("Error al sincronizar repositorios")
            .setContentText(errorMessage)
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(NOTIFICATION_ID_COMPLETE, notif) }
    }

    private fun stopForegroundCompat() {
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
    }

    private fun ensureChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            val progressChannel = NotificationChannel(
                CHANNEL_PROGRESS_ID,
                "Sincronización en curso",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Muestra el porcentaje de descarga al sincronizar repositorios"
                setShowBadge(false)
            }
            val completeChannel = NotificationChannel(
                CHANNEL_COMPLETE_ID,
                "Repositorios actualizados",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifica cuando finaliza la sincronización de repositorios"
            }
            nm.createNotificationChannel(progressChannel)
            nm.createNotificationChannel(completeChannel)
        }
    }

    companion object {
        const val ACTION_START_SYNC = "com.example.action.START_REPO_SYNC"
        const val ACTION_CANCEL_SYNC = "com.example.action.CANCEL_REPO_SYNC"
        const val EXTRA_TARGET_SOURCE_ID = "extra_target_source_id"
        private const val CHANNEL_PROGRESS_ID = "repo_sync_progress"
        private const val CHANNEL_COMPLETE_ID = "repo_sync_complete"
        private const val NOTIFICATION_ID_PROGRESS = 4201
        private const val NOTIFICATION_ID_COMPLETE = 4202
    }
}
