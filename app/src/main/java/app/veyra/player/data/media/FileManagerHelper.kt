package app.veyra.player.data.media

import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.FileProvider
import app.veyra.player.data.db.PlaybackDao
import app.veyra.player.data.db.RecycleBinDao
import app.veyra.player.data.db.RecycleBinEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Safe File Manager & Recycle Bin engine:
 * - Rename file or folder (syncing with MediaStore)
 * - Share via Android FileProvider Intent.ACTION_SEND
 * - Soft-delete into app-managed `.bitstream_trash` with Room metadata
 * - Restore or permanently delete / empty Recycle Bin
 */
class FileManagerHelper(
    private val context: Context,
    private val recycleBinDao: RecycleBinDao,
    private val playbackDao: PlaybackDao,
) {
    private val trashDir: File
        get() {
            val base = context.getExternalFilesDir(null) ?: context.filesDir
            return File(base, ".bitstream_trash").apply { mkdirs() }
        }

    suspend fun renameFile(filePath: String, newBaseName: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = newBaseName.trim()
            require(trimmed.isNotBlank()) { "Name cannot be empty" }
            val src = File(filePath)
            require(src.exists()) { "File not found on storage" }
            val ext = src.extension
            val targetName = if (ext.isNotBlank() && !trimmed.endsWith(".$ext", ignoreCase = true)) {
                "$trimmed.$ext"
            } else {
                trimmed
            }
            val dest = File(src.parentFile, targetName)
            check(!dest.exists()) { "A file named \"$targetName\" already exists" }
            check(src.renameTo(dest)) { "Rename failed (grant All Files Access on Android 11+ if needed)" }
            rescanPaths(src.absolutePath, dest.absolutePath)
            dest
        }
    }

    suspend fun renameFolder(folderPath: String, newFolderName: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = newFolderName.trim()
            require(trimmed.isNotBlank()) { "Folder name cannot be empty" }
            val src = File(folderPath)
            require(src.exists() && src.isDirectory) { "Folder not found" }
            val dest = File(src.parentFile, trimmed)
            check(!dest.exists()) { "Folder \"$trimmed\" already exists" }
            check(src.renameTo(dest)) { "Folder rename failed (grant All Files Access if needed)" }
            rescanPaths(src.absolutePath, dest.absolutePath)
            dest
        }
    }

    fun shareFile(uriString: String, filePath: String, mimeType: String) {
        shareMultipleFiles(listOf(Triple(uriString, filePath, mimeType)))
    }

    fun shareMultipleFiles(items: List<Triple<String, String, String>>) {
        if (items.isEmpty()) return
        val uris = ArrayList<Uri>(items.size)
        val mimeTypes = mutableSetOf<String>()
        for ((uriString, filePath, mimeType) in items) {
            val resolved: Uri = runCatching {
                val file = if (filePath.isNotBlank()) File(filePath) else null
                if (file != null && file.exists()) {
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                } else {
                    Uri.parse(uriString)
                }
            }.getOrElse { Uri.parse(uriString) }
            uris.add(resolved)
            mimeTypes.add(mimeType.ifBlank { "*/*" }.substringBefore('/'))
        }

        val combinedType = when {
            mimeTypes.size == 1 && mimeTypes.first() == "video" -> "video/*"
            mimeTypes.size == 1 && mimeTypes.first() == "audio" -> "audio/*"
            else -> "*/*"
        }

        val sendIntent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = items.first().third.ifBlank { combinedType }
                putExtra(Intent.EXTRA_STREAM, uris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = combinedType
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        val chooser = Intent.createChooser(sendIntent, if (uris.size == 1) "Share via" else "Share ${uris.size} items").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    suspend fun moveToRecycleBin(
        uriString: String,
        filePath: String,
        displayName: String,
        mimeType: String,
    ): Result<RecycleBinEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(filePath)
            require(src.exists() && src.isFile) { "File not accessible on storage" }
            val safeName = "${UUID.randomUUID().toString().take(8)}_${src.name}"
            val dest = File(trashDir, safeName)
            val size = src.length()

            val moved = src.renameTo(dest) || run {
                src.inputStream().use { inp -> dest.outputStream().use { out -> inp.copyTo(out) } }
                if (dest.length() == size && src.delete()) true else {
                    dest.delete()
                    false
                }
            }
            check(moved) { "Could not move file to Recycle Bin (grant All Files Access on Android 11+)" }

            removeFromMediaStore(src.absolutePath)
            playbackDao.deleteByUri(uriString)

            val entity = RecycleBinEntity(
                originalPath = src.absolutePath,
                trashPath = dest.absolutePath,
                displayName = displayName.ifBlank { src.name },
                mimeType = mimeType.ifBlank { "*/*" },
                sizeBytes = size,
                deletedAt = System.currentTimeMillis(),
            )
            recycleBinDao.insert(entity)
            entity
        }
    }

    suspend fun moveMultipleToRecycleBin(
        items: List<Pair<Triple<String, String, String>, String>>, // ((uri, filePath, displayName), mimeType)
    ): Pair<Int, Int> = withContext(Dispatchers.IO) {
        var success = 0
        var failed = 0
        for ((meta, mime) in items) {
            val res = moveToRecycleBin(meta.first, meta.second, meta.third, mime)
            if (res.isSuccess) success++ else failed++
        }
        success to failed
    }

    suspend fun cleanupEmptyFolder(folderPath: String) = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(folderPath)
            if (dir.exists() && dir.isDirectory && dir.listFiles().isNullOrEmpty()) {
                dir.delete()
                rescanPaths(dir.absolutePath)
            }
        }
    }

    suspend fun restoreFromRecycleBin(entry: RecycleBinEntity): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val trashed = File(entry.trashPath)
            require(trashed.exists()) { "Trashed file is missing" }
            val original = File(entry.originalPath)
            original.parentFile?.mkdirs()
            val target = if (!original.exists()) {
                original
            } else {
                File(original.parentFile, "restored_${System.currentTimeMillis()}_${original.name}")
            }

            val moved = trashed.renameTo(target) || run {
                trashed.inputStream().use { inp -> target.outputStream().use { out -> inp.copyTo(out) } }
                if (target.length() == trashed.length() && trashed.delete()) true else false
            }
            check(moved) { "Could not restore file to original folder" }

            recycleBinDao.deleteById(entry.id)
            rescanPaths(target.absolutePath)
            target
        }
    }

    suspend fun deletePermanently(entry: RecycleBinEntity) = withContext(Dispatchers.IO) {
        runCatching { File(entry.trashPath).delete() }
        recycleBinDao.deleteById(entry.id)
    }

    suspend fun emptyRecycleBin() = withContext(Dispatchers.IO) {
        runCatching { trashDir.listFiles()?.forEach { it.delete() } }
        recycleBinDao.clearAll()
    }

    private fun removeFromMediaStore(path: String) {
        runCatching {
            context.contentResolver.delete(
                MediaStore.Files.getContentUri("external"),
                "${MediaStore.MediaColumns.DATA} = ?",
                arrayOf(path),
            )
        }
    }

    private fun rescanPaths(vararg paths: String) {
        runCatching {
            MediaScannerConnection.scanFile(context, paths, null, null)
        }
    }

    companion object {
        fun hasAllFilesAccess(): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()

        fun openAllFilesAccessSettings(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
            val primary = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val fallback = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(primary) }
                .onFailure { runCatching { context.startActivity(fallback) } }
        }
    }
}
