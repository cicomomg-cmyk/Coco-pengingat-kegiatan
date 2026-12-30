package id.pengingat.kegiatan

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

/** Kunci data yang dikirim bersama alarm. */
object K {
    const val EXTRA_ID = "id"
    const val EXTRA_TITLE = "title"
    const val EXTRA_SNOOZE = "snooze"
}

/** Pilihan pengulangan. */
object Repeat {
    const val NONE = "none"
    const val DAILY = "daily"
    const val WEEKLY = "weekly"
}

/** Satu kegiatan yang diingatkan. */
data class Reminder(
    val id: Long,
    var title: String,
    var timeMillis: Long,
    var repeat: String = Repeat.NONE,
    var enabled: Boolean = true,
    var done: Boolean = false,
    var missed: Boolean = false
) {
    val active: Boolean get() = enabled && !done

    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("title", title)
        .put("time", timeMillis)
        .put("repeat", repeat)
        .put("enabled", enabled)
        .put("done", done)
        .put("missed", missed)

    companion object {
        fun fromJson(o: JSONObject) = Reminder(
            id = o.getLong("id"),
            title = o.optString("title"),
            timeMillis = o.getLong("time"),
            repeat = o.optString("repeat", Repeat.NONE),
            enabled = o.optBoolean("enabled", true),
            done = o.optBoolean("done", false),
            missed = o.optBoolean("missed", false)
        )
    }
}

/** Menyimpan semua kegiatan di memori HP (SharedPreferences, format JSON). */
object ReminderStore {
    private const val PREFS = "pengingat_data"
    private const val KEY = "reminders"
    private val lock = Any()

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun all(ctx: Context): MutableList<Reminder> = synchronized(lock) {
        val raw = prefs(ctx).getString(KEY, "[]") ?: "[]"
        val arr = try {
            JSONArray(raw)
        } catch (e: Exception) {
            JSONArray()
        }
        val out = mutableListOf<Reminder>()
        for (i in 0 until arr.length()) {
            try {
                out.add(Reminder.fromJson(arr.getJSONObject(i)))
            } catch (_: Exception) {
            }
        }
        out
    }

    fun saveAll(ctx: Context, list: List<Reminder>) {
        synchronized(lock) {
            val arr = JSONArray()
            list.forEach { arr.put(it.toJson()) }
            prefs(ctx).edit().putString(KEY, arr.toString()).commit()
        }
    }

    fun get(ctx: Context, id: Long): Reminder? = all(ctx).find { it.id == id }

    fun upsert(ctx: Context, r: Reminder) {
        synchronized(lock) {
            val list = all(ctx)
            val idx = list.indexOfFirst { it.id == r.id }
            if (idx >= 0) list[idx] = r else list.add(r)
            saveAll(ctx, list)
        }
    }

    fun delete(ctx: Context, id: Long) {
        synchronized(lock) {
            saveAll(ctx, all(ctx).filter { it.id != id })
        }
    }
}

/** Setelan lagu alarm dan beberapa penanda kecil. */
object SongPrefs {
    private fun p(ctx: Context) = ctx.getSharedPreferences("pengingat_setelan", Context.MODE_PRIVATE)

    fun uri(ctx: Context): Uri? = p(ctx).getString("song_uri", null)?.let { Uri.parse(it) }

    fun name(ctx: Context): String = p(ctx).getString("song_name", null) ?: "Nada alarm bawaan HP"

    fun isCustom(ctx: Context): Boolean = p(ctx).getString("song_uri", null) != null

    fun set(ctx: Context, uri: Uri, name: String) {
        p(ctx).edit().putString("song_uri", uri.toString()).putString("song_name", name).apply()
    }

    fun clear(ctx: Context) {
        p(ctx).edit().remove("song_uri").remove("song_name").apply()
    }

    fun flag(ctx: Context, key: String): Boolean = p(ctx).getBoolean(key, false)

    fun setFlag(ctx: Context, key: String) {
        p(ctx).edit().putBoolean(key, true).apply()
    }
}
