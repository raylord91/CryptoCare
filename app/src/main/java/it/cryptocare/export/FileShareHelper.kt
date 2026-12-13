package it.cryptocare.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import it.cryptocare.R
import java.io.File

object FileShareHelper {

    fun writeExportFile(context: Context, fileName: String, content: String): Uri {
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportsDir, fileName)
        file.writeText(content)
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun shareFile(context: Context, fileName: String, content: String, mimeType: String, chooserTitle: String) {
        val uri = writeExportFile(context, fileName, content)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun openCalendarIcs(context: Context, fileName: String, icsContent: String) {
        val uri = writeExportFile(context, fileName, icsContent)
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "text/calendar")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(Intent.createChooser(viewIntent, context.getString(R.string.share_add_to_calendar)))
        } catch (_: Exception) {
            shareFile(context, fileName, icsContent, "text/calendar", context.getString(R.string.share_export_ics))
        }
    }
}
