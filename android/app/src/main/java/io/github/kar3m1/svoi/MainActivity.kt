package io.github.kar3m1.svoi

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.util.Base64
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import org.json.JSONObject
import org.unifiedpush.android.connector.UnifiedPush
import java.io.File
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap

class MainActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var root: FrameLayout
    private var picker: ValueCallback<Array<Uri>>? = null
    private var mic: PermissionRequest? = null
    private var full: View? = null
    private var fullDone: WebChromeClient.CustomViewCallback? = null

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        live = WeakReference(this)
        root = FrameLayout(this)
        root.setBackgroundColor(getColor(R.color.plum))
        web = WebView(this)
        web.setBackgroundColor(Color.TRANSPARENT)
        root.addView(web, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, i ->
            val b = if (full != null) androidx.core.graphics.Insets.NONE
            else i.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            WindowInsetsCompat.CONSUMED
        }
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = false
        }
        if (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) WebView.setWebContentsDebuggingEnabled(true)
        val site = Site(applicationContext)
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest) =
                if (r.method == "GET" && r.url.scheme == "https" && r.url.host == Site.HOST && r.url.path.orEmpty().startsWith("/svoi/")) site.load(r.url.path!!) else null

            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                if (r.url.toString().startsWith(Site.BASE)) return false
                if (r.url.scheme == "https" || r.url.scheme == "http") outside(Intent(Intent.ACTION_VIEW, r.url))
                return true
            }

            override fun onRenderProcessGone(v: WebView, d: RenderProcessGoneDetail): Boolean {
                root.removeView(v)
                v.destroy()
                recreate()
                return true
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onCreateWindow(v: WebView, dialog: Boolean, gesture: Boolean, msg: android.os.Message): Boolean = false

            override fun onShowFileChooser(v: WebView, cb: ValueCallback<Array<Uri>>, p: FileChooserParams): Boolean {
                picker?.onReceiveValue(null)
                picker = cb
                val types = p.acceptTypes.flatMap { it.split(",") }.map { it.trim() }.filter { it.contains('/') }
                val i = Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType(types.singleOrNull() ?: "*/*")
                    .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, p.mode == FileChooserParams.MODE_OPEN_MULTIPLE)
                if (types.size > 1) i.putExtra(Intent.EXTRA_MIME_TYPES, types.toTypedArray())
                try { startActivityForResult(i, PICK) } catch (e: ActivityNotFoundException) { picker = null; cb.onReceiveValue(null) }
                return true
            }

            override fun onPermissionRequest(r: PermissionRequest) = runOnUiThread {
                if (r.origin.host != Site.HOST || PermissionRequest.RESOURCE_AUDIO_CAPTURE !in r.resources) r.deny()
                else if (has(Manifest.permission.RECORD_AUDIO)) r.grant(arrayOf(PermissionRequest.RESOURCE_AUDIO_CAPTURE))
                else { mic = r; requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), MIC) }
            }

            override fun onShowCustomView(v: View, cb: CustomViewCallback) {
                full = v
                fullDone = cb
                v.setBackgroundColor(Color.BLACK)
                root.addView(v, FrameLayout.LayoutParams(-1, -1))
                ViewCompat.requestApplyInsets(root)
            }

            override fun onHideCustomView() {
                full?.let { (it.parent as? ViewGroup)?.removeView(it) }
                full = null
                fullDone = null
                ViewCompat.requestApplyInsets(root)
            }
        }
        web.addJavascriptInterface(Bridge(), "SvoiApp")
        web.loadUrl(Site.BASE + anchor(intent))
    }

    private fun anchor(i: Intent?): String {
        i?.getStringExtra("chat")?.takeIf { it.isNotEmpty() }?.let { return "#chat-$it" }
        val u = i?.data ?: return ""
        return if (u.host == Site.HOST && !u.encodedFragment.isNullOrEmpty()) "#" + u.encodedFragment else ""
    }

    override fun onNewIntent(i: Intent) {
        super.onNewIntent(i)
        val a = anchor(i)
        if (a.isNotEmpty()) web.evaluateJavascript("location.hash=${JSONObject.quote(a)}", null)
    }

    override fun onResume() {
        super.onResume()
        visible = true
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).cancelAll()
    }

    override fun onPause() { super.onPause(); visible = false }

    override fun onDestroy() {
        if (live?.get() === this) live = null
        web.destroy()
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (full != null) { fullDone?.onCustomViewHidden(); return }
        web.evaluateJavascript("!!(self.svoiBack&&svoiBack())") { if (it != "true") moveTaskToBack(true) }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(code: Int, result: Int, data: Intent?) {
        super.onActivityResult(code, result, data)
        if (code != PICK) return
        val clip = data?.clipData
        val list = if (result != RESULT_OK) emptyList() else if (clip != null) List(clip.itemCount) { clip.getItemAt(it).uri } else listOfNotNull(data?.data)
        val cb = picker ?: return
        picker = null
        if (list.isEmpty()) return cb.onReceiveValue(emptyArray())
        // Ссылка из галереи временная и быстро перестаёт читаться, поэтому странице отдаётся своя копия
        Thread {
            val dir = File(cacheDir, "in")
            dir.listFiles()?.filter { it.lastModified() < System.currentTimeMillis() - 3600_000 }?.forEach { it.deleteRecursively() }
            val copies = list.mapNotNull { u -> runCatching { copyIn(u, File(dir, System.nanoTime().toString())) }.getOrNull() }
            runOnUiThread { cb.onReceiveValue(copies.toTypedArray()) }
        }.start()
    }

    override fun onRequestPermissionsResult(code: Int, names: Array<String>, res: IntArray) {
        super.onRequestPermissionsResult(code, names, res)
        val ok = res.firstOrNull() == PackageManager.PERMISSION_GRANTED
        if (code == MIC) { mic?.let { if (ok) it.grant(arrayOf(PermissionRequest.RESOURCE_AUDIO_CAPTURE)) else it.deny() }; mic = null }
        if (code == NOTE) js("svoiPerm('${state()}')")
    }

    private fun copyIn(u: Uri, dir: File): Uri {
        dir.mkdirs()
        val name = contentResolver.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
        val end = name?.substringAfterLast('.', "").orEmpty().ifEmpty { android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(contentResolver.getType(u)) ?: "bin" }
        val f = File(dir, "file." + end.filter { it.isLetterOrDigit() })
        contentResolver.openInputStream(u)!!.use { i -> f.outputStream().use { i.copyTo(it) } }
        return Uri.fromFile(f)
    }

    private fun has(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    private fun state() = if ((getSystemService(NOTIFICATION_SERVICE) as NotificationManager).areNotificationsEnabled()) "granted" else "denied"
    private fun outside(i: Intent) { try { startActivity(i) } catch (e: ActivityNotFoundException) { Toast.makeText(this, "Нет подходящего приложения", Toast.LENGTH_SHORT).show() } }

    /** Функции телефона, доступные странице приложения. */
    inner class Bridge {
        private val files = ConcurrentHashMap<String, Pair<File, String>>()

        @JavascriptInterface fun notif() = state()

        @Suppress("DEPRECATION")
        @JavascriptInterface fun color(hex: String) {
            val c = runCatching { Color.parseColor(hex) }.getOrNull() ?: return
            runOnUiThread { root.setBackgroundColor(c); window.statusBarColor = c; window.navigationBarColor = c }
        }

        @JavascriptInterface fun askNotif() = runOnUiThread {
            if (Build.VERSION.SDK_INT >= 33 && !has(Manifest.permission.POST_NOTIFICATIONS)) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), NOTE)
            else js("svoiPerm('${state()}')")
        }

        @JavascriptInterface fun register(vapid: String) = runOnUiThread {
            try {
                val all = UnifiedPush.getDistributors(this@MainActivity)
                val d = all.find { it == packageName } ?: all.firstOrNull()
                if (d == null) js("svoiFail()")
                else {
                    UnifiedPush.saveDistributor(this@MainActivity, d)
                    UnifiedPush.register(this@MainActivity, vapid = vapid)
                }
            } catch (e: Exception) { js("svoiFail()") }
        }

        @JavascriptInterface fun unregister() = runOnUiThread { runCatching { UnifiedPush.unregister(this@MainActivity) } }

        @JavascriptInterface fun fileStart(name: String, type: String): String {
            val dir = File(cacheDir, "out").apply { mkdirs() }
            dir.listFiles()?.filter { it.lastModified() < System.currentTimeMillis() - 3600_000 }?.forEach { it.delete() }
            val f = File(dir, name.replace(Regex("[^A-Za-z0-9._-]"), "_").trimStart('.').ifEmpty { "svoi" })
            f.delete()
            val id = System.nanoTime().toString()
            files[id] = f to type
            return id
        }

        @JavascriptInterface fun fileChunk(id: String, data: String) { files[id]?.first?.appendBytes(Base64.decode(data, Base64.DEFAULT)) }

        @JavascriptInterface fun fileEnd(id: String, share: Boolean) {
            val (f, type) = files.remove(id) ?: return
            if (share || Build.VERSION.SDK_INT < 29) {
                val u = FileProvider.getUriForFile(this@MainActivity, "$packageName.files", f)
                val i = Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                i.clipData = android.content.ClipData.newRawUri("", u)
                runOnUiThread { outside(Intent.createChooser(i, null)) }
                return
            }
            val ok = runCatching {
                val v = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, f.name)
                    put(MediaStore.Downloads.MIME_TYPE, type)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val u = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v)!!
                contentResolver.openOutputStream(u)!!.use { o -> f.inputStream().use { it.copyTo(o) } }
                contentResolver.update(u, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
            }.isSuccess
            f.delete()
            runOnUiThread { Toast.makeText(this@MainActivity, if (ok) "Сохранено в «Загрузки»" else "Не удалось сохранить", Toast.LENGTH_SHORT).show() }
        }
    }

    companion object {
        private const val PICK = 1
        private const val MIC = 2
        private const val NOTE = 3
        @Volatile var visible = false
        private var live: WeakReference<MainActivity>? = null
        fun js(code: String) { live?.get()?.let { a -> a.runOnUiThread { a.web.evaluateJavascript(code, null) } } }
    }
}
