package com.sayanthrock.githubrock.core.util

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import java.io.File

/**
 * Exports completed files (such as verified APKs) into the user's public
 * Download/GitHubRock folder via Android's scoped MediaStore API (API 29+).
 */
object PublicDownloadExporter {
    const val SUBFOLDER = "GitHubRock"

    fun exportToDownloads(
        context: Context,
        sourceFile: File,
        displayName: String = sourceFile.name
    ): Result<Uri> = runCatching {
        require(sourceFile.isFile && sourceFile.length() > 0L) {
            "The downloaded file is no longer available."
        }
        val cleanName = safePublicDisplayName(displayName)
        val mime = mimeTypeForFileName(cleanName)
        val resolver = context.applicationContext.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, cleanName)
            put(MediaStore.Downloads.MIME_TYPE, mime)
            put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$SUBFOLDER")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("Could not create entry in Download folder.")
        try {
            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            } ?: error("Could not open Download output stream.")
            val completed = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
            resolver.update(uri, completed, null, null)
            uri
        } catch (error: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw error
        }
    }

    /** Exports into a user-chosen folder picked with the system folder picker (SAF). */
    fun exportToTreeFolder(
        context: Context,
        treeUri: Uri,
        sourceFile: File,
        displayName: String = sourceFile.name
    ): Result<Uri> = runCatching {
        require(sourceFile.isFile && sourceFile.length() > 0L) {
            "The downloaded file is no longer available."
        }
        val cleanName = safePublicDisplayName(displayName)
        val resolver = context.applicationContext.contentResolver
        val documentId = DocumentsContract.getTreeDocumentId(treeUri)
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)
        val uri = DocumentsContract.createDocument(
            resolver, parentUri, mimeTypeForFileName(cleanName), cleanName
        ) ?: error("Could not create file in the chosen folder.")
        try {
            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            } ?: error("Could not open output stream in the chosen folder.")
            uri
        } catch (error: Throwable) {
            runCatching { DocumentsContract.deleteDocument(resolver, uri) }
            throw error
        }
    }

    internal fun safePublicDisplayName(raw: String): String =
        raw.trim().replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "download.bin" }

    internal fun mimeTypeForFileName(fileName: String): String = when {
        fileName.endsWith(".apk", ignoreCase = true) -> "application/vnd.android.package-archive"
        fileName.endsWith(".zip", ignoreCase = true) -> "application/zip"
        fileName.endsWith(".pdf", ignoreCase = true) -> "application/pdf"
        else -> "application/octet-stream"
    }
}
