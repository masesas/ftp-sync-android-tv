package com.example.mytv.ftp.infrastructure

import android.util.Log
import com.example.mytv.ftp.config.FileSyncStatus
import com.example.mytv.ftp.config.FtpClientWrapper
import com.example.mytv.ftp.config.FtpConfigStorage
import com.example.mytv.ftp.config.FtpFileInfo
import com.example.mytv.ftp.config.ProgressCallback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.net.ftp.FTP
import org.apache.commons.net.ftp.FTPClient
import org.apache.commons.net.ftp.FTPFile
import org.apache.commons.net.ftp.FTPReply
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException

class FtpClientWrapperImpl(
    private val ftpConfigStorage: FtpConfigStorage
) : FtpClientWrapper {
    private var _client: FTPClient? = null

    private val client: FTPClient
        get() = _client ?: throw FtpClientWrapper.ConnectionException("Not connected to FTP server")

    companion object {
        private const val TAG = "FtpClientWrapper"
        private const val BUFFER_SIZE = 65536
    }


    override suspend fun connect() {
        val config = ftpConfigStorage.getConfig().value
            ?: throw FtpClientWrapper.ConnectionException("FTP configuration not found.")

        Log.d(TAG, "Attempting to connect to ${config.serverUrl}...")

        var port = 21
        var parseServerUrl = config.serverUrl
        if (config.serverUrl.contains(":")) {
            port = config.serverUrl.substring(config.serverUrl.lastIndexOf(":") + 1).toInt()
            parseServerUrl = config.serverUrl.take(config.serverUrl.lastIndexOf(":"))
        }

        _client = FTPClient().apply {
            //connectTimeout = 30000
            //defaultTimeout = 300000
            //dataTimeout = Duration.ofMinutes(60)
            //bufferSize = BUFFER_SIZE
            //controlEncoding = "UTF-8"
        }

        try {
            client.connect(parseServerUrl, port)

            val replyCode = client.replyCode
            if (!FTPReply.isPositiveCompletion(replyCode)) {
                client.disconnect()
                throw FtpClientWrapper.ConnectionException("FTP server refused connection. Reply code: $replyCode")
            }

            if (!client.login(config.username, config.password)) {
                throw FtpClientWrapper.AuthException("Invalid credentials.")
            }

            client.setFileType(FTP.BINARY_FILE_TYPE)
            client.enterLocalPassiveMode()

            Log.d(TAG, "Connection successful. Server: ${client.systemType}")
        } catch (e: IOException) {
            Log.e(TAG, "Connection failed: ${e.message}")
            throw FtpClientWrapper.ConnectionException("Connection failed: ${e.message}")
        }
    }

    override suspend fun disconnect() {
        Log.d(TAG, "Disconnecting FTP client.")
        try {
            _client?.logout()
            _client?.disconnect()
        } catch (e: IOException) {
            Log.e(TAG, "Error during disconnect: ${e.message}")
        } finally {
            _client = null
        }
    }

    override suspend fun listDirectory(): List<FTPFile> = withContext(Dispatchers.IO) {
        Log.d(TAG, "Listing directory...")

        try {
            Log.d(TAG, "Connection status: ${_client?.isConnected}")
            if (!(_client?.isConnected ?: false)) {
                connect()
            }

            val ftpClient =
                _client ?: throw FtpClientWrapper.ConnectionException("Not connected to FTP server")

            val files = ftpClient.listDirectories()
            files.toList()
        } catch (e: IOException) {
            Log.e(TAG, "Error listing files: ${e.message}")
            throw FtpClientWrapper.ConnectionException("Failed to list files: ${e.message}")
        }
    }

    override suspend fun listFiles(remotePath: String): List<FtpFileInfo> =
        withContext(Dispatchers.IO) {
            Log.d(TAG, "Listing files in $remotePath...")

            val ftpClient =
                _client ?: throw FtpClientWrapper.ConnectionException("Not connected to FTP server")

            try {
                val files = ftpClient.listFiles(remotePath)

                files.filter { it.name != "." && it.name != ".." }.map { ftpFile ->
                    ftpFileToInfo(ftpFile, remotePath)
                }
                    .sortedByDescending { it.lastModified }
                    .also {
                        Log.d(TAG, "Found ${it.size} files in $remotePath")
                    }
            } catch (e: IOException) {
                Log.e(TAG, "Error listing files: ${e.message}")
                throw FtpClientWrapper.ConnectionException("Failed to list files: ${e.message}")
            }
        }

    override suspend fun fileExists(remotePath: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val ftpClient = _client ?: return@withContext false

            // Try to get file info
            val files = ftpClient.listFiles(remotePath)
            files.isNotEmpty()
        } catch (e: IOException) {
            Log.e(TAG, "Error checking file existence: ${e.message}")
            false
        }
    }

    override suspend fun getFileInfo(remotePath: String): FtpFileInfo? =
        withContext(Dispatchers.IO) {
            try {
                val ftpClient = _client ?: return@withContext null

                val files = ftpClient.listFiles(remotePath)
                if (files.isEmpty()) return@withContext null

                val parentPath = remotePath.substringBeforeLast('/', "")
                ftpFileToInfo(files[0], parentPath)
            } catch (e: IOException) {
                Log.e(TAG, "Error getting file info: ${e.message}")
                null
            }
        }

    override suspend fun getFileSize(remotePath: String): Long? {
        return getFileInfo(remotePath)?.size
    }

    override suspend fun getLastModified(remotePath: String): Long? {
        return getFileInfo(remotePath)?.lastModified
    }

    override suspend fun downloadFile(
        remotePath: String,
        localPath: String,
        progressCallback: ProgressCallback?,
        resumeIfExists: Boolean
    ) = withContext(Dispatchers.IO) {
        Log.d(TAG, "Downloading $remotePath to $localPath...")

        val ftpClient =
            _client ?: throw FtpClientWrapper.ConnectionException("Not connected to FTP server")

        val localFile = File(localPath)
        val tempFile = File("${localPath}.tmp")

        var retryCount = 0
        val maxRetries = 10

        while (retryCount < maxRetries) {
            try {
                ftpClient.setFileType(FTP.BINARY_FILE_TYPE)
                ftpClient.setFileTransferMode(FTP.STREAM_TRANSFER_MODE)

                val remoteFileSize = getFileSize(remotePath)
                    ?: throw FtpClientWrapper.NotFoundException("File not found: $remotePath")

                Log.d(
                    TAG,
                    "Remote file size: $remoteFileSize bytes (attempt ${retryCount + 1}/$maxRetries)"
                )

                var startPosition: Long

                if (tempFile.exists()) {
                    startPosition = tempFile.length()
                    if (startPosition >= remoteFileSize) {
                        Log.d(TAG, "Temp file already complete, renaming...")
                        if (tempFile.renameTo(localFile)) {
                            progressCallback?.invoke(remoteFileSize, remoteFileSize)
                            return@withContext
                        }
                    }
                    if (startPosition > 0) {
                        ftpClient.restartOffset = startPosition
                        Log.d(TAG, "Resuming from byte $startPosition")
                    }
                } else {
                    if (!resumeIfExists && localFile.exists()) localFile.delete()
                    startPosition = 0
                }

                var outputStream: FileOutputStream? = null
                try {
                    outputStream = FileOutputStream(tempFile, startPosition > 0)

                    val success = ftpClient.retrieveFile(remotePath, outputStream)

                    outputStream.flush()
                    outputStream.fd.sync()
                    outputStream.close()
                    outputStream = null

                    ftpClient.restartOffset = 0

                    if (!success) {
                        val replyCode = ftpClient.replyCode
                        val replyString = ftpClient.replyString?.trim()
                        Log.e(TAG, "FTP retrieveFile failed. Code: $replyCode, Reply: $replyString")

                        retryCount++
                        if (retryCount >= maxRetries) {
                            throw FtpClientWrapper.TransferException("FTP error $replyCode: $replyString")
                        }
                        Log.w(TAG, "Retrying download...")
                        continue
                    }

                    val downloadedSize = tempFile.length()
                    Log.d(TAG, "Downloaded $downloadedSize bytes (expected: $remoteFileSize)")

                    if (downloadedSize < remoteFileSize) {
                        val missing = remoteFileSize - downloadedSize
                        Log.w(TAG, "Incomplete download! Missing $missing bytes.")

                        retryCount++
                        if (retryCount >= maxRetries) {
                            throw FtpClientWrapper.TransferException("Incomplete download after $maxRetries attempts: $downloadedSize/$remoteFileSize bytes")
                        }
                        Log.w(TAG, "Retrying to download missing bytes...")
                        continue
                    }

                    if (localFile.exists()) {
                        localFile.delete()
                    }

                    if (!tempFile.renameTo(localFile)) {
                        throw FtpClientWrapper.TransferException("Failed to rename temp file to final file")
                    }

                    Log.d(TAG, "Download complete: $localPath")
                    progressCallback?.invoke(downloadedSize, remoteFileSize)
                    return@withContext

                } finally {
                    outputStream?.close()
                }

            } catch (e: FtpClientWrapper.TransferException) {
                if (retryCount >= maxRetries - 1) {
                    Log.e(TAG, "Transfer error after $maxRetries attempts: ${e.message}", e)
                    if (tempFile.exists()) tempFile.delete()
                    throw e
                }
                retryCount++
                Log.w(TAG, "Transfer error, retrying... (${e.message})")
            } catch (e: IOException) {
                if (retryCount >= maxRetries - 1) {
                    Log.e(TAG, "IO error after $maxRetries attempts: ${e.message}", e)
                    if (tempFile.exists()) tempFile.delete()
                    throw FtpClientWrapper.TransferException("Download failed: ${e.message}")
                }
                retryCount++
                Log.w(TAG, "IO error, retrying... (${e.message})")
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error: ${e.message}", e)
                if (tempFile.exists()) tempFile.delete()
                throw FtpClientWrapper.TransferException("Download failed: ${e.message}")
            }
        }

        throw FtpClientWrapper.TransferException("Download failed after $maxRetries attempts")
    }

    override suspend fun uploadFile(
        localPath: String,
        remotePath: String,
        progressCallback: ProgressCallback?
    ) {
        withContext(Dispatchers.IO) {
            Log.d(TAG, "Uploading $localPath to $remotePath...")

            val ftpClient =
                _client ?: throw FtpClientWrapper.ConnectionException("Not connected to FTP server")

            val localFile = File(localPath)
            if (!localFile.exists()) {
                throw FtpClientWrapper.NotFoundException("Local file not found: $localPath")
            }

            try {
                val fileSize = localFile.length()
                val inputStream = BufferedInputStream(FileInputStream(localFile))

                inputStream.use { input ->
                    val outputStream = ftpClient.storeFileStream(remotePath)
                        ?: throw FtpClientWrapper.TransferException("Failed to start upload: $remotePath")

                    BufferedOutputStream(outputStream).use { output ->
                        val buffer = ByteArray(BUFFER_SIZE)
                        var bytesRead: Int
                        var totalBytesRead = 0L

                        while (input.read(buffer).also { bytesRead = it } != -1) {
                            output.write(buffer, 0, bytesRead)
                            totalBytesRead += bytesRead
                            progressCallback?.invoke(totalBytesRead, fileSize)
                        }
                    }
                }

                if (!ftpClient.completePendingCommand()) {
                    throw FtpClientWrapper.TransferException("Failed to complete upload")
                }

                Log.d(TAG, "Upload complete: $remotePath")
            } catch (e: IOException) {
                Log.e(TAG, "Upload error: ${e.message}")
                throw FtpClientWrapper.TransferException("Upload failed: ${e.message}")
            }
        }
    }

    override suspend fun deleteFile(remotePath: String): Boolean = withContext(Dispatchers.IO) {
        Log.d(TAG, "Deleting file: $remotePath")

        val ftpClient = _client ?: return@withContext false

        try {
            val success = ftpClient.deleteFile(remotePath)
            if (success) {
                Log.d(TAG, "File deleted successfully: $remotePath")
            } else {
                Log.w(TAG, "Failed to delete file: $remotePath")
            }
            success
        } catch (e: IOException) {
            Log.e(TAG, "Error deleting file: ${e.message}")
            false
        }
    }

    override suspend fun renameFile(fromPath: String, toPath: String): Boolean =
        withContext(Dispatchers.IO) {
            Log.d(TAG, "Renaming file from $fromPath to $toPath")

            val ftpClient = _client ?: return@withContext false

            try {
                val success = ftpClient.rename(fromPath, toPath)
                if (success) {
                    Log.d(TAG, "File renamed successfully")
                } else {
                    Log.w(TAG, "Failed to rename file")
                }
                success
            } catch (e: IOException) {
                Log.e(TAG, "Error renaming file: ${e.message}")
                false
            }
        }

    override suspend fun createDirectory(remotePath: String): Boolean =
        withContext(Dispatchers.IO) {
            Log.d(TAG, "Creating directory: $remotePath")

            val ftpClient = _client ?: return@withContext false

            try {
                val success = ftpClient.makeDirectory(remotePath)
                if (success) {
                    Log.d(TAG, "Directory created successfully: $remotePath")
                } else {
                    Log.w(TAG, "Failed to create directory: $remotePath")
                }
                success
            } catch (e: IOException) {
                Log.e(TAG, "Error creating directory: ${e.message}")
                false
            }
        }

    override suspend fun deleteDirectory(remotePath: String): Boolean =
        withContext(Dispatchers.IO) {
            Log.d(TAG, "Deleting directory: $remotePath")

            val ftpClient = _client ?: return@withContext false

            try {
                val success = ftpClient.removeDirectory(remotePath)
                if (success) {
                    Log.d(TAG, "Directory deleted successfully: $remotePath")
                } else {
                    Log.w(TAG, "Failed to delete directory: $remotePath")
                }
                success
            } catch (e: IOException) {
                Log.e(TAG, "Error deleting directory: ${e.message}")
                false
            }
        }

    override suspend fun compareFile(remotePath: String, localPath: String): FileSyncStatus {
        val localFile = File(localPath)

        // Check if local file exists
        if (!localFile.exists()) {
            return if (fileExists(remotePath)) {
                FileSyncStatus.REMOTE_ONLY
            } else {
                FileSyncStatus.REMOTE_ONLY
            }
        }

        // Get remote file info
        val remoteFileInfo = getFileInfo(remotePath)
            ?: return FileSyncStatus.LOCAL_ONLY

        // Compare size
        if (localFile.length() != remoteFileInfo.size) {
            return FileSyncStatus.SIZE_DIFFERENT
        }

        // Compare last modified time
        val localModified = localFile.lastModified()
        val remoteModified = remoteFileInfo.lastModified

        return when {
            localModified == remoteModified -> FileSyncStatus.IDENTICAL
            localModified > remoteModified -> FileSyncStatus.LOCAL_NEWER
            else -> FileSyncStatus.REMOTE_NEWER
        }
    }

    /**
     * Helper function untuk convert FTPFile ke FtpFileInfo
     */
    private fun ftpFileToInfo(ftpFile: FTPFile, parentPath: String): FtpFileInfo {
        val fullPath = if (parentPath.endsWith("/")) {
            "$parentPath${ftpFile.name}"
        } else if (parentPath.isEmpty()) {
            ftpFile.name
        } else {
            "$parentPath/${ftpFile.name}"
        }

        return FtpFileInfo(
            name = ftpFile.name,
            path = fullPath,
            size = ftpFile.size,
            lastModified = ftpFile.timestamp?.timeInMillis ?: 0L,
            isDirectory = ftpFile.isDirectory,
            isFile = ftpFile.isFile,
            permissions = getPermissionString(ftpFile),
            rawListing = ftpFile.rawListing
        )
    }

    /**
     * Helper function untuk get permission string dari FTPFile
     */
    private fun getPermissionString(ftpFile: FTPFile): String {
        val permissions = StringBuilder()

        // Owner permissions
        permissions.append(
            if (ftpFile.hasPermission(
                    FTPFile.USER_ACCESS,
                    FTPFile.READ_PERMISSION
                )
            ) "r" else "-"
        )
        permissions.append(
            if (ftpFile.hasPermission(
                    FTPFile.USER_ACCESS,
                    FTPFile.WRITE_PERMISSION
                )
            ) "w" else "-"
        )
        permissions.append(
            if (ftpFile.hasPermission(
                    FTPFile.USER_ACCESS,
                    FTPFile.EXECUTE_PERMISSION
                )
            ) "x" else "-"
        )

        // Group permissions
        permissions.append(
            if (ftpFile.hasPermission(
                    FTPFile.GROUP_ACCESS,
                    FTPFile.READ_PERMISSION
                )
            ) "r" else "-"
        )
        permissions.append(
            if (ftpFile.hasPermission(
                    FTPFile.GROUP_ACCESS,
                    FTPFile.WRITE_PERMISSION
                )
            ) "w" else "-"
        )
        permissions.append(
            if (ftpFile.hasPermission(
                    FTPFile.GROUP_ACCESS,
                    FTPFile.EXECUTE_PERMISSION
                )
            ) "x" else "-"
        )

        // World permissions
        permissions.append(
            if (ftpFile.hasPermission(
                    FTPFile.WORLD_ACCESS,
                    FTPFile.READ_PERMISSION
                )
            ) "r" else "-"
        )
        permissions.append(
            if (ftpFile.hasPermission(
                    FTPFile.WORLD_ACCESS,
                    FTPFile.WRITE_PERMISSION
                )
            ) "w" else "-"
        )
        permissions.append(
            if (ftpFile.hasPermission(
                    FTPFile.WORLD_ACCESS,
                    FTPFile.EXECUTE_PERMISSION
                )
            ) "x" else "-"
        )

        return permissions.toString()
    }
}