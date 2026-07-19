package com.pulse.haptics.data.library

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.pulse.haptics.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest

/**
 * Scans a Storage Access Framework folder tree the user picked for audio
 * files and reads basic metadata. No MediaStore dependency, so it works on
 * any folder the user grants access to, not just the shared Music collection.
 */
class MusicLibraryRepository(private val context: Context) {

    private val supportedExtensions = setOf("mp3", "flac", "wav", "m4a", "aac", "ogg", "opus")

    fun takePersistablePermission(treeUri: Uri) {
        context.contentResolver.takePersistableUriPermission(
            treeUri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION,
        )
    }

    suspend fun scan(treeUri: Uri): List<Song> = withContext(Dispatchers.IO) {
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext emptyList()
        val songs = mutableListOf<Song>()
        walk(root, songs)
        songs.sortedBy { it.title.lowercase() }
    }

    private fun walk(dir: DocumentFile, out: MutableList<Song>) {
        for (child in dir.listFiles()) {
            when {
                child.isDirectory -> walk(child, out)
                child.isFile && isAudio(child) -> out.add(toSong(child))
            }
        }
    }

    private fun isAudio(file: DocumentFile): Boolean {
        val name = file.name ?: return false
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in supportedExtensions
    }

    private fun toSong(file: DocumentFile): Song {
        val uri = file.uri
        var title = file.name.orEmpty().substringBeforeLast('.')
        var artist = "Unknown artist"
        var durationMs = 0L

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.let { title = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.let { artist = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.let { durationMs = it }
        } catch (_: Exception) {
            // Fall back to filename-derived metadata; some malformed files just won't tag.
        } finally {
            retriever.release()
        }

        return Song(
            id = stableId(uri),
            uri = uri.toString(),
            title = title,
            artist = artist,
            durationMs = durationMs,
            sizeBytes = file.length(),
            lastModified = file.lastModified(),
        )
    }

    private fun stableId(uri: Uri): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(uri.toString().toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }
}
