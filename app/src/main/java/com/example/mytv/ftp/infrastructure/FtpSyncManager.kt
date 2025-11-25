package com.example.mytv.ftp.infrastructure

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.mytv.ftp.config.FtpConfigStorage
import com.example.mytv.ftp.model.FtpConfiguration
import com.example.mytv.ftp.model.SyncConstants
import com.example.mytv.ftp.model.SyncResult
import java.util.concurrent.TimeUnit

class FtpSyncManager(
    context: Context,
    val storage: FtpConfigStorage
) {

    companion object {
        private const val TAG = "FtpSyncManager"
    }

    private val workManager = WorkManager.getInstance(context)

    fun triggerManualSync(): SyncResult {
        if (storage.getConfig().value == null) {
            return SyncResult.ValidationFailure
        }

        val manualRequest = OneTimeWorkRequestBuilder<FtpSyncWorker>()
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            )
            .addTag(SyncConstants.UNIQUE_WORK_TAG_MANUAL)
            .build()

        workManager.enqueueUniqueWork(
            SyncConstants.UNIQUE_WORK_TAG_MANUAL,
            ExistingWorkPolicy.REPLACE,
            manualRequest
        )

        return SyncResult.Success
    }

    fun schedulePeriodicSync(): SyncResult {
        val result = storage.getSyncSetting().value?.let {
            //stopAllWork(SyncConstants.UNIQUE_WORK_TAG_PERIODIC)

            val repeatInterval =  if (it.syncMinutes < 15) 15 else it.syncMinutes.toLong()
            Log.i(TAG, "Scheduling periodic sync with interval ${it.syncMinutes} minutes with repeat interval: $repeatInterval")
            val periodicRequest = PeriodicWorkRequestBuilder<FtpSyncWorker>(
                repeatInterval = repeatInterval,
                repeatIntervalTimeUnit = TimeUnit.MINUTES
            )
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.UNMETERED)
                        .setRequiresStorageNotLow(true)
                        .build(),
                )
                .addTag(SyncConstants.UNIQUE_WORK_TAG_PERIODIC)
                .build()

            workManager.enqueueUniquePeriodicWork(
                SyncConstants.UNIQUE_WORK_TAG_PERIODIC,
                ExistingPeriodicWorkPolicy.UPDATE,
                periodicRequest
            )

            SyncResult.Success
        } ?: SyncResult.ValidationFailure

        return result
    }

    fun cancelPeriodicSync() {
        workManager.cancelUniqueWork(SyncConstants.UNIQUE_WORK_TAG_PERIODIC)
    }

    private fun stopAllWork(uniqueName: String) {
        val workInfos = workManager.getWorkInfosByTag(uniqueName).get()
        if (workInfos.isNotEmpty()) {
            for (workInfo in workInfos) {
                if (workInfo.state == WorkInfo.State.RUNNING || workInfo.state == WorkInfo.State.ENQUEUED) {
                    Log.i(TAG, "Stopping work with id ${workInfo.id} uniqueName $uniqueName")
                    workManager.cancelWorkById(workInfo.id)
                }
            }
        }
    }
}