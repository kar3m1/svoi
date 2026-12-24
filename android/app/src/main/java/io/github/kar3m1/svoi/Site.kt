package io.github.kar3m1.svoi

import android.content.Context
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Отдаёт страницу приложения: свежую с сайта, иначе последнюю сохранённую, иначе вшитую в APK. */
class Site(private val ctx: Context) {
    private val dir = File(ctx.filesDir, "site")
    private val types = mapOf("html" to "text/html", "json" to "application/json", "webmanifest" to "application/manifest+json", "png" to "image/png", "woff2" to "font/woff2")

    fun load(path: String): WebResourceResponse? {
        val name = path.removePrefix("/svoi/").ifEmpty { "index.html" }
        if (!name.matches(Regex("[A-Za-z0-9_-]+(/[A-Za-z0-9_-]+)?\\.[a-z0-9]+"))) return null
        val type = types[name.substringAfterLast('.')] ?: return null
        val live = name.endsWith(".html") || name.endsWith(".json")
        val data = (if (live) net(name) else null) ?: saved(name) ?: bundled(name) ?: net(name) ?: return null
        val text = type.startsWith("text") || type.contains("json")
        return WebResourceResponse(type, if (text) "utf-8" else null, 200, "OK", mapOf("Cache-Control" to "no-store"), ByteArrayInputStream(data))
    }

    private fun saved(name: String) = File(dir, name).takeIf { it.isFile && it.lastModified() > installed() }?.readBytes()
    private fun installed() = ctx.packageManager.getPackageInfo(ctx.packageName, 0).lastUpdateTime
    private fun bundled(name: String) = runCatching { ctx.assets.open("svoi/$name").use { it.readBytes() } }.getOrNull()

    private fun net(name: String): ByteArray? = runCatching {
        val c = URL("$BASE$name").openConnection() as HttpURLConnection
        c.connectTimeout = 4000
        c.readTimeout = 6000
        c.instanceFollowRedirects = false
        try {
            if (c.responseCode != 200) return@runCatching null
            val b = c.inputStream.use { it.readBytes() }
            if (name == "index.html" && !String(b).trimEnd().endsWith("</html>")) return@runCatching null
            val f = File(dir, name)
            f.parentFile?.mkdirs()
            val t = File(f.path + ".tmp")
            t.writeBytes(b)
            t.renameTo(f)
            b
        } finally { c.disconnect() }
    }.getOrNull()

    companion object {
        const val HOST = "kar3m1.github.io"
        const val BASE = "https://$HOST/svoi/"
    }
}
