package com.example.data.local

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.provider.OpenableColumns
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.data.model.LineEnding
import com.example.data.model.SyntaxLanguage
import com.example.data.model.TextEncoding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

data class LoadedDocument(
    val uriString: String,
    val title: String,
    val text: String,
    val encoding: TextEncoding,
    val lineEnding: LineEnding,
    val language: SyntaxLanguage,
    val byteSize: Long,
)

class FileEngine(private val context: Context) {

    suspend fun readUri(
        uri: Uri,
        forcedEncoding: TextEncoding? = null,
    ): Result<LoadedDocument> = withContext(Dispatchers.IO) {
        runCatching {
            // Try persisting read/write permission when opened via SAF
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            } catch (_: SecurityException) {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                } catch (_: SecurityException) {
                    // Non-persistable URI (e.g. from external share intent) — proceed cleanly
                }
            }

            val displayName = resolveDisplayName(uri) ?: "untitled.txt"
            val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                var total = 0
                val maxBytes = 8 * 1024 * 1024 // 8 MB safety ceiling for smooth mobile editing
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) {
                        error("File exceeds 8 MB editor safety limit")
                    }
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            } ?: error("Unable to open file stream")

            val encoding = forcedEncoding ?: TextEncoding.detectFromBytes(bytes)
            val decoded = TextEncoding.decode(bytes, encoding)
            val lineEnding = LineEnding.detect(decoded)
            val normalizedText = LineEnding.normalizeToLf(decoded)
            val language = SyntaxLanguage.fromFileName(displayName)

            LoadedDocument(
                uriString = uri.toString(),
                title = displayName,
                text = normalizedText,
                encoding = encoding,
                lineEnding = lineEnding,
                language = language,
                byteSize = bytes.size.toLong(),
            )
        }
    }

    suspend fun writeUri(
        uri: Uri,
        lfContent: String,
        encoding: TextEncoding,
        lineEnding: LineEnding,
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val formatted = LineEnding.applyEnding(lfContent, lineEnding)
            val bytes = TextEncoding.encode(formatted, encoding)
            context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: error("Unable to write to destination file")
            bytes.size
        }
    }

    fun resolveDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            } ?: uri.lastPathSegment?.substringAfterLast('/')
    }.getOrNull()

    fun shareText(title: String, content: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, content)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, "Share $title").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun printDocument(activityContext: Context, title: String, content: String) {
        val escaped = content
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        val html = """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8"/>
              <style>
                body { font-family: monospace; font-size: 11px; line-height: 1.5; color: #111827; margin: 16px; }
                h3 { font-family: sans-serif; border-bottom: 1px solid #d1d5db; padding-bottom: 6px; margin-bottom: 12px; }
                pre { white-space: pre-wrap; word-wrap: break-word; margin: 0; }
              </style>
            </head>
            <body>
              <h3>${title.replace("<", "&lt;").replace(">", "&gt;")}</h3>
              <pre>$escaped</pre>
            </body>
            </html>
        """.trimIndent()

        val webView = WebView(activityContext)
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false
            override fun onPageFinished(view: WebView?, url: String?) {
                val printManager = activityContext.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                    ?: return
                val adapter = view?.createPrintDocumentAdapter(title) ?: return
                printManager.print(
                    title,
                    adapter,
                    PrintAttributes.Builder().build(),
                )
            }
        }
        webView.loadDataWithBaseURL(null, html, "text/HTML", "UTF-8", null)
    }
}
