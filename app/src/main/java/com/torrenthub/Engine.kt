package com.torrenthub
import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.frostwire.jlibtorrent.SessionManager
import com.frostwire.jlibtorrent.TorrentInfo
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder

class Job(val id: String, val engine: String, val src: String) {
    @Volatile var status = "mulai"
    @Volatile var pct = 0.0
    @Volatile var speed = ""
    @Volatile var stop = false
}

object Engine {
    val jobs = java.util.Collections.synchronizedList(ArrayList<Job>())
    private var sm: SessionManager? = null
    private fun session(): SessionManager {
        if (sm == null) { sm = SessionManager(); sm!!.start() }
        return sm!!
    }

    fun start(ctx: Context, engine: String, src: String, cfg: JSONObject) {
        val j = Job(java.util.UUID.randomUUID().toString().take(8), engine, src.take(80))
        jobs.add(j)
        Thread {
            try { run(ctx, j, src, cfg) } catch (e: Throwable) { j.status = "error: ${e.message}" }
        }.start()
    }

    private fun run(ctx: Context, j: Job, src: String, c: JSONObject) {
        val tmp = File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, "dl/${j.id}").apply { mkdirs() }
        j.status = "mengunduh"
        if (j.engine == "http") http(j, src, tmp) else torrent(j, src, tmp, c.optInt("limit"))
        if (j.stop) { j.status = "dihentikan"; tmp.deleteRecursively(); return }
        j.status = "menyalin ke Drive"
        copyToDrive(ctx, tmp, c.optString("folder"))
        tmp.deleteRecursively()
        j.pct = 100.0; j.status = "selesai"
    }

    private fun torrent(j: Job, src: String, dir: File, limit: Int) {
        val s = session()
        if (limit > 0) s.downloadRateLimit(limit * 1024)
        val data = s.fetchMagnet(src, 60, false) ?: throw Exception("metadata gagal (magnet mati?)")
        val ti = TorrentInfo.bdecode(data)
        s.download(ti, dir)
        val h = s.find(ti.infoHash())
        while (!j.stop) {
            val st = h.status()
            j.pct = Math.round(st.progress() * 1000) / 10.0
            j.speed = "${st.downloadRate() / 1024}K"
            if (st.progress() >= 1f) break
            Thread.sleep(1000)
        }
        s.remove(h)
    }

    private fun http(j: Job, src: String, dir: File) {
        val c = URL(src).openConnection() as HttpURLConnection
        c.connect()
        val total = c.contentLengthLong
        val name = URLDecoder.decode(src.substringBefore('?').substringAfterLast('/'), "UTF-8").ifBlank { "file" }
        var n = 0L
        val t0 = System.currentTimeMillis()
        c.inputStream.use { i ->
            File(dir, name).outputStream().use { o ->
                val b = ByteArray(65536)
                while (!j.stop) {
                    val r = i.read(b)
                    if (r < 0) break
                    o.write(b, 0, r); n += r
                    if (total > 0) j.pct = Math.round(n * 1000.0 / total) / 10.0
                    j.speed = "${n / 1024 / maxOf(1, (System.currentTimeMillis() - t0) / 1000)}K"
                }
            }
        }
    }

    private fun copyToDrive(ctx: Context, src: File, folder: String) {
        val uri = ctx.getSharedPreferences("th", 0).getString("tree", null)
            ?: throw Exception("Pilih folder Drive dulu (menu Akun & Drive)")
        var root = DocumentFile.fromTreeUri(ctx, Uri.parse(uri)) ?: throw Exception("folder tidak valid")
        if (folder.isNotBlank()) root = root.findFile(folder) ?: root.createDirectory(folder)!!
        copy(ctx, src, root)
    }

    private fun copy(ctx: Context, f: File, dst: DocumentFile) {
        f.listFiles()?.forEach { x ->
            if (x.isDirectory) copy(ctx, x, dst.findFile(x.name) ?: dst.createDirectory(x.name)!!)
            else {
                dst.findFile(x.name)?.delete()
                val d = dst.createFile("application/octet-stream", x.name)!!
                ctx.contentResolver.openOutputStream(d.uri)!!.use { o -> x.inputStream().use { it.copyTo(o) } }
            }
        }
    }
}
