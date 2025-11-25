package com.example.mytv.ftp.infrastructure

import android.content.Context
import com.example.mytv.BuildConfig
import com.example.mytv.ftp.config.FtpConfigStorage
import com.example.mytv.ftp.model.FtpConfiguration
import java.text.SimpleDateFormat
import java.util.Locale
import androidx.core.content.edit
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.asFlow
import androidx.lifecycle.distinctUntilChanged
import com.example.mytv.ftp.model.FtpSyncSetting
import kotlinx.coroutines.flow.Flow
import kotlin.math.min

class FtpConfigStorageImpl(context: Context) : FtpConfigStorage {
    private val configLiveData = MutableLiveData<FtpConfiguration?>()
    private val syncSettingLiveData = MutableLiveData<FtpSyncSetting?>()


    private val sharedPrefs = context.getSharedPreferences(
        BuildConfig.APPLICATION_ID, Context.MODE_PRIVATE
    )

    companion object {
        private val DATE_FORMAT = SimpleDateFormat("dd-MM-yyyy HH:mm", Locale.getDefault())
        const val KEY_URL = "key_server_url"
        const val KEY_USER = "key_username"
        const val KEY_PASS = "key_password"
        const val KEY_LAST_SYNC = "key_last_sync"
        const val KEY_PATH = "key_path"
        const val KEY_LAST_DOWNLOAD = "key_last_download"
        const val KEY_SYNC_MINUTES = "key_sync_minutes"
        const val KEY_IS_AUTO_SYNC = "key_is_auto_sync"
    }

    override fun saveConfig(config: FtpConfiguration) {
        sharedPrefs.edit {
            putString(KEY_URL, config.serverUrl)
                .putString(KEY_USER, config.username)
                .putString(KEY_PASS, config.password)
        }

        configLiveData.postValue(config)
    }

    override fun getConfig(): LiveData<FtpConfiguration?> {
        val url = sharedPrefs.getString(KEY_URL, null)
        val user = sharedPrefs.getString(KEY_USER, null)
        val pass = sharedPrefs.getString(KEY_PASS, null)

        configLiveData.postValue(
            if (url.isNullOrEmpty() || user.isNullOrEmpty() || pass.isNullOrEmpty()) {
                null
            } else {
                FtpConfiguration(url, user, pass)
            }
        )

        return configLiveData
    }

    override fun saveSyncSetting(path: FtpSyncSetting) {
        sharedPrefs.edit {
            putString(KEY_PATH, path.dir)
            putString(KEY_LAST_DOWNLOAD, path.lastDownloadDateStr)
        }

        syncSettingLiveData.postValue(path)
    }

    override fun getSyncSetting(): LiveData<FtpSyncSetting?> {
        if (sharedPrefs.getString(
                KEY_PATH,
                null
            ) == null && sharedPrefs.getString(KEY_LAST_DOWNLOAD, null) == null
        ) {
            return syncSettingLiveData
        }

        val currentValue = FtpSyncSetting(
            dir = sharedPrefs.getString(KEY_PATH, null)!!,
            lastDownloadDateStr = sharedPrefs.getString(KEY_LAST_DOWNLOAD, null)!!,
            syncMinutes = sharedPrefs.getInt(KEY_SYNC_MINUTES, 15),
            isAutoSync = sharedPrefs.getBoolean(KEY_IS_AUTO_SYNC, false)
        )

        if (syncSettingLiveData.value != currentValue) {
            syncSettingLiveData.postValue(currentValue)
        }

        return syncSettingLiveData.distinctUntilChanged()
    }

    override fun updateSyncSetting(
        minutes: Int?,
        isAutoSync: Boolean?,
        lastDownloadDateStr: String?
    ) {
        sharedPrefs.edit {
            minutes?.let {
                putInt(KEY_SYNC_MINUTES, it)
            }
            isAutoSync?.let {
                putBoolean(KEY_IS_AUTO_SYNC, it)
            }
            lastDownloadDateStr?.let {
                putString(KEY_LAST_DOWNLOAD, it)
            }
        }

        syncSettingLiveData.postValue(
            syncSettingLiveData.value?.clone(
                syncMinutes = minutes,
                isAutoSync = isAutoSync,
                lastDownloadDateStr = lastDownloadDateStr
            )
        )
    }

    override fun clearConfig() {
        sharedPrefs.edit {
            remove(KEY_URL)
                .remove(KEY_USER)
                .remove(KEY_PASS)
                .remove(KEY_LAST_SYNC)
                .remove(KEY_PATH)
                .remove(KEY_LAST_DOWNLOAD)
        }
    }
}