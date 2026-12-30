package id.pengingat.kegiatan

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

/** Alamat server Vercel dan kode rahasia, diisi di Pengaturan. */
object AiPrefs {
    private fun p(ctx: Context) = ctx.getSharedPreferences("tanya_ai", Context.MODE_PRIVATE)

    fun server(ctx: Context): String = p(ctx).getString("server", "") ?: ""
    fun secret(ctx: Context): String = p(ctx).getString("secret", "") ?: ""

    fun save(ctx: Context, server: String, secret: String) {
        p(ctx).edit().putString("server", server.trim()).putString("secret", secret.trim()).apply()
    }

    /** Mengubah "nama.vercel.app" menjadi "https://nama.vercel.app/api/cheatsheet". */
    fun endpoint(raw: String): String? {
        var s = raw.trim().trimEnd('/')
        if (s.isEmpty()) return null
        if (!s.startsWith("http://") && !s.startsWith("https://")) s = "https://$s"
        return if (s.endsWith("/api/cheatsheet")) s else "$s/api/cheatsheet"
    }

    fun isReady(ctx: Context): Boolean = endpoint(server(ctx)) != null && secret(ctx).isNotBlank()
}

/** Satu cheatsheet yang tersimpan di HP. */
data class CheatItem(val id: Long, val question: String, val title: String, val created: Long, val json: String)

/** Riwayat cheatsheet (maksimal 60 terbaru). */
object CheatStore {
    private const val MAX = 60
    private fun p(ctx: Context) = ctx.getSharedPreferences("cheatsheet", Context.MODE_PRIVATE)

    fun all(ctx: Context): List<CheatItem> {
        val arr = try {
            JSONArray(p(ctx).getString("items", "[]") ?: "[]")
        } catch (_: Exception) {
            JSONArray()
        }
        val out = mutableListOf<CheatItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                CheatItem(
                    id = o.optLong("id"),
                    question = o.optString("question"),
                    title = o.optString("title"),
                    created = o.optLong("created"),
                    json = o.optString("json")
                )
            )
        }
        return out.sortedByDescending { it.created }
    }

    private fun save(ctx: Context, list: List<CheatItem>) {
        val arr = JSONArray()
        list.take(MAX).forEach {
            arr.put(
                JSONObject().put("id", it.id).put("question", it.question).put("title", it.title)
                    .put("created", it.created).put("json", it.json)
            )
        }
        p(ctx).edit().putString("items", arr.toString()).apply()
    }

    fun add(ctx: Context, item: CheatItem) {
        save(ctx, listOf(item) + all(ctx).filter { it.id != item.id })
    }

    fun get(ctx: Context, id: Long): CheatItem? = all(ctx).find { it.id == id }

    fun delete(ctx: Context, id: Long) {
        save(ctx, all(ctx).filter { it.id != id })
    }
}

/** Menghubungi server Vercel. Jalankan di luar thread utama. */
object AiClient {
    class Result(val ok: Boolean, val body: JSONObject?, val error: String?, val code: Int)

    private fun post(endpoint: String, secret: String, payload: JSONObject, readTimeoutMs: Int): Result {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = readTimeoutMs
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("x-app-secret", secret)
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            val json = try {
                JSONObject(text)
            } catch (_: Exception) {
                null
            }
            if (code in 200..299 && json != null) {
                Result(true, json, null, code)
            } else {
                val msg = json?.optString("error")?.takeIf { it.isNotBlank() }
                    ?: if (code == 404) "Alamat server tidak ditemukan. Periksa alamat Vercel di Pengaturan." else "Server membalas kode $code"
                Result(false, json, msg, code)
            }
        } catch (_: UnknownHostException) {
            Result(false, null, "Tidak ada internet, atau alamat server salah.", -1)
        } catch (_: SocketTimeoutException) {
            Result(false, null, "Server terlalu lama menjawab. Coba lagi.", -1)
        } catch (e: Exception) {
            Result(false, null, "Gagal terhubung: ${e.message ?: "tidak diketahui"}", -1)
        } finally {
            conn?.disconnect()
        }
    }

    fun ask(ctx: Context, question: String, topic: String): Result {
        val ep = AiPrefs.endpoint(AiPrefs.server(ctx)) ?: return Result(false, null, "Alamat server belum diisi di Pengaturan.", -1)
        return post(ep, AiPrefs.secret(ctx), JSONObject().put("question", question).put("topic", topic), 90_000)
    }

    /** Uji koneksi: pertanyaan kosong harus dibalas "Pertanyaan masih kosong" (kode 400) bila kode rahasia benar. */
    fun test(server: String, secret: String): String {
        val ep = AiPrefs.endpoint(server) ?: return "Alamat server masih kosong."
        if (secret.isBlank()) return "Kode rahasia masih kosong."
        val r = post(ep, secret, JSONObject().put("question", ""), 20_000)
        return when {
            r.code == 400 -> "Terhubung. Server dan kode rahasia sudah benar."
            r.code == 401 -> "Kode rahasia salah. Samakan dengan APP_SECRET di Vercel."
            else -> r.error ?: "Gagal terhubung."
        }
    }
}
