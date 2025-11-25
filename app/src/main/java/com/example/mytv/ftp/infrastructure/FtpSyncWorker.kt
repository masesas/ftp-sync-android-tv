package com.example.mytv.ftp.infrastructure

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.mytv.ftp.config.FileSyncStatus
import com.example.mytv.ftp.config.FtpClientWrapper
import com.example.mytv.ftp.config.FtpConfigStorage
import com.example.mytv.ftp.utils.FtpSyncUtils
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date

class FtpSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters,
    private val storage: FtpConfigStorage,
    private val ftpClient: FtpClientWrapper
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val TAG = "FtpSyncWorker"
    }

    override suspend fun doWork(): Result {
        Log.i(TAG, "Starting FTP sync work.")

        val config = storage.getConfig().value
        if (config == null) {
            Log.e(TAG, "FTP configuration not found. Aborting sync.")
            return Result.failure()
        }

        return try {
            ftpClient.connect()
            Log.i(TAG, "Connected successfully. Starting file synchronization...")

            val localDir = File(applicationContext.getExternalFilesDir(null), "ftp_download")
            if (!localDir.exists()) {
                localDir.mkdirs()
            }

            Log.i(TAG, "Local directory path: ${localDir.absolutePath}")

            val newestFile = FtpSyncUtils.getNewestLocalFile(localDir.absolutePath);

            storage.getSyncSetting().value?.let {
                val remoteFiles = ftpClient.listFiles("/${it.dir}")
                if (remoteFiles.isNotEmpty()) {
                    remoteFiles.forEach { ftpFile ->
                        Log.i(TAG, "remoteFiles: $ftpFile")
                        val syncStatus = if (newestFile != null) {
                            ftpClient.compareFile(
                                "${ftpFile.path}/${ftpFile.name}",
                                newestFile.absolutePath
                            )
                        } else {
                            FileSyncStatus.REMOTE_NEWER
                        }

                        Log.i(TAG, "syncStatus: $syncStatus")
                        if (syncStatus != FileSyncStatus.IDENTICAL) {
                            Log.d(TAG, "Processing file: $ftpFile")
                            val localFilePath = File(localDir, ftpFile.name).absolutePath
                            ftpClient.downloadFile(
                                remotePath = ftpFile.path,
                                localPath = localFilePath
                            )
                        } else {
                            Log.d(TAG, "Remote files are up to date.")
                        }
                    }

                    storage.updateSyncSetting(
                        lastDownloadDateStr = SimpleDateFormat("dd-MM-yyyy HH:mm").format(
                            Date()
                        )
                    )
                }
            }

            delay(10000)
            ftpClient.disconnect()
            Log.i(TAG, "FTP synchronization completed successfully. Timestamp updated.")
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "FTP sync failed: ${e.message}", e)

            if (e is FtpClientWrapper.AuthException || e is FtpClientWrapper.NotFoundException) {
                Result.failure()
            } else {
                Result.retry()
            }
        }
    }
}