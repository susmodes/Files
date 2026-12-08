package com.rezz.fileslite

import java.io.File

class PrivilegedFileService : IPrivilegedFileService.Stub() {
    override fun listDirectory(path: String): Array<String> {
        val directory = File(path).canonicalFile
        require(directory.isAbsolute && directory.isDirectory) { "Direktori tidak dapat dibaca" }
        return directory.listFiles()
            ?.map { entry -> (if (entry.isDirectory) "D|" else "F|") + entry.name }
            ?.toTypedArray()
            ?: throw IllegalStateException("Gagal membaca isi direktori")
    }

    override fun destroy() {
        System.exit(0)
    }
}
