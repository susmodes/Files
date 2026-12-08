package com.rezz.fileslite

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files

class PrivilegedFileService : IPrivilegedFileService.Stub() {
    private fun checked(path: String): File {
        require(path.startsWith("/")) { "Path harus absolut" }
        return File(path).canonicalFile
    }

    private fun protected(file: File): Boolean {
        val p = file.path
        val blocked = listOf("/", "/system", "/vendor", "/product", "/system_ext",
            "/data", "/metadata", "/apex", "/proc", "/sys", "/dev")
        return blocked.any { p == it || p.startsWith("$it/") }
    }

    override fun listDirectory(path: String): Array<String> {
        val dir = checked(path)
        require(dir.isDirectory) { "Bukan direktori atau tidak dapat dibaca" }
        return dir.listFiles()?.map {
            (if (it.isDirectory) "D|" else "F|") + it.name
        }?.toTypedArray() ?: throw IOException("Gagal membaca direktori")
    }

    override fun readText(path: String): String {
        val file = checked(path)
        require(file.isFile && file.length() <= 1_000_000) { "Hanya file teks hingga 1 MB yang didukung" }
        return FileInputStream(file).bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    override fun writeText(path: String, content: String): Boolean {
        val file = checked(path)
        require(file.isFile && !protected(file)) { "Lokasi file tidak diizinkan" }
        require(content.toByteArray(Charsets.UTF_8).size <= 1_000_000) { "Konten melebihi batas 1 MB" }
        val temp = File(file.parentFile, file.name + ".fileslite.tmp")
        FileOutputStream(temp).bufferedWriter(Charsets.UTF_8).use { it.write(content) }
        if (!temp.renameTo(file)) {
            temp.delete()
            throw IOException("Gagal menyimpan file")
        }
        return true
    }

    private fun copyRec(src: File, dst: File) {
        require(!Files.isSymbolicLink(src.toPath())) { "Symbolic link tidak disalin" }
        if (src.isDirectory) {
            require(dst.mkdirs() || dst.isDirectory) { "Gagal membuat folder tujuan" }
            src.listFiles()?.forEach { child -> copyRec(child, File(dst, child.name)) }
        } else {
            dst.parentFile?.let { require(it.mkdirs() || it.isDirectory) }
            FileInputStream(src).use { input ->
                FileOutputStream(dst).use { output -> input.copyTo(output) }
            }
        }
    }

    override fun copyPath(source: String, destination: String): Boolean {
        val src = checked(source)
        val dst = checked(destination)
        require(src.exists() && !protected(src)) { "Sumber tidak diizinkan" }
        require(!dst.exists() && !dst.toPath().startsWith(src.toPath())) { "Tujuan sudah ada atau berada di dalam sumber" }
        copyRec(src, dst)
        return true
    }

    override fun movePath(source: String, destination: String): Boolean {
        val src = checked(source)
        val dst = checked(destination)
        require(src.exists() && !protected(src)) { "Sumber tidak diizinkan" }
        require(!dst.exists() && !dst.toPath().startsWith(src.toPath())) { "Tujuan sudah ada atau berada di dalam sumber" }
        dst.parentFile?.let { require(it.mkdirs() || it.isDirectory) }
        try {
            Files.move(src.toPath(), dst.toPath())
        } catch (_: Exception) {
            copyRec(src, dst)
            if (!deleteRec(src)) {
                deleteRec(dst)
                throw IOException("Sumber gagal dihapus; salinan dibatalkan")
            }
        }
        return true
    }

    private fun deleteRec(file: File): Boolean {
        if (file.isDirectory) {
            val children = file.listFiles() ?: return false
            for (child in children) if (!deleteRec(child)) return false
        }
        return file.delete()
    }

    override fun deletePath(path: String): Boolean {
        val file = checked(path)
        require(file.exists() && !protected(file)) { "Direktori sistem penting tidak boleh dihapus" }
        return deleteRec(file)
    }

    override fun searchFiles(root: String, query: String): Array<String> {
        val base = checked(root)
        require(base.isDirectory) { "Folder pencarian tidak valid" }
        require(query.isNotBlank() && query.length <= 120) { "Kata pencarian tidak valid" }
        val results = ArrayList<String>()
        fun walk(dir: File, depth: Int) {
            if (depth > 20 || results.size >= 500) return
            dir.listFiles()?.forEach { child ->
                if (results.size >= 500) return
                if (child.name.contains(query, ignoreCase = true)) results.add(child.absolutePath)
                if (child.isDirectory && !Files.isSymbolicLink(child.toPath())) walk(child, depth + 1)
            }
        }
        walk(base, 0)
        return results.toTypedArray()
    }

    override fun destroy() {
        System.exit(0)
    }
}
