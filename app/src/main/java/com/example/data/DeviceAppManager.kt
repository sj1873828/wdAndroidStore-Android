package com.example.data

import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Process
import android.os.storage.StorageManager
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.example.model.ExternalAppStore
import com.example.model.InstalledAppInfo
import com.example.model.InstalledAppPermission
import com.example.model.LocalApkMetadata
import com.example.model.PendingInstallRecord
import com.example.model.PermissionLabelUtil
import com.example.model.StoreVersion
import android.app.PendingIntent
import android.content.pm.PackageInstaller
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.Locale
import kotlin.coroutines.coroutineContext

class DeviceAppManager(
    private val context: Context,
    private val settingsRepository: SettingsRepository
) {
    private val packageManager: PackageManager = context.packageManager

    // Bounded LRU cache for 48dp downsampled app icons (keeps RAM low on old devices)
    private val iconCache = object : LruCache<String, ImageBitmap>(120) {}

    suspend fun getInstalledApps(includeSystemApps: Boolean): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val packages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getInstalledPackages(
                PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            @Suppress("DEPRECATION")
            packageManager.getInstalledPackages(PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            @Suppress("DEPRECATION")
            packageManager.getInstalledPackages(PackageManager.GET_SIGNATURES)
        }

        packages.mapNotNull { pkgInfo ->
            val appInfo = pkgInfo.applicationInfo ?: return@mapNotNull null
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            if (!includeSystemApps && isSystem) return@mapNotNull null

            val sourcePath = appInfo.sourceDir ?: return@mapNotNull null
            val apkFile = File(sourcePath)
            val label = runCatching { appInfo.loadLabel(packageManager).toString() }
                .getOrDefault(pkgInfo.packageName)

            InstalledAppInfo(
                packageName = pkgInfo.packageName,
                appName = label,
                versionName = pkgInfo.versionName ?: "1.0",
                versionCode = PackageInfoCompat.getLongVersionCode(pkgInfo),
                apkPath = sourcePath,
                apkSizeBytes = if (apkFile.exists()) apkFile.length() else 0L,
                minSdk = appInfo.minSdkVersion,
                targetSdk = appInfo.targetSdkVersion,
                isSystemApp = isSystem,
                lastUpdateTime = pkgInfo.lastUpdateTime,
                signerSha256 = extractSigningSha256(pkgInfo)
            )
        }.sortedByDescending { it.lastUpdateTime }
    }

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun buildUsageStatsSettingsIntent(): Intent {
        return Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    suspend fun queryCacheSizes(packageNames: List<String>): Map<String, Long> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || !hasUsageStatsPermission()) {
            return@withContext emptyMap()
        }
        val statsManager = context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager
            ?: return@withContext emptyMap()
        val userHandle = Process.myUserHandle()
        val result = HashMap<String, Long>(packageNames.size)
        for (pkg in packageNames) {
            runCatching {
                val stats = statsManager.queryStatsForPackage(StorageManager.UUID_DEFAULT, pkg, userHandle)
                result[pkg] = stats.cacheBytes
            }
        }
        result
    }

    fun launchUninstall(packageName: String) {
        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun isPackageInstalled(packageName: String): Boolean {
        return getInstalledPackageInfo(packageName) != null
    }

    suspend fun loadInstalledAppIcon(packageName: String): ImageBitmap? = withContext(Dispatchers.IO) {
        iconCache.get(packageName)?.let { return@withContext it }
        runCatching {
            val drawable = packageManager.getApplicationIcon(packageName)
            val bmp = drawableToBitmap(drawable, 120)
            val imgBmp = bmp.asImageBitmap()
            iconCache.put(packageName, imgBmp)
            imgBmp
        }.getOrNull()
    }

    suspend fun extractAppIconPng(packageName: String): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            val drawable = packageManager.getApplicationIcon(packageName)
            val bmp = drawableToBitmap(drawable, 192)
            val baos = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.PNG, 95, baos)
            bmp.recycle()
            baos.toByteArray()
        }.getOrNull()
    }

    suspend fun parsePickedApk(uri: Uri): LocalApkMetadata = withContext(Dispatchers.IO) {
        val tmpDir = File(context.cacheDir, "upload_tmp").apply { mkdirs() }
        val originalName = queryDisplayName(uri) ?: "app_${System.currentTimeMillis()}.apk"
        if (!originalName.endsWith(".apk", ignoreCase = true)) {
            // Still try parsing, in case file provider stripped extension
        }
        val tmpFile = File(tmpDir, "picked_${System.currentTimeMillis()}.apk")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(tmpFile).use { output ->
                input.copyTo(output, bufferSize = 32 * 1024)
            }
        } ?: throw IOException("No se pudo leer el archivo APK seleccionado.")

        val pkgInfo = getArchiveInfo(tmpFile.absolutePath)
            ?: run {
                tmpFile.delete()
                throw IOException("El archivo seleccionado no es un APK válido.")
            }

        val appInfo = pkgInfo.applicationInfo?.apply {
            sourceDir = tmpFile.absolutePath
            publicSourceDir = tmpFile.absolutePath
        }
        val label = appInfo?.let {
            runCatching { it.loadLabel(packageManager).toString() }.getOrNull()
        }?.takeIf { it.isNotBlank() } ?: originalName.removeSuffix(".apk")

        val iconBytes = appInfo?.let {
            runCatching {
                val drawable = it.loadIcon(packageManager)
                val bmp = drawableToBitmap(drawable, 192)
                val out = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
                bmp.recycle()
                out.toByteArray()
            }.getOrNull()
        }

        LocalApkMetadata(
            filePath = tmpFile.absolutePath,
            originalFileName = originalName,
            appName = label,
            packageName = pkgInfo.packageName,
            versionName = pkgInfo.versionName ?: "1.0",
            versionCode = PackageInfoCompat.getLongVersionCode(pkgInfo),
            minSdk = appInfo?.minSdkVersion ?: 0,
            sizeBytes = tmpFile.length(),
            iconPngBytes = iconBytes
        )
    }

    suspend fun downloadApkToDownloads(
        webDavClient: WebDavClient,
        appName: String,
        version: StoreVersion,
        onProgress: (Long, Long) -> Unit
    ): PendingInstallRecord = withContext(Dispatchers.IO) {
        val safeBase = appName.replace(Regex("""[\\/:*?"<>|]"""), "_").trim()
        val safeFile = "${safeBase}_${version.fileName}".replace(" ", "_")

        val targetDir = File(context.cacheDir, "install_tmp").apply { mkdirs() }
        val destFile = File(targetDir, safeFile)
        val partFile = File(targetDir, "$safeFile.part")
        runCatching { partFile.delete() }

        try {
            webDavClient.downloadToOutputStream(
                url = version.url,
                outputProvider = { BufferedOutputStream(FileOutputStream(partFile), 64 * 1024) },
                onProgress = onProgress
            )
            runCatching { destFile.delete() }
            if (!partFile.renameTo(destFile)) {
                partFile.copyTo(destFile, overwrite = true)
                runCatching { partFile.delete() }
            }
        } catch (t: Throwable) {
            runCatching { partFile.delete() }
            runCatching { destFile.delete() }
            throw t
        }

        val fileUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", destFile)

        // Inspect downloaded APK directly on disk only if metadata wasn't already cached
        var detectedPkg = version.packageName.orEmpty()
        var detectedVerCode = version.versionCode
        var detectedMinSdk = version.minSdk
        if (detectedPkg.isBlank() || detectedVerCode <= 0L) {
            val info = getArchiveInfo(destFile.absolutePath)
            if (info != null) {
                detectedPkg = info.packageName
                detectedVerCode = PackageInfoCompat.getLongVersionCode(info)
                detectedMinSdk = info.applicationInfo?.minSdkVersion ?: detectedMinSdk
                settingsRepository.cacheApkHint(
                    versionUrl = version.url,
                    packageName = detectedPkg,
                    minSdk = detectedMinSdk,
                    versionCode = detectedVerCode
                )
            }
        }

        val record = PendingInstallRecord(
            packageName = detectedPkg,
            versionCode = detectedVerCode,
            appName = appName,
            fileUriString = fileUri.toString(),
            filePath = destFile.absolutePath
        )
        settingsRepository.addPendingInstall(record)
        record
    }

    suspend fun prepareShareFilesForInstalled(apps: List<InstalledAppInfo>): List<Uri> = withContext(Dispatchers.IO) {
        val shareDir = File(context.cacheDir, "share_tmp").apply { mkdirs() }
        val uris = mutableListOf<Uri>()
        for (app in apps) {
            val src = File(app.apkPath)
            if (!src.exists()) continue
            val cleanBase = app.appName.replace(Regex("""[\\/:*?"<>|]"""), "_").trim().replace(" ", "_")
            val cleanVer = app.versionName.replace(Regex("""[\\/:*?"<>|]"""), "_").trim().replace(" ", "_")
            val destFile = File(shareDir, "${cleanBase}_v${cleanVer}.apk")
            src.inputStream().use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output, 32 * 1024)
                }
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", destFile)
            uris.add(uri)
        }
        uris
    }

    suspend fun downloadApkToShareCache(
        webDavClient: WebDavClient,
        appName: String,
        version: StoreVersion,
        onProgress: (Long, Long) -> Unit
    ): Uri = withContext(Dispatchers.IO) {
        val shareDir = File(context.cacheDir, "share_tmp").apply { mkdirs() }
        val cleanBase = appName.replace(Regex("""[\\/:*?"<>|]"""), "_").trim().replace(" ", "_")
        val safeFile = "${cleanBase}_${version.fileName}".replace(" ", "_")
        val destFile = File(shareDir, safeFile)
        try {
            webDavClient.downloadToOutputStream(
                url = version.url,
                outputProvider = { FileOutputStream(destFile) },
                onProgress = onProgress
            )
        } catch (t: Throwable) {
            runCatching { destFile.delete() }
            throw t
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", destFile)
    }

    fun launchShareChooser(uris: List<Uri>, title: String) {
        if (uris.isEmpty()) return
        val shareIntent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.android.package-archive"
                putExtra(Intent.EXTRA_STREAM, uris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "application/vnd.android.package-archive"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        val chooser = Intent.createChooser(shareIntent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun buildInstallSourcesSettingsIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    suspend fun downloadHttpApkToDownloads(
        httpClient: OkHttpClient,
        appName: String,
        packageName: String,
        versionName: String,
        versionCode: Long,
        apkUrl: String,
        expectedSize: Long,
        onProgress: (Long, Long) -> Unit,
        apkFileName: String = ""
    ): PendingInstallRecord = withContext(Dispatchers.IO) {
        val safeBase = appName.replace(Regex("""[\\/:*?"<>|]"""), "_").trim().ifBlank { packageName }
        val safeVer = versionName.replace(Regex("""[\\/:*?"<>|]"""), "_").trim()
        val safeAsset = apkFileName.substringBeforeLast('.')
            .replace(Regex("""[\\/:*?"<>|]"""), "_")
            .trim()
            .take(48)
        val safeFile = if (safeAsset.isNotBlank() && !safeAsset.equals(safeBase, ignoreCase = true)) {
            "${safeBase}_${safeVer}_${safeAsset}.apk"
        } else {
            "${safeBase}_${safeVer}.apk"
        }.replace(" ", "_")

        val targetDir = File(context.cacheDir, "install_tmp").apply { mkdirs() }
        val destFile = File(targetDir, safeFile)
        val partFile = File(targetDir, "$safeFile.part")
        runCatching { partFile.delete() }

        val downloadToStream: suspend (OutputStream) -> Unit = { outStream ->
            val job = coroutineContext[Job]
            val request = Request.Builder()
                .url(apkUrl)
                .header("User-Agent", "wdAndroidStore/1.0")
                .get()
                .build()
            val call = httpClient.newCall(request)
            val handle = job?.invokeOnCompletion { cause -> if (cause != null) call.cancel() }
            try {
                call.execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("Error al descargar APK (HTTP ${response.code})")
                    }
                    val body = response.body ?: throw IOException("Respuesta vacía del servidor")
                    val total = body.contentLength().takeIf { it > 0L } ?: expectedSize
                    body.byteStream().use { input ->
                        val buffer = ByteArray(64 * 1024)
                        var downloaded = 0L
                        var lastEmit = 0L
                        while (true) {
                            if (job?.isCancelled == true) {
                                throw CancellationException("Descarga cancelada")
                            }
                            val read = input.read(buffer)
                            if (read == -1) break
                            outStream.write(buffer, 0, read)
                            downloaded += read
                            if (downloaded - lastEmit >= 64 * 1024 || downloaded == total) {
                                lastEmit = downloaded
                                onProgress(downloaded, total)
                            }
                        }
                        outStream.flush()
                        onProgress(downloaded, total)
                    }
                }
            } finally {
                handle?.dispose()
            }
        }

        try {
            BufferedOutputStream(FileOutputStream(partFile), 64 * 1024).use { downloadToStream(it) }
            runCatching { destFile.delete() }
            if (!partFile.renameTo(destFile)) {
                partFile.copyTo(destFile, overwrite = true)
                runCatching { partFile.delete() }
            }
        } catch (t: Throwable) {
            runCatching { partFile.delete() }
            runCatching { destFile.delete() }
            throw t
        }
        val fileUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", destFile)

        val record = PendingInstallRecord(
            packageName = packageName,
            versionCode = versionCode,
            appName = appName,
            fileUriString = fileUri.toString(),
            filePath = destFile.absolutePath
        )
        settingsRepository.addPendingInstall(record)
        record
    }

    suspend fun saveApkRecordToUserDownloads(record: PendingInstallRecord): String =
        withContext(Dispatchers.IO) {
            val sourceFile = record.filePath?.takeIf { it.isNotBlank() }?.let(::File)
                ?.takeIf { it.exists() && it.length() > 0L }
            val displayName = (sourceFile?.name ?: "${record.appName}_${record.versionCode}.apk")
                .replace(Regex("""[\\/:*?"<>|]"""), "_")
                .ifBlank { "aplicacion.apk" }
            val mimeType = "application/vnd.android.package-archive"

            fun openSource(): InputStream = sourceFile?.inputStream()
                ?: context.contentResolver.openInputStream(Uri.parse(record.fileUriString))
                ?: throw IOException("No se pudo leer el APK descargado")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IOException("No se pudo crear el archivo en Descargas")
                try {
                    val output = resolver.openOutputStream(uri)
                        ?: throw IOException("No se pudo escribir en Descargas")
                    openSource().use { input ->
                        BufferedOutputStream(output, 64 * 1024).use { buffered ->
                            input.copyTo(buffered, 64 * 1024)
                        }
                    }
                    val doneValues = ContentValues().apply {
                        put(MediaStore.Downloads.IS_PENDING, 0)
                    }
                    resolver.update(uri, doneValues, null, null)
                } catch (t: Throwable) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw t
                }
                val savedName = resolver.query(
                    uri,
                    arrayOf(MediaStore.Downloads.DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                } ?: displayName
                "Download/$savedName"
            } else {
                @Suppress("DEPRECATION")
                val downloadsDir = Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_DOWNLOADS
                ).apply { mkdirs() }
                var destFile = File(downloadsDir, displayName)
                if (destFile.exists()) {
                    val baseName = displayName.removeSuffix(".apk")
                    var suffix = 1
                    while (destFile.exists()) {
                        destFile = File(downloadsDir, "$baseName ($suffix).apk")
                        suffix++
                    }
                }
                try {
                    openSource().use { input ->
                        BufferedOutputStream(FileOutputStream(destFile), 64 * 1024).use { output ->
                            input.copyTo(output, 64 * 1024)
                        }
                    }
                } catch (t: Throwable) {
                    runCatching { destFile.delete() }
                    throw t
                }
                "Download/${destFile.name}"
            }
        }

    suspend fun findDownloadedApkRecord(packageName: String, versionCode: Long): PendingInstallRecord? =
        withContext(Dispatchers.IO) {
            if (packageName.isBlank()) return@withContext null
            val records = settingsRepository.getPendingInstalls()
            if (records.isEmpty()) return@withContext null

            val matching = records.asReversed().filter { rec ->
                rec.packageName.equals(packageName, ignoreCase = true) &&
                    (versionCode <= 0L || rec.versionCode == versionCode)
            }
            val valid = matching.firstOrNull { isPendingRecordValid(it) }
            val stale = matching.filter { it != valid && !isPendingRecordValid(it) }
            if (stale.isNotEmpty()) {
                settingsRepository.removePendingInstalls(stale)
            }
            valid
        }

    fun isPendingRecordValid(record: PendingInstallRecord): Boolean {
        val path = record.filePath
        if (!path.isNullOrBlank()) {
            val file = File(path)
            if (file.exists() && file.length() > 0L) return true
        }
        return runCatching {
            val uri = Uri.parse(record.fileUriString)
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                afd.length > 0L || afd.parcelFileDescriptor.statSize > 0L
            } ?: false
        }.getOrDefault(false)
    }

    suspend fun buildApkInstallerIntent(record: PendingInstallRecord): Intent {
        val fpAuthority = "${context.packageName}.fileprovider"
        val directFile = record.filePath?.takeIf { it.isNotBlank() }?.let(::File)
        val shareableUri = if (directFile != null && directFile.exists() && directFile.length() > 0L) {
            FileProvider.getUriForFile(context, fpAuthority, directFile)
        } else {
            withContext(Dispatchers.IO) {
                resolveShareableApkUri(record)
            }
        }
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(shareableUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun launchApkInstaller(record: PendingInstallRecord) {
        val intent = buildApkInstallerIntent(record)
        context.startActivity(intent)
    }

    private fun resolveShareableApkUri(record: PendingInstallRecord): Uri {
        val fpAuthority = "${context.packageName}.fileprovider"
        val directPath = record.filePath
        if (!directPath.isNullOrBlank()) {
            val file = File(directPath)
            if (file.exists() && file.length() > 0L) {
                return FileProvider.getUriForFile(context, fpAuthority, file)
            }
        }
        val rawUri = Uri.parse(record.fileUriString)
        if (rawUri.scheme == "content" && rawUri.authority == fpAuthority) {
            return rawUri
        }
        val tmpDir = File(context.cacheDir, "install_tmp").apply { mkdirs() }
        val uriTag = record.fileUriString.hashCode().toUInt().toString(16)
        val base = record.packageName.ifBlank { record.appName }.ifBlank { "update" }
            .replace(Regex("""[^A-Za-z0-9._-]"""), "_")
            .take(48)
        val versionSuffix = if (record.versionCode > 0L) "_${record.versionCode}" else ""
        val destFile = File(tmpDir, "${base}${versionSuffix}_$uriTag.apk")
        if (destFile.exists() && destFile.length() > 0L) {
            return FileProvider.getUriForFile(context, fpAuthority, destFile)
        }
        val copied = runCatching {
            context.contentResolver.openInputStream(rawUri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output, 32 * 1024)
                }
            }
            destFile.exists() && destFile.length() > 0L
        }.getOrDefault(false)
        if (copied) {
            return FileProvider.getUriForFile(context, fpAuthority, destFile)
        }
        runCatching { destFile.delete() }
        return rawUri
    }

    suspend fun installViaPackageInstallerSession(
        record: PendingInstallRecord,
        unattended: Boolean
    ): Int = withContext(Dispatchers.IO) {
        val uri = Uri.parse(record.fileUriString)
        val packageInstaller = packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            if (record.packageName.isNotBlank() && !record.packageName.startsWith("github.", ignoreCase = true)) {
                setAppPackageName(record.packageName)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                setInstallReason(PackageManager.INSTALL_REASON_USER)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(
                    if (unattended) {
                        PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED
                    } else {
                        PackageInstaller.SessionParams.USER_ACTION_REQUIRED
                    }
                )
            }
        }
        val sessionId = packageInstaller.createSession(params)
        val session = packageInstaller.openSession(sessionId)
        try {
            val sizeBytes = record.filePath?.let { File(it).length() }?.takeIf { it > 0L } ?: -1L
            val input: InputStream = record.filePath?.let { path ->
                val f = File(path)
                if (f.exists()) f.inputStream() else null
            } ?: context.contentResolver.openInputStream(uri)
                ?: throw IOException("No se pudo abrir el APK descargado para instalar")

            input.use { src ->
                session.openWrite("package_${sessionId}", 0, sizeBytes).use { dst ->
                    src.copyTo(dst, 32 * 1024)
                    session.fsync(dst)
                }
            }

            val callbackIntent = Intent(ACTION_INSTALL_SESSION_STATUS).apply {
                setPackage(context.packageName)
                putExtra(EXTRA_INSTALL_APP_NAME, record.appName)
                putExtra(EXTRA_INSTALL_PKG, record.packageName)
                putExtra(EXTRA_SESSION_ID, sessionId)
            }
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pendingIntent = PendingIntent.getBroadcast(context, sessionId, callbackIntent, flags)
            session.commit(pendingIntent.intentSender)
            sessionId
        } catch (t: Throwable) {
            runCatching { session.abandon() }
            throw t
        }
    }

    fun launchInstalledApp(packageName: String): Boolean {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName) ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }

    suspend fun getInstalledAppPermissions(packageName: String): List<InstalledAppPermission> = withContext(Dispatchers.IO) {
        val pkgInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
            }
        }.getOrNull() ?: return@withContext emptyList()

        val requested = pkgInfo.requestedPermissions ?: return@withContext emptyList()
        val flags = pkgInfo.requestedPermissionsFlags
        requested.mapIndexed { index, permName ->
            val isGranted = flags != null &&
                index < flags.size &&
                (flags[index] and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
            val sysLabel = runCatching {
                val permInfo = packageManager.getPermissionInfo(permName, 0)
                permInfo.loadLabel(packageManager)?.toString()?.takeIf {
                    it.isNotBlank() && !it.equals(permName, ignoreCase = true)
                }
            }.getOrNull()
            InstalledAppPermission(
                name = permName,
                label = PermissionLabelUtil.formatSpanishOrFallback(permName, sysLabel),
                isGranted = isGranted
            )
        }.distinctBy { it.name }
            .sortedWith(
                compareByDescending<InstalledAppPermission> { it.isGranted }
                    .thenBy { it.label.lowercase(java.util.Locale.getDefault()) }
            )
    }

    fun findInstalledExternalStores(): Set<ExternalAppStore> {
        return ExternalAppStore.entries.filterTo(mutableSetOf()) { store ->
            store.targetPackages.any { pkg -> isPackageInstalled(pkg) }
        }
    }

    fun buildExternalStoreIntent(packageName: String, store: ExternalAppStore): Intent? {
        val installedClientPkg = store.targetPackages.firstOrNull { isPackageInstalled(it) }
        return when {
            installedClientPkg != null -> {
                Intent(Intent.ACTION_VIEW, Uri.parse(store.marketUrl(packageName))).apply {
                    setPackage(installedClientPkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            store == ExternalAppStore.SYSTEM_CHOOSER -> {
                val baseIntent = Intent(Intent.ACTION_VIEW, Uri.parse(store.marketUrl(packageName)))
                Intent.createChooser(baseIntent, "Abrir en tienda").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            else -> {
                val web = store.webUrl(packageName) ?: return null
                Intent(Intent.ACTION_VIEW, Uri.parse(web)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
        }
    }

    fun openPackageInExternalStore(packageName: String, store: ExternalAppStore): Result<Unit> {
        val intent = buildExternalStoreIntent(packageName, store)
            ?: return Result.failure(IllegalStateException("${store.label} no está instalada en este dispositivo"))
        return runCatching {
            context.startActivity(intent)
        }.recoverCatching { err ->
            val fallbackWeb = store.webUrl(packageName)
            if (fallbackWeb != null) {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(fallbackWeb)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } else {
                throw err
            }
        }
    }

    companion object {
        const val ACTION_INSTALL_SESSION_STATUS = "com.example.wdandroidstore.INSTALL_SESSION_STATUS"
        const val EXTRA_INSTALL_APP_NAME = "extra_install_app_name"
        const val EXTRA_INSTALL_PKG = "extra_install_pkg"
        const val EXTRA_SESSION_ID = "extra_session_id"
    }

    suspend fun cleanupCompletedInstalls(): Int = withContext(Dispatchers.IO) {
        val pending = settingsRepository.getPendingInstalls()
        if (pending.isEmpty()) return@withContext 0

        val completed = mutableListOf<PendingInstallRecord>()
        for (item in pending) {
            if (item.packageName.isBlank()) continue
            val installedPkg = getInstalledPackageInfo(item.packageName)
            if (installedPkg != null) {
                val installedCode = PackageInfoCompat.getLongVersionCode(installedPkg)
                if (item.versionCode <= 0L || installedCode >= item.versionCode) {
                    deleteDownloadedRecord(item)
                    completed.add(item)
                }
            }
        }
        settingsRepository.removePendingInstalls(completed)
        if (completed.size == pending.size) {
            File(context.cacheDir, "install_tmp").listFiles()?.forEach { f ->
                runCatching { f.delete() }
            }
        }
        completed.size
    }

    suspend fun cleanupAllTemporaryFiles(): Int = withContext(Dispatchers.IO) {
        var count = 0
        // Clean cache temp directories
        listOf("upload_tmp", "inspect_tmp", "share_tmp", "move_tmp", "install_tmp").forEach { dirName ->
            val dir = File(context.cacheDir, dirName)
            if (dir.exists()) {
                dir.listFiles()?.forEach { f ->
                    if (f.delete()) count++
                }
            }
        }
        // Clean pending downloaded APKs in Download/wdandroidstore/
        val pending = settingsRepository.getPendingInstalls()
        pending.forEach { rec ->
            if (deleteDownloadedRecord(rec)) count++
        }
        settingsRepository.removePendingInstalls(pending)

        // Also scan legacy Download/wdandroidstore folder if accessible
        val legacyDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "wdandroidstore")
        if (legacyDir.exists() && legacyDir.isDirectory) {
            legacyDir.listFiles()?.forEach { f ->
                if (f.name.endsWith(".apk", ignoreCase = true) && f.delete()) count++
            }
        }
        val appExtDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "wdandroidstore")
        if (appExtDir.exists() && appExtDir.isDirectory) {
            appExtDir.listFiles()?.forEach { f ->
                if (f.name.endsWith(".apk", ignoreCase = true) && f.delete()) count++
            }
        }
        count
    }

    fun getTempStorageSummary(): Pair<Int, Long> {
        var count = 0
        var bytes = 0L
        listOf("upload_tmp", "inspect_tmp", "share_tmp", "move_tmp", "install_tmp").forEach { dirName ->
            File(context.cacheDir, dirName).listFiles()?.forEach { f ->
                count++
                bytes += f.length()
            }
        }
        val legacyDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "wdandroidstore")
        if (legacyDir.exists()) {
            legacyDir.listFiles()?.filter { it.name.endsWith(".apk", ignoreCase = true) }?.forEach {
                count++
                bytes += it.length()
            }
        }
        val appExtDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "wdandroidstore")
        if (appExtDir.exists()) {
            appExtDir.listFiles()?.filter { it.name.endsWith(".apk", ignoreCase = true) }?.forEach {
                count++
                bytes += it.length()
            }
        }
        return count to bytes
    }

    private fun deleteDownloadedRecord(record: PendingInstallRecord): Boolean {
        var deleted = false
        record.filePath?.let { path ->
            val f = File(path)
            if (f.exists() && f.delete()) deleted = true
        }
        val tmpDir = File(context.cacheDir, "install_tmp")
        if (tmpDir.exists()) {
            val uriTag = record.fileUriString.hashCode().toUInt().toString(16)
            tmpDir.listFiles()?.forEach { f ->
                if (f.name.contains("_$uriTag.") && f.delete()) {
                    deleted = true
                }
            }
        }
        runCatching {
            val uri = Uri.parse(record.fileUriString)
            if (uri.scheme == "content" && !uri.authority.orEmpty().endsWith(".fileprovider")) {
                if (context.contentResolver.delete(uri, null, null) > 0) deleted = true
            }
        }
        return deleted
    }

    private fun copyUriToTempForInspect(uri: Uri): String? {
        return runCatching {
            val dir = File(context.cacheDir, "inspect_tmp").apply { mkdirs() }
            val tmp = File(dir, "inspect_${System.currentTimeMillis()}.apk")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tmp).use { output ->
                    input.copyTo(output, 32 * 1024)
                }
            }
            tmp.absolutePath
        }.getOrNull()
    }

    internal fun getInstalledPackageInfo(packageName: String): PackageInfo? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(packageName, 0)
            }
        }.getOrNull()
    }

    suspend fun extractApkPackageAndSigner(fileUriString: String, filePath: String?): Pair<String, String> =
        withContext(Dispatchers.IO) {
            var tempFileToDelete: File? = null
            try {
                val pathToInspect: String = if (!filePath.isNullOrBlank() && File(filePath).exists()) {
                    filePath
                } else {
                    copyUriToTempForInspect(Uri.parse(fileUriString))?.also { tempFileToDelete = File(it) }
                        ?: return@withContext ("" to "")
                }
                val info = getArchiveInfoWithSignatures(pathToInspect) ?: return@withContext ("" to "")
                val pkg = info.packageName.orEmpty().trim()
                val signer = extractSigningSha256(info)
                pkg to signer
            } catch (_: Throwable) {
                "" to ""
            } finally {
                tempFileToDelete?.let { runCatching { it.delete() } }
            }
        }

    private fun extractSigningSha256(pkgInfo: PackageInfo): String {
        return runCatching {
            val signerBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val sInfo = pkgInfo.signingInfo
                sInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
                    ?: sInfo?.signingCertificateHistory?.firstOrNull()?.toByteArray()
            } else {
                @Suppress("DEPRECATION")
                pkgInfo.signatures?.firstOrNull()?.toByteArray()
            }
            if (signerBytes == null || signerBytes.isEmpty()) return@runCatching ""
            val digest = MessageDigest.getInstance("SHA-256").digest(signerBytes)
            digest.joinToString("") { b -> String.format(Locale.ROOT, "%02x", b) }
        }.getOrDefault("")
    }

    private fun getArchiveInfoWithSignatures(apkPath: String): PackageInfo? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageArchiveInfo(
                apkPath,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            @Suppress("DEPRECATION")
            packageManager.getPackageArchiveInfo(apkPath, PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageArchiveInfo(apkPath, PackageManager.GET_SIGNATURES)
        }
    }

    private fun getArchiveInfo(apkPath: String): PackageInfo? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageArchiveInfo(apkPath, PackageManager.PackageInfoFlags.of(PackageManager.GET_META_DATA.toLong()))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageArchiveInfo(apkPath, PackageManager.GET_META_DATA)
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    private fun drawableToBitmap(drawable: Drawable, targetSizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val src = drawable.bitmap
            if (src.width <= targetSizePx && src.height <= targetSizePx) {
                return src.copy(Bitmap.Config.ARGB_8888, false)
            }
            return Bitmap.createScaledBitmap(src, targetSizePx, targetSizePx, true)
        }
        val width = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(targetSizePx) ?: targetSizePx
        val height = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(targetSizePx) ?: targetSizePx
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }
}
