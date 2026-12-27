package com.example.data.local

import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.print.PrintAttributes
import android.print.PrintManager
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.data.model.LineEnding
import com.example.data.model.SyntaxLanguage
import com.example.data.model.TextEncoding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

data class FileMetadata(
    val displayName: String? = null,
    val sizeBytes: Long = -1L,
    val lastModifiedMs: Long = 0L,
)

data class LoadedDocument(
    val uriString: String,
    val title: String,
    val text: String,
    val encoding: TextEncoding,
    val lineEnding: LineEnding,
    val language: SyntaxLanguage,
    val byteSize: Long,
    val lastModifiedMs: Long,
)

class FileEngine(private val context: Context) {

    private val draftsDir: File by lazy {
        File(context.filesDir, "tab_drafts").apply { mkdirs() }
    }

    private val fontsDir: File by lazy {
        File(context.filesDir, "fonts").apply { mkdirs() }
    }

    suspend fun readUri(
        uri: Uri,
        forcedEncoding: TextEncoding? = null,
    ): Result<LoadedDocument> = withContext(Dispatchers.IO) {
        runCatching {
            tryPersistPermission(uri)

            val meta = queryFileMetadata(uri)
            val displayName = meta.displayName ?: "untitled.txt"
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                val buffered = BufferedInputStream(stream, 64 * 1024)
                val out = ByteArrayOutputStream(minOf(meta.sizeBytes.coerceAtLeast(16_384L).toInt(), 4 * 1024 * 1024))
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                val maxBytes = 64L * 1024L * 1024L // 64 MB limit (handles 10MB–50MB+ smoothly!)
                while (true) {
                    val read = buffered.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) {
                        error("File exceeds 64 MB limit")
                    }
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            } ?: error("Unable to open file stream")

            val encoding = forcedEncoding ?: TextEncoding.detectFromBytes(rawBytes)
            val decoded = TextEncoding.decode(rawBytes, encoding)
            val lineEnding = LineEnding.detect(decoded.take(65_536))
            val normalizedText = if (lineEnding == LineEnding.LF && !decoded.contains('\r')) {
                decoded
            } else {
                LineEnding.normalizeToLf(decoded)
            }
            val language = SyntaxLanguage.fromFileName(displayName)

            LoadedDocument(
                uriString = uri.toString(),
                title = displayName,
                text = normalizedText,
                encoding = encoding,
                lineEnding = lineEnding,
                language = language,
                byteSize = rawBytes.size.toLong(),
                lastModifiedMs = meta.lastModifiedMs,
            )
        }
    }

    /**
     * Reliably overwrites the exact opened phone-storage file across all Android SAF providers,
     * DocumentsUI, SD cards, and third-party file managers.
     */
    suspend fun writeUri(
        uri: Uri,
        lfContent: String,
        encoding: TextEncoding,
        lineEnding: LineEnding,
    ): Result<FileMetadata> = withContext(Dispatchers.IO) {
        runCatching {
            val formatted = if (lineEnding == LineEnding.LF) lfContent else LineEnding.applyEnding(lfContent, lineEnding)
            val bytes = TextEncoding.encode(formatted, encoding)

            var wrote = false
            var lastError: Throwable? = null

            // Attempt 1: file:// direct overwrite
            if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                runCatching {
                    val file = File(uri.path!!)
                    BufferedOutputStream(FileOutputStream(file, false), 64 * 1024).use { out ->
                        out.write(bytes)
                        out.flush()
                    }
                    wrote = true
                }.onFailure { lastError = it }
            }

            // Attempt 2: SAF ParcelFileDescriptor with "rwt" (truncate safely on Android 10–15+)
            if (!wrote) {
                for (mode in listOf("rwt", "wt", "w")) {
                    val attempt = runCatching {
                        val pfd: ParcelFileDescriptor? = context.contentResolver.openFileDescriptor(uri, mode)
                        if (pfd != null) {
                            pfd.use { fd ->
                                FileOutputStream(fd.fileDescriptor).use { fos ->
                                    if (mode == "w") {
                                        runCatching { fos.channel.truncate(0L) }
                                    }
                                    BufferedOutputStream(fos, 64 * 1024).use { out ->
                                        out.write(bytes)
                                        out.flush()
                                    }
                                }
                            }
                            true
                        } else false
                    }
                    if (attempt.getOrDefault(false)) {
                        wrote = true
                        break
                    } else if (attempt.exceptionOrNull() != null) {
                        lastError = attempt.exceptionOrNull()
                    }
                }
            }

            // Attempt 3: openOutputStream fallback
            if (!wrote) {
                for (mode in listOf("rwt", "wt", "w")) {
                    val attempt = runCatching {
                        context.contentResolver.openOutputStream(uri, mode)?.use { raw ->
                            BufferedOutputStream(raw, 64 * 1024).use { out ->
                                out.write(bytes)
                                out.flush()
                            }
                            true
                        } ?: false
                    }
                    if (attempt.getOrDefault(false)) {
                        wrote = true
                        break
                    } else if (attempt.exceptionOrNull() != null) {
                        lastError = attempt.exceptionOrNull()
                    }
                }
            }

            if (!wrote) {
                throw lastError ?: IllegalStateException("File provider denied overwrite permission")
            }

            val updatedMeta = queryFileMetadata(uri)
            FileMetadata(
                displayName = updatedMeta.displayName ?: resolveDisplayName(uri),
                sizeBytes = bytes.size.toLong(),
                lastModifiedMs = if (updatedMeta.lastModifiedMs > 0L) updatedMeta.lastModifiedMs else System.currentTimeMillis(),
            )
        }
    }

    fun queryFileMetadata(uri: Uri): FileMetadata {
        if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            val f = File(uri.path!!)
            if (f.exists()) {
                return FileMetadata(
                    displayName = f.name,
                    sizeBytes = f.length(),
                    lastModifiedMs = f.lastModified(),
                )
            }
        }
        var name: String? = null
        var size = -1L
        var modified = 0L
        runCatching {
            val projection = arrayOf(
                OpenableColumns.DISPLAY_NAME,
                OpenableColumns.SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            )
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) name = cursor.getString(nameIdx)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
                    val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                    if (modIdx >= 0 && !cursor.isNull(modIdx)) modified = cursor.getLong(modIdx)
                }
            }
        }.onFailure {
            // Fallback query without COLUMN_LAST_MODIFIED if provider rejects unknown column
            runCatching {
                val projection = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
                context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIdx >= 0 && !cursor.isNull(nameIdx)) name = cursor.getString(nameIdx)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
                    }
                }
            }
        }
        if (name == null) {
            name = uri.lastPathSegment?.substringAfterLast('/')
        }
        return FileMetadata(displayName = name, sizeBytes = size, lastModifiedMs = modified)
    }

    fun resolveDisplayName(uri: Uri): String? = queryFileMetadata(uri).displayName

    private fun tryPersistPermission(uri: Uri) {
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
                // Non-persistable URI from external app Open-With intent — proceed cleanly
            }
        }
    }

    // ---- External Font Import (.ttf / .otf) ----

    suspend fun importExternalFont(uri: Uri): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val rawName = resolveDisplayName(uri) ?: "custom_font.ttf"
            val ext = rawName.substringAfterLast('.', "ttf").lowercase()
            if (ext !in setOf("ttf", "otf", "ttc")) {
                error("Please select a .ttf or .otf font file")
            }
            val safeFileName = rawName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val destFile = File(fontsDir, "imported_${System.currentTimeMillis()}_$safeFileName")
            context.contentResolver.openInputStream(uri)?.use { input ->
                val outBytes = input.readBytes()
                if (outBytes.size > 25 * 1024 * 1024) {
                    error("Font file is too large (max 25 MB)")
                }
                destFile.writeBytes(outBytes)
            } ?: error("Cannot read selected font file")

            // Validate typeface before keeping
            val valid = runCatching { Typeface.createFromFile(destFile) }.getOrNull()
            if (valid == null || valid == Typeface.DEFAULT) {
                destFile.delete()
                error("Invalid or corrupted font file")
            }

            // Clean older imported fonts so storage stays tidy
            fontsDir.listFiles()?.forEach { f ->
                if (f.absolutePath != destFile.absolutePath) f.delete()
            }

            val displayLabel = rawName.substringBeforeLast('.')
            destFile.absolutePath to displayLabel
        }
    }

    fun clearImportedFonts() {
        runCatching {
            fontsDir.listFiles()?.forEach { it.delete() }
        }
    }

    // ---- Disk-backed Drafts (bypasses Room 2MB SQLite row ceiling for 10MB+ files) ----

    suspend fun saveDraftFile(tabId: String, content: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val f = File(draftsDir, "$tabId.txt")
            val tmp = File(draftsDir, "$tabId.tmp")
            BufferedOutputStream(FileOutputStream(tmp, false), 64 * 1024).use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
            }
            tmp.renameTo(f)
            true
        }.getOrDefault(false)
    }

    suspend fun loadDraftFile(tabId: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val f = File(draftsDir, "$tabId.txt")
            if (f.exists()) f.readText(Charsets.UTF_8) else null
        }.getOrNull()
    }

    suspend fun deleteDraftFile(tabId: String) = withContext(Dispatchers.IO) {
        runCatching {
            File(draftsDir, "$tabId.txt").delete()
            File(draftsDir, "$tabId.tmp").delete()
        }
    }

    // ---- Share / Print ----

    fun shareText(title: String, content: String) {
        val shareBody = if (content.length > 250_000) {
            content.take(250_000) + "\n\n[Truncated for Android Share intent limit]"
        } else content
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, shareBody)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, "Share $title").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun printDocument(activityContext: Context, title: String, content: String) {
        val safeContent = if (content.length > 300_000) content.take(300_000) + "\n\n[Truncated for print preview]" else content
        val escaped = safeContent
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
