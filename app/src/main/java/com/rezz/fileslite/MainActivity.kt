package com.rezz.fileslite

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.ComponentName
import android.content.ServiceConnection
import android.os.IBinder
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.content.pm.PackageManager
import rikka.shizuku.Shizuku
import rikka.shizuku.Shizuku.UserServiceArgs
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.documentfile.provider.DocumentFile
import java.io.IOException

class MainActivity : Activity() {
    private val picker = 4101
    private val shizukuRequestCode = 9021
    private val transferPickerRequest = 4102
    private var pendingTransfer: DocumentFile? = null
    private var pendingMove = false
    private val shizukuPermissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == shizukuRequestCode) {
            runOnUiThread {
                if (grantResult == PackageManager.PERMISSION_GRANTED) showShizukuStatus()
                else {
                    toast("Izin Shizuku ditolak")
                    AlertDialog.Builder(this).setTitle("Shizuku ditolak")
                        .setMessage("Kamu dapat mencoba Root atau memakai pemilih folder Android.")
                        .setPositiveButton("Coba Root") { _, _ -> openRootBrowser() }
                        .setNegativeButton("Nanti", null).show()
                }
            }
        }
    }
    private var root: DocumentFile? = null
    private var current: DocumentFile? = null
    private data class PrivEntry(val path: String, val directory: Boolean) { val name: String get() = path.substringAfterLast('/').ifEmpty { "/" } }
    private var privilegedBackend: String? = null
    private var privilegedPath: String = "/"
    private var privilegedService: IPrivilegedFileService? = null
    private val privilegedServiceArgs by lazy {
        UserServiceArgs(ComponentName(this, PrivilegedFileService::class.java))
            .daemon(false).processNameSuffix("fileslite").tag("fileslite-privileged").version(1)
    }
    private val privilegedServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            privilegedService = IPrivilegedFileService.Stub.asInterface(service)
            runOnUiThread { refreshPrivileged() }
        }
        override fun onServiceDisconnected(name: ComponentName?) {
            privilegedService = null
            runOnUiThread { toast("Layanan Shizuku terputus") }
        }
    }
    private var hidden = false
    private var query = ""
    private lateinit var list: LinearLayout
    private lateinit var location: TextView
    private lateinit var search: EditText

    private val ink = Color.rgb(31, 41, 55)
    private val accent = Color.rgb(37, 99, 235)
    private val surface = Color.WHITE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Toast.makeText(this, "beta 1.4 by rezz", Toast.LENGTH_SHORT).show()
        Shizuku.addRequestPermissionResultListener(shizukuPermissionListener)
        buildUi()
        openShizukuPanel()
    }

    private fun buildUi() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 18, 16, 12)
            setBackgroundColor(Color.rgb(245, 247, 251))
        }
        page.addView(TextView(this).apply {
            text = "Files lite Ultimate++"
            textSize = 24f
            setTextColor(ink)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
        }, full())
        page.addView(TextView(this).apply {
            text = "BETA 1.4  •  FILE MANAGER"
            textSize = 11f
            setTextColor(Color.GRAY)
            gravity = Gravity.CENTER
            setPadding(0, 4, 0, 14)
        }, full())

        val top = LinearLayout(this)
        top.addView(btn("Pilih folder") { pickFolder() }, weight())
        top.addView(btn("Folder baru") { createItem(true) }, weight())
        top.addView(btn("File baru") { createItem(false) }, weight())
        page.addView(top, full())

        search = EditText(this).apply {
            hint = "Cari file atau folder..."
            setSingleLine(true)
            textSize = 14f
            setPadding(14, 8, 14, 8)
            setBackgroundColor(surface)
            addTextChangedListener(SimpleTextWatcher { query = it.trim(); refresh() })
        }
        val searchParams = full().apply { topMargin = 8; bottomMargin = 4 }
        page.addView(search, searchParams)

        val options = LinearLayout(this)
        options.addView(btn("Hidden: OFF") {
            hidden = !hidden
            (it as Button).text = if (hidden) "Hidden: ON" else "Hidden: OFF"
            refresh()
        }, weight())
        options.addView(btn("Naik") { goUp() }, weight())
        options.addView(btn("Shizuku / Root") { openShizukuPanel() }, weight())
        page.addView(options, full())

        location = TextView(this).apply {
            setTextColor(ink)
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(4, 12, 4, 8)
        }
        page.addView(location, full())

        val scroll = ScrollView(this)
        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(list)
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        page.addView(TextView(this).apply {
            text = "Akses mengikuti izin folder Android yang kamu berikan. Akses / penuh memerlukan hak sistem."
            textSize = 10f
            setTextColor(Color.GRAY)
            setPadding(2, 8, 2, 0)
        }, full())
        setContentView(page)
        refresh()
    }

    private fun full() = LinearLayout.LayoutParams(-1, -2)
    private fun weight() = LinearLayout.LayoutParams(0, -2, 1f)

    private fun btn(label: String, action: (View) -> Unit) =
        Button(this).apply {
            text = label
            textSize = 11f
            isAllCaps = false
            setTextColor(Color.WHITE)
            setBackgroundTintList(android.content.res.ColorStateList.valueOf(accent))
            setOnClickListener(action)
        }

    private fun activateShizukuBrowser() {
        try {
            if (!Shizuku.pingBinder() || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) { toast("Izin Shizuku belum tersedia"); return }
            privilegedBackend = "Shizuku UID " + Shizuku.getUid()
            privilegedPath = "/"
            if (privilegedService == null) {
                toast("Menghubungkan layanan Shizuku...")
                Shizuku.bindUserService(privilegedServiceArgs, privilegedServiceConnection)
            } else refreshPrivileged()
        } catch (e: Exception) { toast("Shizuku gagal: " + e.message) }
    }

    private fun openRootBrowser() { privilegedBackend = "Root"; privilegedPath = "/"; refreshPrivileged() }
    private fun shellQuote(value: String): String = "'" + value.replace("'", "'\\''") + "'"

    private fun refreshPrivileged() {
        list.removeAllViews()
        location.text = "LOKASI  " + privilegedPath + "  •  " + privilegedBackend
        list.addView(info("Memuat direktori..."))
        val path = privilegedPath
        val backend = privilegedBackend ?: return
        val term = query
        Thread {
            try {
                val service = privilegedService
                val entries = if (term.isNotBlank()) {
                    val matches = if (backend.startsWith("Shizuku")) {
                        (service ?: throw IOException("Layanan Shizuku belum tersambung")).searchFiles(path, term).toList()
                    } else {
                        val command = "find " + shellQuote(path) + " -type f -iname " + shellQuote("*$term*") + " -print | head -n 500"
                        runRoot(command).lineSequence().filter { it.isNotBlank() }.toList()
                    }
                    matches.mapNotNull { match ->
                        if (backend.startsWith("Shizuku")) {
                            when {
                                match.startsWith("D|") -> PrivEntry(match.substring(2), true)
                                match.startsWith("F|") -> PrivEntry(match.substring(2), false)
                                else -> null
                            }
                        } else PrivEntry(match, false)
                    }
                } else {
                    val raw = if (backend.startsWith("Shizuku")) {
                        (service ?: throw IOException("Layanan Shizuku belum tersambung")).listDirectory(path).toList()
                    } else {
                        runRoot("ls -1Ap -- " + shellQuote(path)).lineSequence().filter { it.isNotBlank() }.toList()
                    }
                    raw.mapNotNull { item ->
                        if (backend.startsWith("Shizuku")) {
                            when {
                                item.startsWith("D|") -> PrivEntry(joinPath(path, item.substring(2)), true)
                                item.startsWith("F|") -> PrivEntry(joinPath(path, item.substring(2)), false)
                                else -> null
                            }
                        } else if (item != "./" && item != "../") {
                            PrivEntry(joinPath(path, item.removeSuffix("/")), item.endsWith("/"))
                        } else null
                    }
                }.sortedWith(compareBy<PrivEntry> { !it.directory }.thenBy { it.name.lowercase() })
                runOnUiThread {
                    if (privilegedPath != path || privilegedBackend != backend || query != term) return@runOnUiThread
                    list.removeAllViews()
                    if (entries.isEmpty()) list.addView(info(if (term.isBlank()) "Direktori kosong." else "Tidak ada hasil pencarian."))
                    entries.forEach { entry ->
                        val card = LinearLayout(this).apply {
                            orientation = LinearLayout.VERTICAL
                            setPadding(12, 8, 12, 8)
                            setBackgroundColor(surface)
                        }
                        val name = TextView(this).apply {
                            text = (if (entry.directory) "📁  " else "📄  ") + entry.name + if (term.isNotBlank()) "\n" + entry.path else ""
                            textSize = 14f
                            setTextColor(ink)
                            setPadding(2, 6, 2, 8)
                            setOnClickListener {
                                if (entry.directory) {
                                    privilegedPath = entry.path
                                    search.setText("")
                                    refreshPrivileged()
                                } else editPrivilegedFile(entry.path)
                            }
                        }
                        card.addView(name, full())
                        val actions = LinearLayout(this)
                        if (!entry.directory) actions.addView(btn("Edit") { editPrivilegedFile(entry.path) }, weight())
                        actions.addView(btn("Copy") { transferPrivileged(entry.path, false) }, weight())
                        actions.addView(btn("Move") { transferPrivileged(entry.path, true) }, weight())
                        actions.addView(btn("Hapus") { confirmPrivilegedDelete(entry.path) }, weight())
                        card.addView(actions, full())
                        list.addView(card, full().apply { bottomMargin = 6 })
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    list.removeAllViews()
                    list.addView(info("Akses gagal: " + (e.message ?: "kesalahan tidak diketahui")))
                }
            }
        }.start()
    }

    private fun joinPath(parent: String, child: String): String =
        if (parent == "/") "/$child" else parent.trimEnd('/') + "/" + child

    private fun runRoot(command: String): String {
        val process = ProcessBuilder("su", "-c", command).start()
        val output = process.inputStream.bufferedReader().use { it.readText() }
        val error = process.errorStream.bufferedReader().use { it.readText() }
        val code = process.waitFor()
        if (code != 0) throw IOException(error.ifBlank { "Perintah gagal (kode $code)" })
        return output
    }

    private fun protectedPath(path: String): Boolean {
        val normalized = java.io.File(path).canonicalPath
        val blocked = listOf("/", "/system", "/vendor", "/product", "/system_ext", "/data", "/metadata", "/apex", "/proc", "/sys", "/dev")
        return blocked.any { normalized == it || normalized.startsWith("$it/") }
    }

    private fun editPrivilegedFile(path: String) {
        Thread {
            try {
                val content = if (privilegedBackend?.startsWith("Shizuku") == true) {
                    (privilegedService ?: throw IOException("Layanan Shizuku terputus")).readText(path)
                } else runRoot("cat -- " + shellQuote(path))
                runOnUiThread {
                    val editor = EditText(this).apply {
                        setText(content)
                        gravity = Gravity.TOP
                        textSize = 14f
                        minLines = 10
                        setPadding(12, 10, 12, 10)
                    }
                    AlertDialog.Builder(this).setTitle("Editor: ${path.substringAfterLast('/')}")
                        .setView(ScrollView(this).apply { addView(editor) })
                        .setNegativeButton("Batal", null)
                        .setPositiveButton("Simpan") { _, _ ->
                            val updated = editor.text.toString()
                            Thread {
                                try {
                                    if (privilegedBackend?.startsWith("Shizuku") == true) {
                                        (privilegedService ?: throw IOException("Layanan Shizuku terputus")).writeText(path, updated)
                                    } else {
                                        require(!protectedPath(path)) { "Lokasi sistem dilindungi" }
                                        val encoded = android.util.Base64.encodeToString(updated.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
                                        runRoot("printf '%s' " + shellQuote(encoded) + " | base64 -d > " + shellQuote(path))
                                    }
                                    runOnUiThread { toast("File berhasil disimpan") }
                                } catch (e: Exception) {
                                    runOnUiThread { toast("Gagal menyimpan: ${e.message}") }
                                }
                            }.start()
                        }.show()
                }
            } catch (e: Exception) {
                runOnUiThread { toast("Tidak bisa membuka file teks: ${e.message}") }
            }
        }.start()
    }

    private fun transferPrivileged(source: String, move: Boolean) {
        if (protectedPath(source)) return toast("Lokasi sistem dilindungi")
        val field = EditText(this).apply {
            setSingleLine(true)
            setText(joinPath(privilegedPath, java.io.File(source).name))
            hint = "Path tujuan lengkap"
        }
        AlertDialog.Builder(this).setTitle(if (move) "Pindahkan ke" else "Salin ke")
            .setMessage("Masukkan path tujuan lengkap, termasuk nama file/folder.")
            .setView(field)
            .setNegativeButton("Batal", null)
            .setPositiveButton(if (move) "Pindahkan" else "Salin") { _, _ ->
                val destination = field.text.toString().trim()
                if (!destination.startsWith("/") || destination == source ||
                    destination.startsWith(source.trimEnd('/') + "/") ||
                    protectedPath(destination)) {
                    toast("Path tujuan tidak valid atau dilindungi")
                } else if (move) {
                    AlertDialog.Builder(this).setTitle("Konfirmasi Move")
                        .setMessage("Sumber akan dipindahkan dan tidak lagi berada di lokasi awal. Lanjutkan?")
                        .setNegativeButton("Batal", null)
                        .setPositiveButton("Ya, pindahkan") { _, _ -> performPrivilegedTransfer(source, destination, true) }
                        .show()
                } else performPrivilegedTransfer(source, destination, false)
            }.show()
    }

    private fun performPrivilegedTransfer(source: String, destination: String, move: Boolean) {
        Thread {
            try {
                if (privilegedBackend?.startsWith("Shizuku") == true) {
                    val service = privilegedService ?: throw IOException("Layanan Shizuku terputus")
                    if (move) service.movePath(source, destination) else service.copyPath(source, destination)
                } else {
                    require(!protectedPath(source)) { "Sumber berada di lokasi sistem yang dilindungi" }
                    require(!protectedPath(destination)) { "Tujuan berada di lokasi sistem yang dilindungi" }
                    val command = (if (move) "mv" else "cp -a") + " -- " + shellQuote(source) + " " + shellQuote(destination)
                    runRoot(command)
                }
                runOnUiThread { toast(if (move) "Move berhasil" else "Copy berhasil"); refreshPrivileged() }
            } catch (e: Exception) {
                runOnUiThread { toast("Operasi gagal: ${e.message}") }
            }
        }.start()
    }

    private fun confirmPrivilegedDelete(path: String) {
        if (protectedPath(path)) return toast("Direktori sistem penting dilindungi")
        AlertDialog.Builder(this).setTitle("Hapus item?")
            .setMessage("Hapus permanen ${path.substringAfterLast('/')}? Tindakan ini tidak dapat dibatalkan.")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Hapus") { _, _ ->
                Thread {
                    try {
                        if (privilegedBackend?.startsWith("Shizuku") == true) {
                            (privilegedService ?: throw IOException("Layanan Shizuku terputus")).deletePath(path)
                        } else runRoot("rm -rf -- " + shellQuote(path))
                        runOnUiThread { toast("Item dihapus"); refreshPrivileged() }
                    } catch (e: Exception) {
                        runOnUiThread { toast("Gagal menghapus: ${e.message}") }
                    }
                }.start()
            }.show()
    }

    private fun openShizukuPanel() {
        try {
            if (!Shizuku.pingBinder()) {
                AlertDialog.Builder(this)
                    .setTitle("Shizuku belum aktif")
                    .setMessage("Aktifkan layanan Shizuku terlebih dahulu. Files lite tidak akan menyalakan layanan atau meminta akses diam-diam.")
                    .setPositiveButton("Coba Root") { _, _ -> openRootBrowser() }
                    .setNegativeButton("Nanti", null)
                    .show()
                return
            }
            if (Shizuku.isPreV11()) {
                toast("Versi Shizuku ini terlalu lama. Perbarui Shizuku.")
                return
            }
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                showShizukuStatus()
            } else {
                Shizuku.requestPermission(shizukuRequestCode)
            }
        } catch (e: Exception) {
            toast("Tidak dapat memeriksa Shizuku: ${e.message}")
        }
    }

    private fun showShizukuStatus() {
        try {
            val uid = Shizuku.getUid()
            val mode = when (uid) {
                0 -> "Root (UID 0)"
                2000 -> "ADB / Shell (UID 2000)"
                else -> "UID $uid"
            }
            AlertDialog.Builder(this)
                .setTitle("Koneksi Shizuku aktif")
                .setMessage(
                    "Izin aplikasi: diberikan\nBackend terdeteksi: $mode\n\n" +
                    "Ini memeriksa koneksi dan izin saja. Operasi file istimewa belum diaktifkan pada beta ini. " +
                    "Akses tetap memerlukan persetujuan pengguna untuk setiap fitur."
                )
                .setPositiveButton("Buka /") { _, _ -> activateShizukuBrowser() }
                .setNegativeButton("Batal", null)
                .show()
        } catch (e: Exception) {
            toast("Status Shizuku tidak tersedia: ${e.message}")
        }
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(shizukuPermissionListener)
        try {
            if (privilegedService != null) {
                Shizuku.unbindUserService(privilegedServiceArgs, privilegedServiceConnection, true)
                privilegedService = null
            }
        } catch (_: Exception) {}
        super.onDestroy()
    }

    private fun pickFolder() =
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), picker)

    private fun refresh() {
        if (privilegedBackend != null) { refreshPrivileged(); return }
        list.removeAllViews()
        val dir = current
        if (dir == null) {
            location.text = "Pilih folder untuk mulai"
            list.addView(info("Belum ada folder dipilih."))
            return
        }
        location.text = "LOKASI  /  " + (dir.name ?: "Folder terpilih")
        val entries = dir.listFiles()
            .filter { hidden || !(it.name ?: "").startsWith(".") }
            .filter { query.isBlank() || (it.name ?: "").contains(query, ignoreCase = true) }
            .sortedWith(compareBy<DocumentFile> { !it.isDirectory }.thenBy { it.name ?: "" })

        if (entries.isEmpty()) {
            list.addView(info(if (query.isBlank()) "Folder kosong." else "Tidak ada hasil pencarian."))
        }
        entries.forEach { item ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(12, 10, 12, 10)
                setBackgroundColor(surface)
            }
            val name = TextView(this).apply {
                text = (if (item.isDirectory) "📁  " else "📄  ") + (item.name ?: "(tanpa nama)")
                textSize = 15f
                setTextColor(ink)
                setPadding(2, 4, 2, 8)
                setOnClickListener {
                    if (item.isDirectory) {
                        current = item
                        search.setText("")
                        refresh()
                    } else editFile(item)
                }
            }
            card.addView(name, full())
            val row1 = LinearLayout(this)
            row1.addView(btn("Edit") { if (item.isFile) editFile(item) else toast("Pilih folder untuk membukanya") }, weight())
            row1.addView(btn("Copy") { copyItem(item) }, weight())
            row1.addView(btn("Move") { moveItem(item) }, weight())
            card.addView(row1, full())
            val row2 = LinearLayout(this)
            row2.addView(btn("Rename") { rename(item) }, weight())
            row2.addView(btn("Hapus") { confirmDelete(item) }, weight())
            card.addView(row2, full())
            val params = full().apply { bottomMargin = 8 }
            list.addView(card, params)
        }
    }

    private fun info(message: String) = TextView(this).apply {
        text = message
        textSize = 14f
        setTextColor(Color.GRAY)
        setPadding(12, 20, 12, 20)
    }

    private fun createItem(folder: Boolean) {
        val dir = current ?: return toast("Pilih folder terlebih dahulu")
        askName(if (folder) "Nama folder baru" else "Nama file baru") { name ->
            val made = if (folder) dir.createDirectory(name) else dir.createFile(mimeFor(name), name)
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
                    !value.contains("/") && !value.contains("\\")
                ) done(value) else toast("Nama tidak valid")
            }.show()
    }

    private fun editFile(file: DocumentFile) {
        if (!file.isFile) return toast("Hanya file yang bisa diedit")
        try {
            val input = contentResolver.openInputStream(file.uri)
                ?: return toast("File tidak bisa dibaca")
            val text = input.bufferedReader(Charsets.UTF_8).use { it.readText() }
            if (text.length > 500_000) return toast("File terlalu besar untuk editor teks beta")
            val editor = EditText(this).apply {
                setText(text)
                gravity = Gravity.TOP
                textSize = 14f
                minLines = 10
                setPadding(12, 10, 12, 10)
            }
            AlertDialog.Builder(this)
                .setTitle("Edit: ${file.name}")
                .setView(ScrollView(this).apply { addView(editor) })
                .setNegativeButton("Batal", null)
                .setNeutralButton("Simpan") { _, _ ->
                    try {
                        contentResolver.openOutputStream(file.uri, "wt")?.bufferedWriter(Charsets.UTF_8)?.use {
                            it.write(editor.text.toString())
                        } ?: throw IOException("Tidak bisa menulis file")
                        toast("File berhasil disimpan")
                    } catch (e: Exception) {
                        toast("Gagal menyimpan: ${e.message}")
                    }
                }.show()
        } catch (e: Exception) {
            toast("Tidak dapat membuka sebagai teks: ${e.message}")
        }
    }

    private fun copyItem(item: DocumentFile) = chooseTransferDestination(item, false)

    private fun moveItem(item: DocumentFile) = chooseTransferDestination(item, true)

    private fun chooseTransferDestination(item: DocumentFile, move: Boolean) {
        pendingTransfer = item
        pendingMove = move
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
        startActivityForResult(intent, transferPickerRequest)
    }

    private fun completeTransfer(uri: Uri) {
        val source = pendingTransfer ?: return
        val destination = DocumentFile.fromTreeUri(this, uri) ?: return toast("Folder tujuan tidak valid")
        if (source.uri == destination.uri) {
            pendingTransfer = null
            return toast("Sumber dan tujuan tidak boleh sama")
        }
        askName(if (pendingMove) "Pindahkan sebagai" else "Salin sebagai", source.name ?: "") { newName ->
            val shouldMove = pendingMove
            if (shouldMove) {
                AlertDialog.Builder(this)
                    .setTitle("Konfirmasi Move")
                    .setMessage("Item akan disalin ke folder tujuan, lalu sumber dihapus. Lanjutkan?")
                    .setNegativeButton("Batal", null)
                    .setPositiveButton("Pindahkan") { _, _ -> runTransfer(source, destination, newName, true) }
                    .show()
            } else runTransfer(source, destination, newName, false)
        }
    }

    private fun runTransfer(source: DocumentFile, destination: DocumentFile, name: String, move: Boolean) {
        try {
            val copied = copyDocument(source, destination, name)
            if (move && !deleteTree(source)) {
                deleteTree(copied)
                toast("Sumber gagal dihapus; salinan tujuan dibersihkan jika memungkinkan")
            } else {
                toast(if (move) "Move berhasil" else "Copy berhasil")
            }
            refresh()
        } catch (e: Exception) {
            toast("Operasi gagal: ${e.message}")
        } finally {
            pendingTransfer = null
        }
    }

    private fun copyDocument(source: DocumentFile, parent: DocumentFile, name: String): DocumentFile {
        if (source.isDirectory) {
            val target = parent.createDirectory(name) ?: throw IOException("Nama tujuan sudah ada atau tidak diizinkan")
            source.listFiles().forEach { child ->
                copyDocument(child, target, child.name ?: "item")
            }
            return target
        }
        val target = parent.createFile(source.type ?: mimeFor(name), name)
            ?: throw IOException("Tidak bisa membuat file tujuan")
        contentResolver.openInputStream(source.uri).use { input ->
            if (input == null) throw IOException("Tidak bisa membaca sumber")
            contentResolver.openOutputStream(target.uri, "w").use { output ->
                if (output == null) throw IOException("Tidak bisa menulis tujuan")
                input.copyTo(output)
            }
        }
        return target
    }

    private fun deleteTree(item: DocumentFile): Boolean {
        if (item.isDirectory) {
            item.listFiles().forEach { if (!deleteTree(it)) return false }
        }
        return item.delete()
    }

    private fun confirmDelete(item: DocumentFile) {
        AlertDialog.Builder(this).setTitle("Hapus item?")
            .setMessage("Hapus ${item.name}? Tindakan ini tidak selalu bisa dibatalkan.")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Hapus") { _, _ ->
                toast(if (deleteTree(item)) "Item dihapus" else "Gagal menghapus")
                refresh()
            }.show()
    }

    private fun mimeFor(name: String): String =
        if (name.endsWith(".txt", true) || name.endsWith(".log", true) ||
            name.endsWith(".json", true) || name.endsWith(".xml", true) ||
            name.endsWith(".sh", true) || name.endsWith(".kt", true) ||
            name.endsWith(".md", true) || name.endsWith(".properties", true)
        ) "text/plain" else "application/octet-stream"

    private fun goUp() {
        if (privilegedBackend != null) {
            if (privilegedPath != "/") {
                privilegedPath = privilegedPath.substringBeforeLast('/', "").ifEmpty { "/" }
                refreshPrivileged()
            } else toast("Sudah di direktori /")
            return
        }
        val parent = current?.parentFile
        if (parent != null) {
            current = parent
            refresh()
        } else toast("Sudah di folder teratas yang dipilih")
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    @Deprecated("Android system folder picker")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if ((requestCode == picker || requestCode == transferPickerRequest) && resultCode == RESULT_OK) {
            val uri: Uri = data?.data ?: return
            val flags = data.flags and
                (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            contentResolver.takePersistableUriPermission(uri, flags)
            if (requestCode == picker) {
                root = DocumentFile.fromTreeUri(this, uri)
                current = root
                toast("Izin folder diberikan")
                refresh()
            } else {
                completeTransfer(uri)
            }
        }
    }

    override fun onBackPressed() {
        val now = current
        if (now != null && root != null && now.uri != root!!.uri) goUp()
        else super.onBackPressed()
    }
}

private class SimpleTextWatcher(val changed: (String) -> Unit) : android.text.TextWatcher {
    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
        changed(s?.toString() ?: "")
    }
    override fun afterTextChanged(s: android.text.Editable?) {}
}