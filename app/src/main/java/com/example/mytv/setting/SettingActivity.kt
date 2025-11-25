package com.example.mytv.setting

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.core.content.ContentProviderCompat.requireContext
import androidx.fragment.app.Fragment
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.lifecycleScope
import com.example.mytv.BasePermissionActivity
import com.example.mytv.BuildConfig
import com.example.mytv.DownloadHelper
import com.example.mytv.LoginActivity
import com.example.mytv.R
import com.example.mytv.SyncActivity
import com.example.mytv.databinding.ActivitySettingsBinding
import com.example.mytv.ftp.config.FtpConfigStorage
import com.example.mytv.ftp.infrastructure.FtpConfigStorageImpl
import com.example.mytv.ftp.infrastructure.FtpSyncManager
import com.example.mytv.ftp.ui.FtpConfigDialogFragment
import com.example.mytv.isAndroidTV
import com.example.mytv.lastSyncDate
import com.example.mytv.nextSyncDate
import com.example.mytv.player.VideoPlayerFragment
import com.example.mytv.showProgress
import com.example.mytv.storage
import kotlinx.coroutines.launch
import java.util.Date
import kotlin.system.exitProcess

class SettingActivity :
    BasePermissionActivity<ActivitySettingsBinding>(ActivitySettingsBinding::inflate) {
    private lateinit var ftpDialog: FtpConfigDialogFragment


    val lastSyncTime = MutableLiveData<Date?>(storage.lastSyncDate)
    val nextSyncTime = MutableLiveData<Date?>(storage.nextSyncDate)
    val folderPath = MutableLiveData<String>(storage.folderPath)

    fun updateSyncTime() {
        lastSyncTime.postValue(storage.lastSyncDate)
        nextSyncTime.postValue(storage.nextSyncDate)
        DownloadHelper.autoSync(true)
    }

    fun updatePath() {
        folderPath.postValue(storage.folderPath)
        DownloadHelper.autoSync(true, !storage.isTutorial)
    }

    override fun onPermissionGranted() {
        super.onPermissionGranted()
        DownloadHelper.autoSync(true)
    }

    fun restartApp() {
        val intent = Intent(applicationContext, LoginActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
        finishAffinity()
        exitProcess(0)
    }

    override fun setupView(savedInstanceState: Bundle?) {
        super.setupView(savedInstanceState)
        ftpDialog = FtpConfigDialogFragment(
            ftpConfigStorage = mainApplication.ftpConfigStorage,
            ftpSyncManager = mainApplication.ftpSyncManager
        )

        loadSetting()

        binding.btnAccount.requestFocus()
        binding.tvVersion.text = "Version: ${BuildConfig.VERSION_NAME}(${BuildConfig.VERSION_CODE})"
        lifecycleScope.launch {
            DownloadHelper.sharedState.collect {
                binding.root.showProgress(
                    it == DownloadHelper.DownloadState.Downloading,
                    layoutInflater
                )

                if (it == DownloadHelper.DownloadState.Downloaded) {
                    updateSyncTime()
                }
            }
        }
        binding.btnBack.setOnSingleClickListener {
            if (storage.isTutorial) {
                storage.isTutorial = false
                startActivity(Intent(this, SyncActivity::class.java))
                finish()
            } else {
                finish()
            }
        }
        replaceContent(VideoPlayerFragment())
        binding.btnSync.setOnSelect { currentSelected = 2; replaceContent(SyncFragment()) }
        binding.btnAccount.setOnSelect { currentSelected = 0; replaceContent(VideoPlayerFragment()) }
        binding.btnGDrive.setOnSelect { currentSelected = 1; replaceContent(GoogleDriveFragment()) }
        binding.btnActivation.setOnSelect {
            currentSelected = 3; replaceContent(ActivationFragment())
        }

        binding.btnRestart.setOnSingleClickListener {
            restartApp()
        }

        updateButton()
    }

    private fun updateButton() {
        if (!isAndroidTV()) {
            listButton.forEachIndexed { index, cTextButton ->
                cTextButton.setBackgroundResource(if (index == currentSelected) R.drawable.view_background_focused else R.drawable.view_background)
            }
            binding.btnBack.setBackgroundResource(R.drawable.view_background)
        }
    }

    private var currentSelected = 0

    private val listButton by lazy {
        listOf(
            binding.btnAccount,
            binding.btnGDrive,
            binding.btnSync,
            binding.btnActivation
        )
    }

    private fun CTextButton.setOnSelect(onSelected: () -> Unit) {
        if (isAndroidTV()) onFocusChange = { hasFocus ->
            if (hasFocus) onSelected()
        } else setOnSingleClickListener { onSelected(); updateButton() }
    }

    fun replaceContent(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.container, fragment)
            .commitAllowingStateLoss()
    }

    private fun loadSetting() {
        mainApplication.ftpConfigStorage.getConfig().observe(this) {
            if (it == null) {
                ftpDialog.show(supportFragmentManager, "ftpConfigDialog")
            }
        }

        mainApplication.ftpConfigStorage.getSyncSetting().observe(this) { setting ->
            setting?.let {
                if (it.isAutoSync) {
                    Log.i("SettingActivity", "Auto sync enabled ..................................................")
                    mainApplication.ftpSyncManager.schedulePeriodicSync()
                }
            }
        }
    }
}