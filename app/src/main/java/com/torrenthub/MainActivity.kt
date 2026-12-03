package com.torrenthub
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.annotation.SuppressLint
import android.net.Uri
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var browser: LinearLayout
    private lateinit var holder: FrameLayout
    private lateinit var guide: TextView
    private val tabs = HashMap<String, WebView>()
    private val home = mapOf("drive" to "https://drive.google.com", "colab" to "https://colab.research.google.com", "repo" to "https://github.com")
    private var steps = listOf<String>()
    private var si = 0
    private var cur = "drive"
    private val prefs by lazy { getSharedPreferences("th", 0) }
    private val DEF = """{"libtorrent":{"folder":"torrent","limit":0},"http":{"folder":"download"}}"""

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        val root = FrameLayout(this)
        web = WebView(this)
        root.addView(web)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.addJavascriptInterface(Bridge(), "Android")
        web.loadUrl("file:///android_asset/index.html")
        browser = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE; setBackgroundColor(0xFF111111.toInt()) }
        val bar = LinearLayout(this)
        fun btn(t: String, f: () -> Unit) {
            val x = Button(this)
            x.text = t; x.isAllCaps = false; x.setOnClickListener { f() }
            bar.addView(x, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        }
        btn("✕") { browser.visibility = View.GONE }
        btn("Drive") { show("drive", null) }
        btn("Colab") { show("colab", null) }
        btn("Repo") { show("repo", null) }
        btn("Chrome") { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(tabs[cur]?.url ?: home[cur]))) }
        browser.addView(bar)
        holder = FrameLayout(this)
        browser.addView(holder, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        val gb = LinearLayout(this)
        val prev = Button(this); prev.text = "◀"; prev.setOnClickListener { nav(-1) }
        val next = Button(this); next.text = "▶"; next.setOnClickListener { nav(1) }
        guide = TextView(this); guide.setTextColor(-1); guide.setPadding(16, 16, 16, 16); guide.textSize = 14f
        gb.addView(prev); gb.addView(guide, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)); gb.addView(next)
        browser.addView(gb)
        root.addView(browser, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        setContentView(root)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun show(tab: String, u: String?) {
        cur = tab
        browser.visibility = View.VISIBLE
        val existed = tabs.containsKey(tab)
        val w = tabs.getOrPut(tab) {
            val v = WebView(this)
            v.settings.javaScriptEnabled = true
            v.settings.domStorageEnabled = true
            v.settings.userAgentString = if (tab == "colab")
                "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
            else "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
            v.settings.useWideViewPort = true
            v.settings.loadWithOverviewMode = true
            v.settings.setSupportZoom(true)
            v.settings.builtInZoomControls = true
            v.settings.displayZoomControls = false
            CookieManager.getInstance().setAcceptThirdPartyCookies(v, true)
            v.webViewClient = WebViewClient()
            v.webChromeClient = WebChromeClient()
            v.loadUrl(u ?: home[tab]!!)
            holder.addView(v, MATCH_PARENT, MATCH_PARENT)
            v
        }
        if (existed && u != null) w.loadUrl(u)
        tabs.values.forEach { it.visibility = if (it === w) View.VISIBLE else View.GONE }
    }

    private fun nav(d: Int) {
        if (steps.isEmpty()) { guide.text = ""; return }
        si = (si + d).coerceIn(0, steps.size - 1)
        val (t, txt) = steps[si].split("|", limit = 2)
        guide.text = "${si + 1}/${steps.size}: $txt"
        if (t.isNotEmpty()) show(t, null)
    }

    override fun onPause() { CookieManager.getInstance().flush(); super.onPause() }

    @Deprecated("kembali")
    override fun onBackPressed() {
        if (browser.visibility == View.VISIBLE) {
            val w = tabs[cur]
            if (w != null && w.canGoBack()) w.goBack() else browser.visibility = View.GONE
        } else if (web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    @Deprecated("pakai launcher baru bila perlu")
    override fun onActivityResult(rq: Int, rs: Int, d: Intent?) {
        val u = d?.data
        if (rq == 7 && rs == RESULT_OK && u != null) {
            contentResolver.takePersistableUriPermission(u, 3)
            prefs.edit().putString("tree", u.toString()).apply()
        }
    }

    inner class Bridge {
        @JavascriptInterface fun config(set: String): String {
            if (set.isNotEmpty()) prefs.edit().putString("cfg", set).apply()
            return prefs.getString("cfg", DEF)!!
        }
        @JavascriptInterface fun status() = JSONObject().put("drive", prefs.contains("tree")).put("config", prefs.contains("cfg")).toString()
        @JavascriptInterface fun start(e: String, s: String): String {
            if (s.isBlank()) return "{}"
            startForegroundService(Intent(this@MainActivity, KeepAlive::class.java))
            Engine.start(applicationContext, e, s.trim(), JSONObject(prefs.getString("cfg", DEF)!!).getJSONObject(e))
            return "{}"
        }
        @JavascriptInterface fun jobs(): String {
            val a = JSONArray()
            synchronized(Engine.jobs) {
                Engine.jobs.forEach {
                    a.put(JSONObject().put("id", it.id).put("engine", it.engine).put("src", it.src)
                        .put("status", it.status).put("pct", it.pct).put("speed", it.speed))
                }
            }
            return a.toString()
        }
        @JavascriptInterface fun stop(id: String): String { Engine.jobs.find { it.id == id }?.stop = true; return "{}" }
        @JavascriptInterface fun openTab(t: String) {
            runOnUiThread { steps = listOf(); guide.text = ""; show(t, null) }
        }
        @JavascriptInterface fun browse(u: String, s: String) {
            runOnUiThread {
                val a = JSONArray(s)
                steps = List(a.length()) { a.getString(it) }
                si = 0
                show("repo", u)
                nav(0)
            }
        }
        @JavascriptInterface fun pickFolder() {
            runOnUiThread { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(1 or 2 or 64), 7) }
        }
    }
}
