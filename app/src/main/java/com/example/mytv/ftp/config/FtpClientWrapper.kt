package com.example.mytv.ftp.config

import org.apache.commons.net.ftp.FTPFile

data class FtpFileInfo(
    val name: String,
    val path: String,
    val size: Long,
    val lastModified: Long, // timestamp in milliseconds
    val isDirectory: Boolean,
    val isFile: Boolean,
    val permissions: String? = null,
    val rawListing: String? = null
)

typealias ProgressCallback = (transferred: Long, total: Long) -> Unit

interface FtpClientWrapper {
    class AuthException(message: String) : Exception(message)
    class ConnectionException(message: String) : Exception(message)
    class NotFoundException(message: String) : Exception(message)
    class TransferException(message: String) : Exception(message)

    suspend fun connect()
    suspend fun disconnect()

    suspend fun listDirectory(): List<FTPFile>
    suspend fun listFiles(remotePath: String): List<FtpFileInfo>
    suspend fun fileExists(remotePath: String): Boolean
    suspend fun getFileInfo(remotePath: String): FtpFileInfo?
    suspend fun getFileSize(remotePath: String): Long?
    suspend fun getLastModified(remotePath: String): Long?

    // Download operations
    suspend fun downloadFile(
        remotePath: String,
        localPath: String,
        progressCallback: ProgressCallback? = null,
        resumeIfExists: Boolean = false
    )

    suspend fun uploadFile(
        localPath: String,
        remotePath: String,
        progressCallback: ProgressCallback? = null
    )

    suspend fun deleteFile(remotePath: String): Boolean
    suspend fun renameFile(fromPath: String, toPath: String): Boolean
    suspend fun createDirectory(remotePath: String): Boolean
    suspend fun deleteDirectory(remotePath: String): Boolean
    suspend fun compareFile(remotePath: String, localPath: String): FileSyncStatus
}

enum class FileSyncStatus {
    IDENTICAL,
    REMOTE_NEWER,
    LOCAL_NEWER,
    SIZE_DIFFERENT,
    REMOTE_ONLY,
    LOCAL_ONLY
}