package com.example.mytv.ftp.utils

import android.util.Log
import com.example.mytv.ftp.config.FileSyncStatus
import com.example.mytv.ftp.config.FtpClientWrapper
import com.example.mytv.ftp.config.FtpFileInfo
import com.example.mytv.ftp.config.ProgressCallback
import com.example.mytv.ftp.utils.FtpSyncUtils.BatchProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

typealias BatchProgressCallback = (BatchProgress) -> Unit

/**
 * Utility class untuk FTP synchronization operations
 */
object FtpSyncUtils {
    private const val TAG = "FtpSyncUtils"

    data class SyncResult(
        val toDownload: List<FtpFileInfo>,      // Files yang perlu di-download
        val toUpload: List<File>,                // Files yang perlu di-upload
        val toDelete: List<String>,              // Remote files yang perlu di-delete
        val identical: List<FtpFileInfo>,        // Files yang sudah sama
        val conflicts: List<Pair<FtpFileInfo, File>> // Files yang conflict (both modified)
    )

    data class BatchProgress(
        val currentFile: String,
        val currentFileIndex: Int,
        val totalFiles: Int,
        val currentFileProgress: Long,
        val currentFileSize: Long,
        val overallProgress: Long,
        val overallTotal: Long
    )

    suspend fun listFilesRecursive(
        client: FtpClientWrapper,
        remotePath: String,
        recursive: Boolean = true
    ): List<FtpFileInfo> {
        val allFiles = mutableListOf<FtpFileInfo>()

        suspend fun addFilesFromPath(path: String) {
            withContext(Dispatchers.IO) {
                try {
                    val files =
                        runCatching { client.listFiles(path) }.getOrNull() ?: return@withContext

                    files.forEach { fileInfo ->
                        if (fileInfo.isFile) {
                            allFiles.add(fileInfo)
                        } else if (fileInfo.isDirectory && recursive) {
                            addFilesFromPath(fileInfo.path)
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error listing files in $path: ${e.message}")
                }
            }
        }

        addFilesFromPath(remotePath)
        return allFiles
    }

    fun getNewestLocalFile(
        directoryPath: String,
        extension: String? = null,
        recursive: Boolean = false
    ): File? {
        val directory = File(directoryPath)
        if (!directory.exists() || !directory.isDirectory) return null

        val files = if (recursive) {
            directory.walkTopDown().filter { it.isFile }
        } else {
            directory.listFiles()?.asSequence()?.filter { it.isFile } ?: emptySequence()
        }

        return files
            .filter { file ->
                extension == null || file.extension.equals(extension, ignoreCase = true)
            }
            .maxByOrNull { it.lastModified() }
    }

    fun getOldestLocalFile(
        directoryPath: String,
        extension: String? = null,
        recursive: Boolean = false
    ): File? {
        val directory = File(directoryPath)
        if (!directory.exists() || !directory.isDirectory) return null

        val files = if (recursive) {
            directory.walkTopDown().filter { it.isFile }
        } else {
            directory.listFiles()?.asSequence()?.filter { it.isFile } ?: emptySequence()
        }

        return files
            .filter { file ->
                extension == null || file.extension.equals(extension, ignoreCase = true)
            }
            .minByOrNull { it.lastModified() }
    }

    suspend fun getNewestRemoteFile(
        client: FtpClientWrapper,
        remotePath: String,
        extension: String? = null,
        recursive: Boolean = false
    ): FtpFileInfo? {
        val files = listFilesRecursive(client, remotePath, recursive)

        return files
            .filter { fileInfo ->
                extension == null || fileInfo.name.endsWith(".$extension", ignoreCase = true)
            }
            .maxByOrNull { it.lastModified }
    }

    fun filterByExtension(files: List<FtpFileInfo>, vararg extensions: String): List<FtpFileInfo> {
        return files.filter { file ->
            extensions.any { ext ->
                file.name.endsWith(".$ext", ignoreCase = true)
            }
        }
    }

    fun filterLocalFilesByExtension(files: List<File>, vararg extensions: String): List<File> {
        return files.filter { file ->
            extensions.any { ext ->
                file.extension.equals(ext, ignoreCase = true)
            }
        }
    }

    fun calculateTotalSize(files: List<FtpFileInfo>): Long {
        return files.sumOf { it.size }
    }

    fun calculateLocalTotalSize(files: List<File>): Long {
        return files.sumOf { it.length() }
    }

    fun getFilesModifiedAfter(files: List<FtpFileInfo>, timestamp: Long): List<FtpFileInfo> {
        return files.filter { it.lastModified > timestamp }
    }

    fun getLocalFilesModifiedAfter(files: List<File>, timestamp: Long): List<File> {
        return files.filter { it.lastModified() > timestamp }
    }

    fun getListLocalFiles(localPath: String): List<File> {
        val localDir = File(localPath)
        return localDir.listFiles()?.filter { it.isFile } ?: emptyList()
    }

    suspend fun compareDirectories(
        client: FtpClientWrapper,
        remotePath: String,
        localPath: String,
        syncMode: SyncMode = SyncMode.DOWNLOAD_ONLY
    ): SyncResult {
        val remoteFiles = listFilesRecursive(client, remotePath, recursive = false)
        val localDir = File(localPath)
        val localFiles = localDir.listFiles()?.filter { it.isFile } ?: emptyList()

        val toDownload = mutableListOf<FtpFileInfo>()
        val toUpload = mutableListOf<File>()
        val toDelete = mutableListOf<String>()
        val identical = mutableListOf<FtpFileInfo>()
        val conflicts = mutableListOf<Pair<FtpFileInfo, File>>()

        // Create map untuk quick lookup
        val remoteFileMap = remoteFiles.associateBy { it.name }
        val localFileMap = localFiles.associateBy { it.name }

        // Check remote files
        remoteFiles.forEach { remoteFile ->
            val localFile = localFileMap[remoteFile.name]

            if (localFile == null) {
                // File only exists remotely
                if (syncMode != SyncMode.UPLOAD_ONLY) {
                    toDownload.add(remoteFile)
                }
            } else {
                // File exists both places, compare
                val status = compareFiles(remoteFile, localFile)

                when (status) {
                    FileSyncStatus.IDENTICAL -> identical.add(remoteFile)
                    FileSyncStatus.REMOTE_NEWER -> {
                        if (syncMode != SyncMode.UPLOAD_ONLY) {
                            toDownload.add(remoteFile)
                        }
                    }

                    FileSyncStatus.LOCAL_NEWER -> {
                        if (syncMode != SyncMode.DOWNLOAD_ONLY) {
                            toUpload.add(localFile)
                        }
                    }

                    FileSyncStatus.SIZE_DIFFERENT -> {
                        // Conflict: different size, could be different content
                        if (syncMode == SyncMode.BIDIRECTIONAL) {
                            conflicts.add(Pair(remoteFile, localFile))
                        } else if (syncMode == SyncMode.DOWNLOAD_ONLY) {
                            toDownload.add(remoteFile)
                        } else {
                            toUpload.add(localFile)
                        }
                    }

                    else -> {}
                }
            }
        }

        // Check local-only files
        if (syncMode != SyncMode.DOWNLOAD_ONLY) {
            localFiles.forEach { localFile ->
                if (!remoteFileMap.containsKey(localFile.name)) {
                    toUpload.add(localFile)
                }
            }
        }

        return SyncResult(toDownload, toUpload, toDelete, identical, conflicts)
    }

    private fun compareFiles(remoteFile: FtpFileInfo, localFile: File): FileSyncStatus {
        if (localFile.length() != remoteFile.size) {
            return FileSyncStatus.SIZE_DIFFERENT
        }

        val localModified = localFile.lastModified()
        val remoteModified = remoteFile.lastModified

        return when {
            localModified == remoteModified -> FileSyncStatus.IDENTICAL
            localModified > remoteModified -> FileSyncStatus.LOCAL_NEWER
            else -> FileSyncStatus.REMOTE_NEWER
        }
    }


    suspend fun batchDownload(
        client: FtpClientWrapper,
        files: List<FtpFileInfo>,
        localDirectory: String,
        resumeIfExists: Boolean = false,
        progressCallback: BatchProgressCallback? = null
    ): BatchDownloadResult {
        val localDir = File(localDirectory)
        if (!localDir.exists()) {
            localDir.mkdirs()
        }

        val totalSize = calculateTotalSize(files)
        var overallProgress = 0L
        val successful = mutableListOf<String>()
        val failed = mutableListOf<Pair<String, String>>() // (filename, error)

        files.forEachIndexed { index, fileInfo ->
            try {
                val localPath = File(localDir, fileInfo.name).absolutePath

                progressCallback?.invoke(
                    BatchProgress(
                        currentFile = fileInfo.name,
                        currentFileIndex = index,
                        totalFiles = files.size,
                        currentFileProgress = 0,
                        currentFileSize = fileInfo.size,
                        overallProgress = overallProgress,
                        overallTotal = totalSize
                    )
                )

                client.downloadFile(
                    remotePath = fileInfo.path,
                    localPath = localPath,
                    resumeIfExists = resumeIfExists,
                    progressCallback = { transferred, total ->
                        progressCallback?.invoke(
                            BatchProgress(
                                currentFile = fileInfo.name,
                                currentFileIndex = index,
                                totalFiles = files.size,
                                currentFileProgress = transferred,
                                currentFileSize = total,
                                overallProgress = overallProgress + transferred,
                                overallTotal = totalSize
                            )
                        )
                    }
                )

                overallProgress += fileInfo.size
                successful.add(fileInfo.name)

                Log.d(TAG, "Downloaded: ${fileInfo.name}")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to download ${fileInfo.name}: ${e.message}")
                failed.add(Pair(fileInfo.name, e.message ?: "Unknown error"))
            }
        }

        return BatchDownloadResult(
            totalFiles = files.size,
            successful = successful,
            failed = failed,
            totalBytesDownloaded = overallProgress
        )
    }

    suspend fun batchUpload(
        client: FtpClientWrapper,
        files: List<File>,
        remoteDirectory: String,
        progressCallback: BatchProgressCallback? = null
    ): BatchUploadResult {
        val totalSize = calculateLocalTotalSize(files)
        var overallProgress = 0L
        val successful = mutableListOf<String>()
        val failed = mutableListOf<Pair<String, String>>()

        files.forEachIndexed { index, file ->
            try {
                val remotePath = if (remoteDirectory.endsWith("/")) {
                    "$remoteDirectory${file.name}"
                } else {
                    "$remoteDirectory/${file.name}"
                }

                progressCallback?.invoke(
                    BatchProgress(
                        currentFile = file.name,
                        currentFileIndex = index,
                        totalFiles = files.size,
                        currentFileProgress = 0,
                        currentFileSize = file.length(),
                        overallProgress = overallProgress,
                        overallTotal = totalSize
                    )
                )

                client.uploadFile(
                    localPath = file.absolutePath,
                    remotePath = remotePath,
                    progressCallback = { transferred, total ->
                        progressCallback?.invoke(
                            BatchProgress(
                                currentFile = file.name,
                                currentFileIndex = index,
                                totalFiles = files.size,
                                currentFileProgress = transferred,
                                currentFileSize = total,
                                overallProgress = overallProgress + transferred,
                                overallTotal = totalSize
                            )
                        )
                    }
                )

                overallProgress += file.length()
                successful.add(file.name)

                Log.d(TAG, "Uploaded: ${file.name}")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to upload ${file.name}: ${e.message}")
                failed.add(Pair(file.name, e.message ?: "Unknown error"))
            }
        }

        return BatchUploadResult(
            totalFiles = files.size,
            successful = successful,
            failed = failed,
            totalBytesUploaded = overallProgress
        )
    }

    fun cleanupOldFiles(
        directoryPath: String,
        keepCount: Int,
        extension: String? = null
    ): List<String> {
        val directory = File(directoryPath)
        if (!directory.exists() || !directory.isDirectory) return emptyList()

        val files = directory.listFiles()
            ?.filter { it.isFile }
            ?.filter { file ->
                extension == null || file.extension.equals(extension, ignoreCase = true)
            }
            ?.sortedByDescending { it.lastModified() }
            ?: return emptyList()

        val toDelete = files.drop(keepCount)
        val deleted = mutableListOf<String>()

        toDelete.forEach { file ->
            try {
                if (file.delete()) {
                    deleted.add(file.name)
                    Log.d(TAG, "Deleted old file: ${file.name}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to delete ${file.name}: ${e.message}")
            }
        }

        return deleted
    }

    fun getLocalFilesByPattern(
        directoryPath: String,
        pattern: Regex,
        recursive: Boolean = false
    ): List<File> {
        val directory = File(directoryPath)
        if (!directory.exists() || !directory.isDirectory) return emptyList()

        val files = if (recursive) {
            directory.walkTopDown().filter { it.isFile }
        } else {
            directory.listFiles()?.asSequence()?.filter { it.isFile } ?: emptySequence()
        }

        return files.filter { pattern.matches(it.name) }.toList()
    }

    fun formatFileSize(bytes: Long): String {
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0

        return when {
            gb >= 1 -> String.format(Locale.US, "%.2f GB", gb)
            mb >= 1 -> String.format(Locale.US, "%.2f MB", mb)
            kb >= 1 -> String.format(Locale.US, "%.2f KB", kb)
            else -> "$bytes B"
        }
    }

    fun formatTimestamp(timestamp: Long, pattern: String = "yyyy-MM-dd HH:mm:ss"): String {
        val sdf = SimpleDateFormat(pattern, Locale.US)
        return sdf.format(Date(timestamp))
    }

    fun getExpiringFiles(files: List<File>, daysUntilExpiry: Int): List<File> {
        val expiryTime = System.currentTimeMillis() - (daysUntilExpiry * 24 * 60 * 60 * 1000L)
        return files.filter { it.lastModified() < expiryTime }
    }

    enum class SyncMode {
        DOWNLOAD_ONLY,
        UPLOAD_ONLY,
        BIDIRECTIONAL
    }

    data class BatchDownloadResult(
        val totalFiles: Int,
        val successful: List<String>,
        val failed: List<Pair<String, String>>,
        val totalBytesDownloaded: Long
    ) {
        val successCount: Int get() = successful.size
        val failedCount: Int get() = failed.size
        val successRate: Float get() = if (totalFiles > 0) successCount.toFloat() / totalFiles else 0f
    }

    data class BatchUploadResult(
        val totalFiles: Int,
        val successful: List<String>,
        val failed: List<Pair<String, String>>,
        val totalBytesUploaded: Long
    ) {
        val successCount: Int get() = successful.size
        val failedCount: Int get() = failed.size
        val successRate: Float get() = if (totalFiles > 0) successCount.toFloat() / totalFiles else 0f
    }
}
