package com.example.mytv.ftp.config

import androidx.lifecycle.LiveData
import com.example.mytv.ftp.model.FtpConfiguration
import com.example.mytv.ftp.model.FtpSyncSetting
import kotlinx.coroutines.flow.Flow

interface FtpConfigStorage {
    fun saveConfig(config: FtpConfiguration)
    fun getConfig(): LiveData<FtpConfiguration?>
    fun saveSyncSetting(path: FtpSyncSetting)
    fun getSyncSetting(): LiveData<FtpSyncSetting?>
    fun updateSyncSetting(minutes: Int? = null, isAutoSync: Boolean? = null, lastDownloadDateStr: String? = null)
    fun clearConfig()
}