package com.mokidown.novelaiv5.data

import android.content.ContentValues
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.annotation.RequiresApi
import androidx.documentfile.provider.DocumentFile
import com.mokidown.novelaiv5.model.Naiv5Image
import com.mokidown.novelaiv5.model.safeFileName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

internal class ImageDownloads(private val context: Context) {
    private val resolver = context.contentResolver
    private val mimeTypes = MimeTypeMap.getSingleton()

    suspend fun save(
        images: List<Naiv5Image>,
        folderUri: Uri?,
        localFile: (Naiv5Image) -> File?,
    ): Int {
        val folder = folderUri?.let {
            DocumentFile.fromTreeUri(context, it) ?: throw IOException("Cannot open the download folder")
        }
        if (folder == null && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            throw IOException("A download folder is required")
        }

        var saved = 0
        for (image in images) {
            currentCoroutineContext().ensureActive()
            try {
                val file = localFile(image)
                if (file != null) saveLocal(file, folder) else saveRemote(image.sourceRef, folder)
                saved++
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                android.util.Log.w("MokiNaiv", "Could not save an image: ${error.javaClass.simpleName}")
            }
        }
        return saved
    }

    private fun saveLocal(file: File, folder: DocumentFile?) {
        val extension = file.extension.lowercase(Locale.ROOT)
        val mime = imageMime(extension) ?: BitmapFactory.Options().apply {
            inJustDecodeBounds = true
            BitmapFactory.decodeFile(file.path, this)
        }.outMimeType ?: throw IOException("Unrecognized local image")
        val name = imageName(file.nameWithoutExtension, extension, mime)
        file.inputStream().buffered().use { saveFile(name, mime, it, folder) }
    }

    private fun saveRemote(reference: String, folder: DocumentFile?) {
        val url = URL(reference)
        if (url.protocol !in setOf("http", "https")) throw IOException("No downloadable image source")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 20_000
        }
        try {
            if (connection.responseCode !in 200..299) throw IOException("Image request failed")
            val fileName = Uri.parse(connection.url.toString()).lastPathSegment.orEmpty()
            val extension = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            val declaredType = connection.contentType.orEmpty().substringBefore(';').trim().lowercase(Locale.ROOT)
            val mime = when {
                declaredType.startsWith("image/") -> declaredType
                declaredType.isEmpty() || declaredType == "application/octet-stream" -> imageMime(extension)
                else -> null
            } ?: throw IOException("The response is not an image")
            val name = imageName(fileName.substringBeforeLast('.').ifBlank { "图片" }, extension, mime)
            connection.inputStream.buffered().use { saveFile(name, mime, it, folder) }
        } finally {
            connection.disconnect()
        }
    }

    private fun imageMime(extension: String): String? =
        mimeTypes.getMimeTypeFromExtension(extension)?.takeIf { it.startsWith("image/") }

    private fun imageName(stem: String, extension: String, mime: String): String {
        val suffix = extension.takeIf { imageMime(it) == mime }
            ?: mimeTypes.getExtensionFromMimeType(mime)
            ?: throw IOException("Unrecognized image format")
        return "${safeFileName(stem)}.$suffix"
    }

    private fun saveFile(name: String, mime: String, input: InputStream, folder: DocumentFile?) {
        val document = if (folder != null) {
            folder.createFile(mime, name) ?: throw IOException("Cannot create the image file")
        } else {
            null
        }
        val destination = document?.uri ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            createDownload(name, mime)
        } else {
            throw IOException("A download folder is required")
        }
        try {
            val output = resolver.openOutputStream(destination, "w") ?: throw IOException("Cannot write the image")
            output.use { if (input.copyTo(it) == 0L) throw IOException("Empty image") }
            if (document == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val published = resolver.update(destination, ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }, null, null)
                if (published == 0) throw IOException("Cannot publish the image")
            }
        } catch (error: Exception) {
            runCatching {
                if (document != null) document.delete() else resolver.delete(destination, null, null)
            }
            throw error
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun createDownload(name: String, mime: String): Uri =
        resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/MokiNaiv/")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }) ?: throw IOException("Cannot create a file in Downloads")
}
