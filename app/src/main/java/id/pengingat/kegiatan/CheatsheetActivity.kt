package id.pengingat.kegiatan

import android.Manifest
import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File

/** Menampilkan cheatsheet sebagai gambar, lalu menyimpan atau membagikannya. */
class CheatsheetActivity : Activity() {

    companion object {
        const val EXTRA_ID = "cheat_id"
        private const val REQ_STORAGE = 21
    }

    private var bitmap: Bitmap? = null
    private var title = "Cheatsheet"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_cheatsheet)
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        val item = CheatStore.get(this, intent.getLongExtra(EXTRA_ID, -1L))
        if (item == null) {
            Toast.makeText(this, "Cheatsheet tidak ditemukan", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        title = item.title
        findViewById<TextView>(R.id.txtSheetTitle).text = "Cheatsheet: ${item.title}"
        findViewById<TextView>(R.id.txtSheetQuestion).text = "Pertanyaan: ${item.question}"

        val sheet = try {
            JSONObject(item.json)
        } catch (_: Exception) {
            JSONObject()
        }
        val footer = "Dibuat dengan Tanya AI (Groq) · ${TimeUtil.dateShort(item.created)} · periksa lagi dengan buku pelajaran"
        val bmp = CheatsheetRenderer.render(this, sheet, footer)
        bitmap = bmp
        findViewById<ImageView>(R.id.imgSheet).apply {
            setImageBitmap(bmp)
            contentDescription = CheatsheetRenderer.describe(sheet)
        }

        findViewById<View>(R.id.btnSave).setOnClickListener { saveToGallery() }
        findViewById<View>(R.id.btnShare).setOnClickListener { share() }
    }

    private fun fileName(): String {
        val safe = title.replace(Regex("[^A-Za-z0-9 _-]"), "").trim().replace(' ', '-').ifEmpty { "cheatsheet" }
        return "Cheatsheet-$safe-${System.currentTimeMillis() / 1000}.png"
    }

    private fun saveToGallery() {
        val bmp = bitmap ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), REQ_STORAGE)
            return
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName())
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Cheatsheet")
                }
                val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Galeri menolak menyimpan")
                contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            } else {
                @Suppress("DEPRECATION")
                MediaStore.Images.Media.insertImage(contentResolver, bmp, fileName(), "Cheatsheet $title")
                    ?: throw IllegalStateException("Galeri menolak menyimpan")
            }
            Toast.makeText(this, "Tersimpan di galeri (album Cheatsheet)", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Gagal menyimpan: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_STORAGE) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
                saveToGallery()
            } else {
                Toast.makeText(this, "Izin penyimpanan ditolak. Gunakan tombol Bagikan.", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun share() {
        val bmp = bitmap ?: return
        try {
            val dir = File(cacheDir, "bagikan").apply { mkdirs() }
            val file = File(dir, "cheatsheet.png")
            file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val uri = FileProvider.getUriForFile(this, "$packageName.files", file)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "Cheatsheet: $title")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(send, "Bagikan cheatsheet"))
        } catch (e: Exception) {
            Toast.makeText(this, "Gagal membagikan: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}
