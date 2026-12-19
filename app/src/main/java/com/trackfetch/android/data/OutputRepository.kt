package com.trackfetch.android.data

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Moves finished audio from the app's staging directory into
 * `Music/TrackFetch` through MediaStore (API 29+) or the public Music folder
 * plus MediaScanner (API 26-28), or into a user-picked SAF tree.
 *
 * No `MANAGE_EXTERNAL_STORAGE` is requested anywhere.
 */
class OutputRepository(private val context: Context) {

    data class Imported(val file: File, val ok: Boolean, val error: String?)

    sealed interface Target {
        data object Music : Target
        data class Tree(val uri: Uri) : Target
    }

    fun target(treeUri: String?): Target =
        if (treeUri != null) Target.Tree(Uri.parse(treeUri)) else Target.Music

    suspend fun importAll(staging: File, target: Target): List<Imported> = withContext(Dispatchers.IO) {
        val files = staging.listFiles()
            ?.filter { it.isFile && it.extension.lowercase() in AUDIO_EXTENSIONS }
            ?.filter { it.length() > 0 }
            .orEmpty()
        files.map { importFile(it, target) }
    }

    private fun importFile(file: File, target: Target): Imported {
        return try {
            when (target) {
                Target.Music -> importToMediaStore(file)
                is Target.Tree -> importToTree(file, target.uri)
            }
            file.delete()
            Imported(file, true, null)
        } catch (t: Throwable) {
            Imported(file, false, t.message ?: t.javaClass.simpleName)
        }
    }

    private fun importToMediaStore(file: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, file.name)
                put(MediaStore.Audio.Media.MIME_TYPE, mimeType(file))
                put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/$ALBUM_DIR")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val uri = resolver.insert(collection, values)
                ?: throw IllegalStateException("MediaStore refused ${file.name}")
            try {
                resolver.openOutputStream(uri)?.use { output ->
                    file.inputStream().use { input -> input.copyTo(output) }
                } ?: throw IllegalStateException("Cannot open MediaStore stream for ${file.name}")
                val done = ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
            } catch (t: Throwable) {
                resolver.delete(uri, null, null)
                throw t
            }
            return
        }

        if (ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            throw SecurityException("Storage permission is required to save audio on Android 8-9")
        }

        @Suppress("DEPRECATION")
        val musicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
        val targetDir = File(musicDir, ALBUM_DIR)
        if (!targetDir.isDirectory && !targetDir.mkdirs()) {
            throw IllegalStateException("Cannot create ${targetDir.absolutePath}")
        }
        val destination = uniqueFile(targetDir, file.name)
        file.copyTo(destination, overwrite = false)
        MediaScannerConnection.scanFile(context, arrayOf(destination.absolutePath), arrayOf(mimeType(file)), null)
    }

    private fun importToTree(file: File, treeUri: Uri) {
        val tree = DocumentFile.fromTreeUri(context, treeUri)
            ?: throw IllegalStateException("Selected folder is no longer available")
        if (!tree.canWrite()) throw SecurityException("Selected folder is not writable")

        var name = file.name
        var counter = 1
        while (tree.findFile(name) != null) {
            name = withSuffix(file.name, counter++)
        }
        val document = tree.createFile(mimeType(file), name)
            ?: throw IllegalStateException("Cannot create $name in the selected folder")
        try {
            context.contentResolver.openOutputStream(document.uri)?.use { output ->
                file.inputStream().use { input -> input.copyTo(output) }
            } ?: throw IllegalStateException("Cannot open output stream for $name")
        } catch (t: Throwable) {
            document.delete()
            throw t
        }
    }

    private fun mimeType(file: File): String = when (file.extension.lowercase()) {
        "mp3" -> "audio/mpeg"
        "m4a" -> "audio/mp4"
        "opus" -> "audio/opus"
        "ogg" -> "audio/ogg"
        "flac" -> "audio/flac"
        else -> "audio/*"
    }

    private fun uniqueFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        var counter = 1
        while (candidate.exists()) {
            candidate = File(dir, withSuffix(name, counter++))
        }
        return candidate
    }

    private fun withSuffix(name: String, counter: Int): String {
        val dot = name.lastIndexOf('.')
        return if (dot <= 0) "$name ($counter)"
        else name.substring(0, dot) + " ($counter)" + name.substring(dot)
    }

    private companion object {
        const val ALBUM_DIR = "TrackFetch"
        val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "opus", "ogg", "flac")
    }
}
