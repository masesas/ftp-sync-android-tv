package com.example.mytv.ftp.infrastructure

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import com.example.mytv.ftp.config.FtpClientWrapper
import com.example.mytv.ftp.config.FtpConfigStorage

class FtpWorkerFactory(
    private val storage: FtpConfigStorage,
    private val ftpClient: FtpClientWrapper
) : WorkerFactory() {
    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters
    ): ListenableWorker? {
        return when (workerClassName) {
            FtpSyncWorker::class.java.name ->
                FtpSyncWorker(appContext, workerParameters, storage, ftpClient)

            else -> null
        }
    }
}