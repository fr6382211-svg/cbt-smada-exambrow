package com.example.exambrow

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Downloads APK updates into cacheDir/updates (no storage permission required), follows cross-host
 * redirects such as GitHub Releases, validates the APK ZIP header, and triggers Android's in-place
 * PackageInstaller via FileProvider so updates replace the installed app without uninstalling.
 */
class InAppApkUpdater(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()
    private val cancelled = AtomicBoolean(false)
    private val active = AtomicBoolean(false)

    interface DownloadListener {
        fun onProgress(downloadedBytes: Long, totalBytes: Long, percent: Int)
        fun onSuccess(apkFile: File)
        fun onCancelled()
        fun onError(message: String)
    }

    fun isDownloading(): Boolean = active.get()

    fun cancelDownload() {
        cancelled.set(true)
    }

    fun cleanupOldApks() {
        executor.execute {
            try {
                val dir = File(appContext.cacheDir, UPDATES_DIR_NAME)
                if (dir.exists()) {
                    dir.listFiles()?.forEach { file ->
                        if (file.isFile) file.delete()
                    }
                }
            } catch (_: Exception) {
                // Best-effort cache cleanup
            }
        }
    }

    fun startDownload(apkUrl: String, targetVersionCode: Long, listener: DownloadListener) {
        if (!AppRemoteConfigClient.isSafeHttpUrl(apkUrl)) {
            mainHandler.post { listener.onError("URL download APK tidak valid.") }
            return
        }
        if (!active.compareAndSet(false, true)) {
            return
        }
        cancelled.set(false)

        executor.execute {
            var connection: HttpURLConnection? = null
            val updatesDir = File(appContext.cacheDir, UPDATES_DIR_NAME).apply { mkdirs() }
            val partFile = File(updatesDir, "exambrow-v$targetVersionCode.apk.part")
            val finalFile = File(updatesDir, "exambrow-v$targetVersionCode.apk")

            try {
                if (partFile.exists()) partFile.delete()
                if (finalFile.exists()) finalFile.delete()

                connection = openConnectionFollowingRedirects(apkUrl)
                val statusCode = connection.responseCode
                if (statusCode !in 200..299) {
                    throw IOException("Server mengembalikan status HTTP $statusCode.")
                }

                val totalBytes = connection.contentLengthLong
                val buffer = ByteArray(16 * 1024)
                var downloaded = 0L
                var checkedMagic = false
                var lastReportMs = 0L

                connection.inputStream.use { input ->
                    FileOutputStream(partFile).use { output ->
                        while (true) {
                            if (cancelled.get()) {
                                output.flush()
                                partFile.delete()
                                mainHandler.post { listener.onCancelled() }
                                return@execute
                            }
                            val read = input.read(buffer)
                            if (read == -1) break
                            if (read == 0) continue

                            if (!checkedMagic) {
                                checkedMagic = true
                                if (!AppRemoteConfigClient.isValidApkMagicHeader(buffer, read)) {
                                    throw IOException(
                                        "File yang diunduh bukan APK valid (pastikan link mengarah langsung ke file .apk)."
                                    )
                                }
                            }

                            output.write(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            if (now - lastReportMs >= 120L || (totalBytes > 0L && downloaded >= totalBytes)) {
                                lastReportMs = now
                                val pct = if (totalBytes > 0L) {
                                    ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                } else {
                                    -1
                                }
                                val snapDown = downloaded
                                mainHandler.post {
                                    listener.onProgress(snapDown, totalBytes, pct)
                                }
                            }
                        }
                        output.flush()
                    }
                }

                if (downloaded < MIN_VALID_APK_BYTES) {
                    partFile.delete()
                    throw IOException("Ukuran file APK terlalu kecil atau unduhan terpotong.")
                }

                if (!partFile.renameTo(finalFile)) {
                    partFile.copyTo(finalFile, overwrite = true)
                    partFile.delete()
                }

                mainHandler.post { listener.onSuccess(finalFile) }
            } catch (ex: Exception) {
                partFile.delete()
                if (cancelled.get()) {
                    mainHandler.post { listener.onCancelled() }
                } else {
                    val detail = ex.message?.trim().orEmpty().ifEmpty { "Gagal mengunduh file update APK." }
                    mainHandler.post { listener.onError(detail) }
                }
            } finally {
                connection?.disconnect()
                active.set(false)
            }
        }
    }

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appContext.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openUnknownSourcesSettings(activity: Activity): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return try {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${activity.packageName}")
            )
            activity.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun launchApkInstaller(activity: Activity, apkFile: File): Boolean {
        if (!apkFile.exists() || apkFile.length() <= 0L) return false
        return try {
            val authority = "${activity.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(activity, authority, apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, APK_MIME_TYPE)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            activity.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun shutdown() {
        cancelled.set(true)
        executor.shutdownNow()
    }

    private fun openConnectionFollowingRedirects(startUrl: String): HttpURLConnection {
        var currentUrl = startUrl
        for (hop in 0..MAX_REDIRECT_HOPS) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.android.package-archive, application/octet-stream, */*")
                setRequestProperty("User-Agent", "ExamBrow-Updater/1.0")
            }
            conn.connect()
            val code = conn.responseCode
            if (code in REDIRECT_CODES) {
                val location = conn.getHeaderField("Location")?.trim().orEmpty()
                conn.disconnect()
                if (location.isEmpty()) {
                    throw IOException("Redirect kosong saat mengunduh APK (HTTP $code).")
                }
                val resolved = URL(URL(currentUrl), location).toString()
                if (!AppRemoteConfigClient.isSafeHttpUrl(resolved)) {
                    throw IOException("Redirect mengarah ke protokol tidak aman.")
                }
                currentUrl = resolved
                continue
            }
            return conn
        }
        throw IOException("Terlalu banyak redirect saat mengunduh APK.")
    }

    companion object {
        private const val UPDATES_DIR_NAME = "updates"
        private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
        private const val MAX_REDIRECT_HOPS = 6
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 30_000
        private const val MIN_VALID_APK_BYTES = 10_240L
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
    }
}
