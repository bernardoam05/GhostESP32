package com.ghostesp.painel

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Auto-atualização: consulta a Release "latest" do repositório no GitHub,
 * compara o versionCode (nº de commits) com o da app instalada e, se houver
 * versão nova, descarrega o APK e abre o instalador do Android.
 *
 * Requer Releases com o APK anexado e, no corpo da release, uma linha
 * `versionCode=<n>` (o workflow do GitHub Actions trata disso).
 */
class Updater(private val context: Context) {

    data class Info(val versionCode: Int, val sha: String, val apkUrl: String)

    private val main = Handler(Looper.getMainLooper())
    private val repo = BuildConfig.REPO

    /** Verifica a última release. Devolve Info na thread principal. */
    fun check(onDone: (Info?) -> Unit, onError: (String) -> Unit) {
        Thread {
            try {
                val json = httpGet("https://api.github.com/repos/$repo/releases/latest")
                val obj = JSONObject(json)
                val body = obj.optString("body", "")
                val tag = obj.optString("tag_name", "")

                var apkUrl: String? = null
                val assets = obj.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.getJSONObject(i)
                        if (a.optString("name").endsWith(".apk", ignoreCase = true)) {
                            apkUrl = a.optString("browser_download_url")
                            break
                        }
                    }
                }
                if (apkUrl.isNullOrEmpty()) {
                    post { onError("A release mais recente não tem APK.") }
                    return@Thread
                }
                val vc = Regex("""versionCode=(\d+)""").find(body)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                val sha = Regex("""sha=(\S+)""").find(body)?.groupValues?.get(1) ?: tag
                post { onDone(Info(vc, sha, apkUrl!!)) }
            } catch (e: Exception) {
                post { onError(e.message ?: "falha de rede") }
            }
        }.start()
    }

    /** Descarrega o APK e lança o instalador. */
    fun downloadAndInstall(info: Info, onStatus: (String) -> Unit, onError: (String) -> Unit) {
        Thread {
            try {
                post { onStatus("A descarregar…") }
                val file = File(context.getExternalFilesDir(null), "update.apk")
                download(info.apkUrl, file)
                post {
                    onStatus("A abrir o instalador…")
                    install(file, onError)
                }
            } catch (e: Exception) {
                post { onError("Falha ao descarregar: ${e.message}") }
            }
        }.start()
    }

    private fun install(file: File, onError: (String) -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
            onError("Permite “instalar apps desconhecidas” a esta app e tenta de novo.")
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(intent) }
            .onFailure { onError("Não consegui abrir o instalador: ${it.message}") }
    }

    private fun httpGet(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 10000
            readTimeout = 10000
            setRequestProperty("User-Agent", "GhostESP-Painel")
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        try {
            if (conn.responseCode !in 200..299) {
                throw RuntimeException("HTTP ${conn.responseCode}")
            }
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun download(urlStr: String, dest: File) {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 15000
            readTimeout = 30000
            setRequestProperty("User-Agent", "GhostESP-Painel")
        }
        try {
            if (conn.responseCode !in 200..299) throw RuntimeException("HTTP ${conn.responseCode}")
            conn.inputStream.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun post(block: () -> Unit) = main.post(block)
}
