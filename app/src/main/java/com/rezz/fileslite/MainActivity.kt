package com.rezz.fileslite

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val folderPickerRequest = 4101
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Toast.makeText(this, "beta 1.0 by rezz", Toast.LENGTH_SHORT).show()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(24, 36, 24, 24)
        }

        val title = TextView(this).apply {
            text = "Files lite Ultimate++"
            textSize = 25f
            gravity = Gravity.CENTER
        }
        root.addView(title, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        val subtitle = TextView(this).apply {
            text = "Beta 1.0 • by rezz"
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 28)
        }
        root.addView(subtitle)

        val choose = Button(this).apply {
            text = "Pilih folder"
            setOnClickListener {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                startActivityForResult(intent, folderPickerRequest)
            }
        }
        root.addView(choose, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        status = TextView(this).apply {
            text = "Belum ada folder yang dipilih. Akses file diberikan oleh Android setelah kamu memilih folder."
            textSize = 15f
            setPadding(0, 24, 0, 0)
        }
        root.addView(status)
        setContentView(root)
    }

    @Deprecated("Uses the platform folder picker for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == folderPickerRequest && resultCode == Activity.RESULT_OK) {
            val uri: Uri = data?.data ?: return
            val flags = data.flags and
                (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            contentResolver.takePersistableUriPermission(uri, flags)
            status.text = "Folder dipilih:\n$uri\n\nAkses dibatasi pada folder yang kamu pilih."
            Toast.makeText(this, "Izin folder diberikan", Toast.LENGTH_SHORT).show()
        }
    }
}
