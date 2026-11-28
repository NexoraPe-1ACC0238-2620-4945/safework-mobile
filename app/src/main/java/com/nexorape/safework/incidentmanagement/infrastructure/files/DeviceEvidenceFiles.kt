package com.nexorape.safework.incidentmanagement.infrastructure.files

import android.content.*
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.nexorape.safework.incidentmanagement.domain.repositories.*
import kotlinx.coroutines.*
import java.io.*
import java.util.UUID

class DeviceEvidenceFiles(private val context: Context) : EvidenceFiles {
    private val directory = File(context.cacheDir, "evidence/" + UUID.randomUUID())
    @Volatile private var closed = false
    override suspend fun read(source: String): EvidenceFile = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(source)
            require(uri.scheme == "content")
            var name = "evidence"
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    name = cursor.getString(0) ?: name
                    if (!cursor.isNull(1) && cursor.getLong(1) > EVIDENCE_MAX_BYTES) throw IncidentException(IncidentFailure.FILE_TOO_LARGE)
                }
            }
            val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    ensureActive()
                    val count = input.read(buffer); if (count < 0) break
                    if (output.size() + count > EVIDENCE_MAX_BYTES) throw IncidentException(IncidentFailure.FILE_TOO_LARGE)
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            } ?: throw IncidentException(IncidentFailure.STORAGE)
            val type = when {
                bytes.size >= 8 && bytes.copyOf(8).contentEquals(byteArrayOf(-119,80,78,71,13,10,26,10)) -> "image/png"
                bytes.size >= 3 && bytes[0] == (-1).toByte() && bytes[1] == (-40).toByte() && bytes[2] == (-1).toByte() -> "image/jpeg"
                bytes.size >= 5 && String(bytes, 0, 5, Charsets.US_ASCII) == "%PDF-" -> "application/pdf"
                else -> throw IncidentException(IncidentFailure.UNSUPPORTED_FILE)
            }
            EvidenceFile(name, type, bytes)
        } catch (e: CancellationException) { throw e }
        catch (e: IncidentException) { throw e }
        catch (_: Exception) { throw IncidentException(IncidentFailure.STORAGE) }
    }
    override suspend fun open(file: EvidenceFile) {
        val target = withContext(Dispatchers.IO) {
            if (closed) throw CancellationException()
            directory.mkdirs()
            val extension = when (file.contentType) { "application/pdf" -> "pdf"; "image/png" -> "png"; else -> "jpg" }
            File(directory, "evidence.$extension").also { it.writeBytes(file.bytes) }
        }
        withContext(Dispatchers.Main) {
            if (closed) { target.delete(); return@withContext }
            val uri = FileProvider.getUriForFile(context, context.packageName + ".evidence", target)
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, file.contentType)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: ActivityNotFoundException) { throw IncidentException(IncidentFailure.VIEWER_UNAVAILABLE) }
        }
    }
    override fun clear() {
        closed = true
        if (directory.canonicalPath.startsWith(File(context.cacheDir, "evidence").canonicalPath + File.separator))
            directory.deleteRecursively()
    }
}
