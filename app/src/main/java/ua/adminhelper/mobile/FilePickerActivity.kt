package ua.adminhelper.mobile

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle

class FilePickerActivity : Activity() {
    companion object { const val ACTION_IMPORT_RESULT = "ua.adminhelper.mobile.IMPORT_RESULT" }
    private val request = 801
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
        }
        startActivityForResult(pick, request)
    }
    @Deprecated("Deprecated API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == request && resultCode == RESULT_OK) {
            val uri: Uri? = data?.data
            if (uri != null) {
                try {
                    val raw = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    if (raw != null) sendBroadcast(Intent(ACTION_IMPORT_RESULT).setPackage(packageName).putExtra("json", raw))
                } catch (_: Exception) { }
            }
        }
        finish()
    }
}
