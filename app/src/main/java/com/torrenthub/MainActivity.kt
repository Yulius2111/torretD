package com.torrenthub
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebView
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {
    private lateinit var web: WebView
    private val prefs by lazy { getSharedPreferences("th", 0) }
    private val DEF = """{"libtorrent":{"folder":"torrent","limit":0},"http":{"folder":"download"}}"""

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        web = WebView(this)
        setContentView(web)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.addJavascriptInterface(Bridge(), "Android")
        web.loadUrl("file:///android_asset/index.html")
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
        @JavascriptInterface fun pickFolder() {
            runOnUiThread { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(1 or 2 or 64), 7) }
        }
    }
}
