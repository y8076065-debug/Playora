package com.example.data.local

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Safely manages user-selected local images inside app-private storage (filesDir/playora_media).
 * Never requires broad storage permissions; copies Photo Picker URIs locally so covers/attachments
 * remain readable offline and across backups.
 */
object LocalAttachmentStorage {

    private const val MEDIA_DIR = "playora_media"
    private const val MAX_FILE_BYTES = 15L * 1024L * 1024L // 15 MB safety guard

    fun mediaRootDir(context: Context): File =
        File(context.filesDir, MEDIA_DIR).apply { mkdirs() }

    fun copyPickedImageToAppStorage(
        context: Context,
        sourceUri: Uri,
        subfolder: String
    ): Result<String> = runCatching {
        val safeSub = subfolder.filter { it.isLetterOrDigit() || it == '_' }.ifEmpty { "general" }
        val targetDir = File(mediaRootDir(context), safeSub).apply { mkdirs() }
        val mime = context.contentResolver.getType(sourceUri) ?: "image/jpeg"
        val ext = when {
            mime.contains("png") -> "png"
            mime.contains("webp") -> "webp"
            else -> "jpg"
        }
        val destFile = File(targetDir, "${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.$ext")

        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            FileOutputStream(destFile).use { output ->
                val buffer = ByteArray(8192)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_FILE_BYTES) {
                        destFile.delete()
                        throw IllegalArgumentException("Selected image exceeds the 15 MB local storage limit.")
                    }
                    output.write(buffer, 0, read)
                }
            }
        } ?: error("Unable to open selected image.")

        destFile.canonicalPath
    }

    /**
     * Validates that a stored attachment path resolves inside Playora's app-private media directory.
     * Prevents path traversal on backup restore.
     */
    fun isSafeAppControlledPath(context: Context, path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        return runCatching {
            val rootCanonical = mediaRootDir(context).canonicalPath
            val fileCanonical = File(path).canonicalPath
            fileCanonical.startsWith(rootCanonical) && File(fileCanonical).exists()
        }.getOrDefault(false)
    }

    fun cleanupUnreferencedFiles(
        context: Context,
        referencedPaths: Set<String>
    ): Int {
        val root = mediaRootDir(context)
        if (!root.exists()) return 0
        var removed = 0
        root.walkTopDown()
            .filter { it.isFile }
            .forEach { file ->
                val canonical = runCatching { file.canonicalPath }.getOrNull() ?: return@forEach
                if (canonical !in referencedPaths) {
                    if (file.delete()) removed++
                }
            }
        return removed
    }
}
