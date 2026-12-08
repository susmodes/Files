package com.rezz.fileslite

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import androidx.documentfile.provider.DocumentFile

class MainActivity : Activity() {
    private val picker = 4101
    private var root: DocumentFile? = null
    private var current: DocumentFile? = null
    private var hidden = false
    private lateinit var list: LinearLayout
    private lateinit var location: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Toast.makeText(this, "beta 1.1 by rezz", Toast.LENGTH_SHORT).show()
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 20, 16, 12)
        }
        page.addView(TextView(this).apply {
            text = "Files lite Ultimate++"
            textSize = 24f
            gravity = Gravity.CENTER
        }, full())
        page.addView(TextView(this).apply {
            text = "Beta 1.1 • File Manager"
            gravity = Gravity.CENTER
            setPadding(0, 4, 0, 12)
        }, full())

        val top = LinearLayout(this)
        top.addView(btn("Pilih folder") { pickFolder() }, weight())
        top.addView(btn("Folder baru") { createItem(true) }, weight())
        top.addView(btn("File baru") { createItem(false) }, weight())
        page.addView(top, full())

        val options = LinearLayout(this)
        options.addView(btn("Hidden: OFF") {
            hidden = !hidden
            (it as Button).text = if (hidden) "Hidden: ON" else "Hidden: OFF"
            refresh()
        }, weight())
        options.addView(btn("Naik") { goUp() }, weight())
        page.addView(options, full())

        location = TextView(this).apply { setPadding(0, 12, 0, 8) }
        page.addView(location, full())
        val scroll = ScrollView(this)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(list)
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        page.addView(TextView(this).apply {
            text = "Akses terbatas pada folder yang kamu izinkan melalui Android. Akses seluruh / tidak tersedia tanpa hak sistem."
            textSize = 11f
        }, full())
        setContentView(page)
        refresh()
    }

    private fun full() = LinearLayout.LayoutParams(-1, -2)
    private fun weight() = LinearLayout.LayoutParams(0, -2, 1f)
    private fun btn(label: String, action: (android.view.View) -> Unit) =
        Button(this).apply { text = label; textSize = 11f; setOnClickListener(action) }

    private fun pickFolder() =
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), picker)

    private fun refresh() {
        list.removeAllViews()
        val dir = current
        if (dir == null) {
            location.text = "Pilih folder untuk mulai"
            list.addView(TextView(this).apply { text = "Belum ada folder dipilih." })
            return
        }
        location.text = dir.name ?: "Folder terpilih"
        val entries = dir.listFiles()
            .filter { hidden || !(it.name ?: "").startsWith(".") }
            .sortedWith(compareBy<DocumentFile> { !it.isDirectory }.thenBy { it.name ?: "" })
        if (entries.isEmpty()) list.addView(TextView(this).apply { text = "Folder kosong." })
        entries.forEach { item ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(6, 8, 6, 8)
            }
            row.addView(TextView(this).apply {
                text = (if (item.isDirectory) "📁 " else "📄 ") + (item.name ?: "(tanpa nama)")
                textSize = 16f
                setOnClickListener {
                    if (item.isDirectory) { current = item; refresh() }
                    else AlertDialog.Builder(this@MainActivity)
                        .setTitle(item.name ?: "File")
                        .setMessage("Ukuran: ${item.length()} byte\nTipe: ${item.type ?: "tidak diketahui"}")
                        .setPositiveButton("OK", null).show()
                }
            }, full())
            val actions = LinearLayout(this)
            actions.addView(btn("Rename") { rename(item) }, weight())
            actions.addView(btn("Hapus") {
                AlertDialog.Builder(this).setTitle("Hapus item?")
                    .setMessage("Hapus ${item.name}? Tindakan ini tidak selalu bisa dibatalkan.")
                    .setNegativeButton("Batal", null)
                    .setPositiveButton("Hapus") { _, _ ->
                        toast(if (item.delete()) "Item dihapus" else "Gagal menghapus")
                        refresh()
                    }.show()
            }, weight())
            row.addView(actions, full())
            list.addView(row, full())
            list.addView(android.view.View(this).apply {
                setBackgroundColor(0xFFDDDDDD.toInt())
            }, LinearLayout.LayoutParams(-1, 1))
        }
    }

    private fun createItem(folder: Boolean) {
        val dir = current ?: return toast("Pilih folder terlebih dahulu")
        askName(if (folder) "Nama folder baru" else "Nama file baru") { name ->
            val made = if (folder) dir.createDirectory(name) else dir.createFile("text/plain", name)
            toast(if (made != null) "Berhasil dibuat" else "Gagal membuat item")
            refresh()
        }
    }

    private fun rename(item: DocumentFile) =
        askName("Nama baru", item.name ?: "") { name ->
            toast(if (item.renameTo(name)) "Nama diubah" else "Gagal mengubah nama")
            refresh()
        }

    private fun askName(title: String, initial: String = "", done: (String) -> Unit) {
        val field = EditText(this).apply { setText(initial); hint = "Nama" }
        AlertDialog.Builder(this).setTitle(title).setView(field)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan") { _, _ ->
                val value = field.text.toString().trim()
                if (value.isNotEmpty() && value != "." && value != ".." &&
                    !value.contains("/") && !value.contains("\\") ) done(value)
                else toast("Nama tidak valid")
            }.show()
    }

    private fun goUp() {
        val parent = current?.parentFile
        if (parent != null) { current = parent; refresh() }
        else toast("Sudah di folder teratas yang dipilih")
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    @Deprecated("Android system folder picker")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == picker && resultCode == RESULT_OK) {
            val uri: Uri = data?.data ?: return
            val flags = data.flags and
                (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            contentResolver.takePersistableUriPermission(uri, flags)
            root = DocumentFile.fromTreeUri(this, uri)
            current = root
            toast("Izin folder diberikan")
            refresh()
        }
    }

    override fun onBackPressed() {
        val now = current
        if (now != null && root != null && now.uri != root!!.uri) goUp()
        else super.onBackPressed()
    }
}