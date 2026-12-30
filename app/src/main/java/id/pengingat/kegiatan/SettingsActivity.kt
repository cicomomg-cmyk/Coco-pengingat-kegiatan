package id.pengingat.kegiatan

import android.app.Activity
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** Layar Pengaturan: memilih lagu alarm dan memeriksa izin. */
class SettingsActivity : Activity() {

    companion object {
        private const val REQ_SONG = 7
    }

    private var preview: MediaPlayer? = null
    private lateinit var txtSongName: TextView
    private lateinit var txtSongSource: TextView
    private lateinit var btnTest: Button
    private lateinit var permContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        txtSongName = findViewById(R.id.txtSongName)
        txtSongSource = findViewById(R.id.txtSongSource)
        btnTest = findViewById(R.id.btnTest)
        permContainer = findViewById(R.id.permContainer)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<View>(R.id.btnPick).setOnClickListener { pickSong() }
        findViewById<View>(R.id.btnDefault).setOnClickListener {
            stopPreview()
            SongPrefs.clear(this)
            bindSong()
            Toast.makeText(this, "Memakai nada alarm bawaan HP", Toast.LENGTH_SHORT).show()
        }
        btnTest.setOnClickListener {
            if (preview != null) stopPreview() else startPreview()
        }
        bindSong()
        setupAi()
    }

    private fun setupAi() {
        val inputServer = findViewById<EditText>(R.id.inputServer)
        val inputSecret = findViewById<EditText>(R.id.inputSecret)
        val status = findViewById<TextView>(R.id.txtAiStatus)
        val btn = findViewById<Button>(R.id.btnSaveAi)
        inputServer.setText(AiPrefs.server(this))
        inputSecret.setText(AiPrefs.secret(this))
        btn.setOnClickListener {
            val server = inputServer.text.toString()
            val secret = inputSecret.text.toString()
            AiPrefs.save(this, server, secret)
            status.visibility = View.VISIBLE
            status.text = "Menguji koneksi…"
            btn.isEnabled = false
            Thread {
                val msg = AiClient.test(server, secret)
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    btn.isEnabled = true
                    status.text = msg
                }
            }.start()
        }
    }

    override fun onResume() {
        super.onResume()
        renderPerms()
    }

    override fun onPause() {
        super.onPause()
        stopPreview()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        renderPerms()
    }

    private fun bindSong() {
        txtSongName.text = SongPrefs.name(this)
        txtSongSource.text = if (SongPrefs.isCustom(this)) "Dipilih dari penyimpanan HP" else "Nada alarm yang disetel di HP"
    }

    @Suppress("DEPRECATION")
    private fun pickSong() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "audio/*"
        }
        try {
            startActivityForResult(i, REQ_SONG)
        } catch (_: Exception) {
            Toast.makeText(this, "Tidak ada aplikasi untuk memilih file di HP ini.", Toast.LENGTH_LONG).show()
        }
    }

    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_SONG || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        try {
            // Izin baca permanen, supaya lagu tetap bisa diputar setelah HP menyala ulang.
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: Exception) {
        }
        stopPreview()
        SongPrefs.set(this, uri, fileName(uri))
        bindSong()
        Toast.makeText(this, "Lagu alarm diganti", Toast.LENGTH_SHORT).show()
    }

    private fun fileName(uri: Uri): String {
        try {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val name = c.getString(0)
                    if (!name.isNullOrBlank()) return name
                }
            }
        } catch (_: Exception) {
        }
        return "Lagu pilihan"
    }

    private fun startPreview() {
        val uri = SongPrefs.uri(this) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val mp = MediaPlayer()
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            mp.setDataSource(this, uri)
            mp.isLooping = true
            mp.prepare()
            mp.start()
            preview = mp
            btnTest.text = "Hentikan"
        } catch (_: Exception) {
            mp.release()
            Toast.makeText(this, "Lagu tidak bisa diputar. Coba pilih file lain.", Toast.LENGTH_LONG).show()
        }
    }

    private fun stopPreview() {
        preview?.let {
            try {
                it.stop()
            } catch (_: Exception) {
            }
            it.release()
        }
        preview = null
        if (::btnTest.isInitialized) btnTest.text = "Coba bunyi"
    }

    private fun renderPerms() {
        permContainer.removeAllViews()
        val inflater = LayoutInflater.from(this)
        val dividerColor = getColor(R.color.divider)
        Perms.items.forEachIndexed { index, item ->
            if (index > 0) {
                val line = View(this)
                line.setBackgroundColor(dividerColor)
                permContainer.addView(line, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1))
            }
            val row = inflater.inflate(R.layout.item_permission, permContainer, false)
            row.findViewById<TextView>(R.id.txtPermName).text = item.name
            row.findViewById<TextView>(R.id.txtPermDesc).text = item.desc
            val ok = item.ok(this)
            row.findViewById<View>(R.id.txtOk).visibility = if (ok) View.VISIBLE else View.GONE
            val fix = row.findViewById<Button>(R.id.btnFix)
            fix.visibility = if (ok) View.GONE else View.VISIBLE
            fix.contentDescription = "Atur izin " + item.name
            fix.setOnClickListener { item.fix(this) }
            permContainer.addView(row)
        }
    }
}
