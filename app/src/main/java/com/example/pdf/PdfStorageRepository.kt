package com.example.pdf

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class LoadedPdfDocument(
    val fileName: String,
    val bytes: ByteArray
)

class PdfStorageRepository(private val context: Context) {

    private val prefs by lazy {
        context.getSharedPreferences("clinic_pdf_prefs", Context.MODE_PRIVATE)
    }

    fun loadSavedConfig(): PdfPatchConfig = PdfPatchConfig(
        centerName = prefs.getString(KEY_CENTER_NAME, PdfPatchConfig.DEFAULT_CENTER_NAME)
            ?: PdfPatchConfig.DEFAULT_CENTER_NAME,
        address = prefs.getString(KEY_ADDRESS, PdfPatchConfig.DEFAULT_ADDRESS)
            ?: PdfPatchConfig.DEFAULT_ADDRESS,
        autoApplyOnUpload = prefs.getBoolean(KEY_AUTO_APPLY, true),
        fontSize = prefs.getFloat(KEY_FONT_SIZE, 7.0f),
        yOffsetPt = prefs.getFloat(KEY_Y_OFFSET, 0.0f)
    )

    fun saveConfig(config: PdfPatchConfig) {
        prefs.edit()
            .putString(KEY_CENTER_NAME, config.centerName)
            .putString(KEY_ADDRESS, config.address)
            .putBoolean(KEY_AUTO_APPLY, config.autoApplyOnUpload)
            .putFloat(KEY_FONT_SIZE, config.fontSize)
            .putFloat(KEY_Y_OFFSET, config.yOffsetPt)
            .apply()
    }

    suspend fun loadSamplePdf(): LoadedPdfDocument = withContext(Dispatchers.IO) {
        val bytes = context.assets.open("sample_prescription.pdf").use { it.readBytes() }
        LoadedPdfDocument(
            fileName = "prescription_sample.pdf",
            bytes = bytes
        )
    }

    suspend fun readPdfFromUri(uri: Uri): LoadedPdfDocument = withContext(Dispatchers.IO) {
        val fileName = resolveFileName(uri) ?: "uploaded_prescription.pdf"
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Could not read selected PDF file.")
        LoadedPdfDocument(fileName = fileName, bytes = bytes)
    }

    suspend fun savePdfToUri(uri: Uri, pdfBytes: ByteArray): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(pdfBytes)
                out.flush()
            } ?: error("Could not open destination for saving PDF.")
        }
    }

    suspend fun sharePdf(pdfBytes: ByteArray, fileName: String): Intent = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val safeName = fileName.replace(Regex("""[^a-zA-Z0-9._-]"""), "_")
        val file = File(dir, safeName)
        file.writeBytes(pdfBytes)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, safeName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun saveAssetToUri(assetPath: String, destUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = context.assets.open(assetPath).use { it.readBytes() }
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: error("Could not save file.")
        }
    }

    suspend fun shareAssetFile(assetPath: String, shareName: String, mimeType: String): Intent =
        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "shared").apply { mkdirs() }
            val file = File(dir, shareName)
            context.assets.open(assetPath).use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, shareName)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

    private fun resolveFileName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }

    companion object {
        private const val KEY_CENTER_NAME = "center_name"
        private const val KEY_ADDRESS = "address"
        private const val KEY_AUTO_APPLY = "auto_apply"
        private const val KEY_FONT_SIZE = "font_size"
        private const val KEY_Y_OFFSET = "y_offset"
    }
}
