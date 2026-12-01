package com.kaan.melo.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import com.kaan.melo.data.local.DownloadedTrack
import com.kaan.melo.data.local.MeloDatabase
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LocalImportSummary(val imported: Int, val skipped: Int, val failed: Int)

object LocalAudioImporter {
    suspend fun import(context: Context, database: MeloDatabase, uris: List<Uri>): LocalImportSummary =
        withContext(Dispatchers.IO) {
            var imported = 0
            var skipped = 0
            var failed = 0
            val resolver = context.contentResolver
            val dao = database.downloadedTrackDao()

            uris.forEach { uri ->
                runCatching {
                    if (dao.findIdBySourceUrl(uri.toString()) != null) {
                        skipped++
                        return@forEach
                    }

                    val displayName = resolver.query(
                        uri,
                        arrayOf(OpenableColumns.DISPLAY_NAME),
                        null,
                        null,
                        null
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    } ?: uri.lastPathSegment ?: "Durka audio"

                    val retriever = MediaMetadataRetriever()
                    val metadata = try {
                        retriever.setDataSource(context, uri)
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE) to
                            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    } catch (_: Exception) {
                        null to null
                    } finally {
                        runCatching { retriever.release() }
                    }

                    val title = metadata.first?.takeIf(String::isNotBlank)
                        ?: displayName.substringBeforeLast('.', displayName)
                    val artist = metadata.second?.takeIf(String::isNotBlank)
                    val mimeType = resolver.getType(uri) ?: "audio/*"
                    val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
                        ?: displayName.substringAfterLast('.', "mp3").takeIf { it.length in 2..5 }
                        ?: "mp3"
                    val safeName = displayName.substringBeforeLast('.', displayName)
                        .replace(Regex("[^A-Za-z0-9._-]"), "_")
                        .take(72)
                        .ifBlank { "durka-track" }
                    val directory = File(
                        context.getExternalFilesDir(Environment.DIRECTORY_MUSIC),
                        "Imported"
                    ).apply { mkdirs() }
                    val target = File(directory, "${safeName}_${System.currentTimeMillis()}.${extension}")
                    val input = resolver.openInputStream(uri) ?: error("Dosya okunamadı")
                    input.use { source -> target.outputStream().use { destination -> source.copyTo(destination) } }
                    if (target.length() > 512L * 1024L * 1024L) {
                        target.delete()
                        error("Dosya boyutu 512 MB sınırını aşıyor")
                    }

                    runCatching {
                        dao.insert(
                            DownloadedTrack(
                                title = title,
                                artist = artist,
                                sourceUrl = uri.toString(),
                                localPath = target.absolutePath,
                                mimeType = mimeType
                            )
                        )
                    }.onFailure {
                        target.delete()
                        throw it
                    }
                    imported++
                }.onFailure { failed++ }
            }
            LocalImportSummary(imported, skipped, failed)
        }
}
